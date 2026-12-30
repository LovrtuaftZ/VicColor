"""Offline licensing checks for a VicColor checkout and optional JARs (Python 3.11+)."""
import argparse
import hashlib
import json
import re
import tomllib
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
TERMS = ROOT / "docs/licensing"
LOADERS = ("fabric/mc-26.1.2", "fabric/mc-1.20.1", "forge/mc-1.20.1")
TREES = (*LOADERS, "shared/mc-1.20.1", "common")
LICENSE_REF = "LicenseRef-VicColor-GPL-3.0-only-Minecraft"
HEADER = (
    f"// SPDX-License-Identifier: {LICENSE_REF}\n"
    "// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt\n"
).encode()

# Unmodified upstream texts, the original MIT grant, and the reviewed project permission.
PINNED = {
    "GPL-3.0-only.txt": "3972dc9744f6499f0f9b2dbf76696f2ae7ad8af9b23dde66d6af86c9dfb36986",
    "CC-BY-4.0.txt": "9ba9550ad48438d0836ddab3da480b3b69ffa0aac7b7878b5a0039e7ab429411",
    "MIT.txt": "111afa2c5d83d808d46826daf8d7335c50cd99ed97631ad2fdbceac445bb43dd",
    "Minecraft-linking-exception.txt": "9ed3b1eda564968b6f4780c8904ed911b66ba6e90715d34612f4feb3a95dfda8",
}
NOTICES = {
    *PINNED, "NOTICE.md", "THIRD-PARTY.md",
    *("third-party/" + name + ".txt" for name in (
        "Apache-2.0", "BouncyCastle", "GraalPy", "GraalPy-Third-Party", "GraalVM-LLVM",
        "GraalVM-UPL", "ICU", "Profiler-GPL2-Classpath", "Python",
    )),
}


def require(ok, message):
    if not ok:
        raise ValueError(message)


def check_documents():
    actual = {p.relative_to(TERMS).as_posix() for p in TERMS.rglob("*.txt")}
    require(actual == NOTICES - {"NOTICE.md", "THIRD-PARTY.md"}, "Review the license text inventory")
    for name in NOTICES:
        data = (TERMS / name).read_bytes()
        require(data.strip(), f"Empty notice in {name}")
        if name in PINNED:
            require(hashlib.sha256(data).hexdigest() == PINNED[name], f"Changed text in {name}")
    notice = (TERMS / "NOTICE.md").read_text("utf-8")
    require(LICENSE_REF in notice and "Minecraft-linking-exception.txt" in notice, "Review NOTICE.md")


def program_files():
    for folder in TREES:
        src = ROOT / folder / "src"
        yield from src.glob("*/java/com/viccolor/viccolor/**/*.java")
        shaders = src / "main/resources/assets/viccolor/shaders"
        yield from (p for p in shaders.rglob("*") if p.suffix in {".comp", ".vsh", ".fsh"})


def check_header(name, data):
    data = data.replace(b"\r\n", b"\n")
    if not name.endswith(".java"):
        require(data.startswith(b"#version "), f"GLSL directive must come first in {name}")
        data = data.partition(b"\n")[2]
    require(data.startswith(HEADER), f"Missing permission notice in {name}")


def check_tree():
    check_documents()
    versions = {}
    for loader in LOADERS:
        module = ROOT / loader
        props = dict(re.findall(r"^(mod_\w+)=(.*)$", (module / "gradle.properties").read_text("utf-8"), re.M))
        version = props["mod_version"]
        match = re.fullmatch(r"(\d+)\.(\d+)\.\d+(?:[-+][\w.+-]+)?", version)
        require(match, f"Invalid version in {loader}")
        versions[loader] = version
        resources = module / "src/main/resources"
        if loader.startswith("fabric/"):
            declared = json.loads((resources / "fabric.mod.json").read_bytes())["license"]
        else:
            raw = (resources / "META-INF/mods.toml").read_text("utf-8")
            # Gradle expands the mod ID in bare TOML table keys before parsing.
            template = tomllib.loads(raw.replace("${mod_id}", "viccolor"))
            require(template["license"] == "${mod_license}", "Check Forge license placeholder")
            declared = props["mod_license"]
        require(declared == LICENSE_REF, f"Wrong license in {loader}")

    # Both the original and the revised 2.0.0 carry the same version number.
    # Always check the license itself, independently of the version.
    for name in ("LICENSE", "fabric/mc-26.1.2/LICENSE"):
        require((ROOT / name).read_bytes() == (TERMS / "GPL-3.0-only.txt").read_bytes(), f"Wrong text in {name}")
    for path in program_files():
        check_header(str(path.relative_to(ROOT)), path.read_bytes())
    print(f"Source tree OK ({LICENSE_REF}, {len(versions)} targets)")
    return versions


