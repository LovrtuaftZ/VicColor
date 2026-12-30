"""Offline licensing checks for a VicColor checkout and optional JARs (Python 3.11+)."""
import argparse
import hashlib
import json
import re
import sys
import tomllib
import zipfile
from pathlib import Path

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
from prepare_v21_licenses import HEADER, LICENSE_REF, LOADERS, ROOT, TERMS, program_files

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


def check_tree():
    check_documents()
    versions = {}
    modes = set()
    for loader in LOADERS:
        module = ROOT / loader
        props = dict(re.findall(r"^(mod_\w+)=(.*)$", (module / "gradle.properties").read_text("utf-8"), re.M))
        version = props["mod_version"]
        match = re.fullmatch(r"(\d+)\.(\d+)\.\d+(?:[-+][\w.+-]+)?", version)
        require(match, f"Invalid version in {loader}")
        versions[loader] = version
        layered = tuple(map(int, match.groups())) >= (2, 1)
        modes.add(layered)
        resources = module / "src/main/resources"
        if loader.startswith("fabric/"):
            declared = json.loads((resources / "fabric.mod.json").read_bytes())["license"]
        else:
            raw = (resources / "META-INF/mods.toml").read_text("utf-8")
            # Gradle expands the mod ID in bare TOML table keys before parsing.
            template = tomllib.loads(raw.replace("${mod_id}", "viccolor"))
            require(template["license"] == "${mod_license}", "Check Forge license placeholder")
            declared = props["mod_license"]
        require(declared == (LICENSE_REF if layered else "MIT"), f"Wrong license in {loader}")

    require(len(modes) == 1, "Shared sources must use one license line across all three targets")
    expected = "GPL-3.0-only.txt" if layered else "MIT.txt"
    for name in ("LICENSE", "fabric/mc-26.1.2/LICENSE"):
        require((ROOT / name).read_bytes() == (TERMS / expected).read_bytes(), f"Wrong text in {name}")
    for path in program_files():
        data = path.read_bytes().replace(b"\r\n", b"\n")
        if path.suffix != ".java":
            require(data.startswith(b"#version "), f"GLSL directive in {path.name}")
            data = data.partition(b"\n")[2]
        if layered:
            require(data.startswith(HEADER), f"Missing permission notice in {path.relative_to(ROOT)}")
        else:
            require(LICENSE_REF.encode() not in data, f"Premature license change in {path.name}")
    print(f"Source tree OK ({expected}, {len(versions)} targets)")
    return versions, layered


def check_jar(path, versions, layered):
    with zipfile.ZipFile(path) as jar:
        names = set(jar.namelist())
        sources = path.name.endswith("-sources.jar")
        if "fabric.mod.json" in names:
            meta = json.loads(jar.read("fabric.mod.json"))
            loader = "fabric/mc-" + meta["depends"]["minecraft"].removeprefix("~")
            mod_id, version, declared = meta["id"], meta["version"], meta["license"]
        else:
            meta = tomllib.loads(jar.read("META-INF/mods.toml").decode())
            loader = "forge/mc-1.20.1"
            mod = meta["mods"][0]
            mod_id, version, declared = mod["modId"], mod["version"], meta["license"]
        require(mod_id == "viccolor" and loader in versions, "Unexpected mod or target")
        if sources:
            require(any(n.endswith(".java") for n in names), "Expected source files")
            require(path.name.endswith("-" + versions[loader] + "-sources.jar"), "Wrong sources version")
            require(version in (versions[loader], "${version}"), "Wrong sources metadata")
        else:
            require(version == versions[loader], "Version differs from checkout")
        require(declared == (LICENSE_REF if layered else "MIT"), "Wrong JAR license identifier")
        require(jar.read("LICENSE") == (ROOT / "LICENSE").read_bytes(), "Wrong root LICENSE")
        prefix = "docs/licensing/"
        found = {n[len(prefix):] for n in names if n.startswith(prefix) and not n.endswith("/")}
        expected = NOTICES if layered else set()
        require(found == expected, f"Unexpected or missing license files: {sorted(found ^ expected)}")
        for name in sorted(expected):
            require(jar.read(prefix + name) == (TERMS / name).read_bytes(), f"Changed {name}")
        if layered and not sources and loader == LOADERS[0]:
            icu = "META-INF/licenses/icu4j-24.1.2.jar/LICENSE"
            require(jar.read(icu) == (TERMS / "third-party/ICU.txt").read_bytes(), "ICU notice mismatch")
    print(f"{path.name} OK ({declared}, {len(found)} notices)")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("jars", type=Path, nargs="*")
    args = parser.parse_args()
    try:
        state = check_tree()
        for jar_path in args.jars:
            check_jar(jar_path, *state)
    except (KeyError, ValueError, OSError, zipfile.BadZipFile) as error:
        parser.error(str(error))