def check_jar(path, versions):
    with zipfile.ZipFile(path) as jar:
        files = [entry.filename for entry in jar.infolist() if not entry.is_dir()]
        names = set(files)
        require(len(files) == len(names), f"Duplicate JAR entries in {path.name}")
        sources = path.name.endswith("-sources.jar")
        fabric = "fabric.mod.json" in names
        require(fabric != ("META-INF/mods.toml" in names), "Expected exactly one loader manifest")
        if fabric:
            meta = json.loads(jar.read("fabric.mod.json"))
            loader = "fabric/mc-" + meta["depends"]["minecraft"].removeprefix("~")
            mod_id, version, declared = meta["id"], meta["version"], meta["license"]
        else:
            meta = tomllib.loads(jar.read("META-INF/mods.toml").decode())
            loader = "forge/mc-1.20.1"
            mod = meta["mods"][0]
            mod_id, version, declared = mod["modId"], mod["version"], meta["license"]
            require(any(d["modId"] == "minecraft" and d["versionRange"] == "[1.20.1]"
                        for d in meta["dependencies"]["viccolor"]), "Wrong Forge game version")
            require("META-INF/jarjar/metadata.json" in names, "Use the full Forge -all.jar")
        require(mod_id == "viccolor" and loader in versions, "Unexpected mod or target")
        require(declared == LICENSE_REF, "Wrong JAR license identifier")
        require(jar.read("LICENSE") == (ROOT / "LICENSE").read_bytes(), "Wrong root LICENSE")

        # The shaded game mod also contains a Java file from GraalPy.
        api, game = loader.split("/mc-")
        stem = f"VicColor-{game}-{api}-{versions[loader]}"
        program = {n for n in names if n.startswith("com/viccolor/viccolor/")}
        java = {n for n in program if n.endswith(".java")}
        compiled = any(n.endswith(".class") for n in program)
        if sources:
            require(fabric and java and not compiled, "Expected VicColor sources")
            require(path.name == stem + "-sources.jar", "Wrong sources file name")
            require(version in (versions[loader], "${version}"), "Wrong sources metadata")
            for name in sorted(java):
                check_header(name, jar.read(name))
        else:
            require(compiled and not java, "Expected compiled VicColor classes")
            require(version == versions[loader], "Version differs from checkout")
            valid = {stem + ".jar"}
            if not fabric:
                valid.add(f"viccolor-{version}-all.jar")
            require(path.name in valid, "Wrong release name for the target")

        shaders = [n for n in names if n.startswith("assets/viccolor/shaders/")
                   and n.endswith((".vsh", ".fsh", ".comp"))]
        require(shaders, "Missing VicColor shaders")
        for name in shaders:
            check_header(name, jar.read(name))

        prefix = "docs/licensing/"
        found = {n[len(prefix):] for n in names if n.startswith(prefix) and not n.endswith("/")}
        require(found == NOTICES, f"Unexpected or missing license files: {sorted(found ^ NOTICES)}")
        for name in sorted(NOTICES):
            require(jar.read(prefix + name) == (TERMS / name).read_bytes(), f"Changed {name}")
        if not sources and loader == LOADERS[0]:
            icu = "META-INF/licenses/icu4j-24.1.2.jar/LICENSE"
            require(jar.read(icu) == (TERMS / "third-party/ICU.txt").read_bytes(), "ICU notice mismatch")
    print(f"{path.name} OK ({declared}, {len(found)} notices)")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("jars", type=Path, nargs="*")
    args = parser.parse_args()
    try:
        versions = check_tree()
        for jar_path in args.jars:
            check_jar(jar_path, versions)
    except (KeyError, ValueError, OSError, zipfile.BadZipFile) as error:
        parser.error(str(error))
