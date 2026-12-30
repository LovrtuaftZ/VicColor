"""Offline release checks for the static showcase and 1.20.1 mod jars. Python 3.11+."""
from __future__ import annotations

import argparse
import hashlib
import json
import re
import shutil
import subprocess
import tomllib
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SITE = ROOT / "site/viccolor"
MAIN = ROOT / "fabric/mc-26.1.2/src/main"
RES = MAIN / "resources"
PKG = "com/viccolor/viccolor"
SHOWCASE = ("vow", "celestial", "oracle", "fiesta")
FILMS = {"stage": ("正式宣传片", 61), "bloom": ("先导预告", 30), "tour": ("使用导览", 61)}
LIBRARY = "data/viccolor/projects/studio/"
THUMBS = "assets/viccolor/textures/gui/projects/"


def require(ok: bool, label: str) -> None:
    if not ok:
        raise ValueError(label)


def get_json(path: Path):
    return json.loads(path.read_text(encoding="utf-8"))


def check_site() -> None:
    js = (SITE / "catalog.js").read_text(encoding="utf-8")
    catalog = json.loads(js.split("window.VicColorWorks = ", 1)[1].strip().removesuffix(";"))
    work_ids = {p.name.removesuffix(".vfx.json") for p in (RES / LIBRARY).glob("*.vfx.json")}
    shows = {i["id"] for i in catalog if i.get("show")}
    ids = {i["id"] for i in catalog}
    require(len(work_ids) == 46 and len(shows) == 4 and len(ids) == len(catalog) == 50, "catalog size or duplicate ID")
    require(ids == work_ids | shows, "catalog and project IDs differ")
    for base in [MAIN, ROOT / "shared/mc-1.20.1/src/main"]:
        plan = (base / "java" / PKG / "vfx/FxShow.java").read_text(encoding="utf-8")
        for entry in catalog:
            if not entry.get("show"):
                continue
            key = entry["id"]
            match = re.search(r'\b[A-Z]+\("' + re.escape(key) + r'",(.*?)\)\)[,;]', plan, re.S)
            require(match is not None, f"{key}: missing show plan in {base}")
            parts = re.findall(r'cue\("([a-z0-9_]+)"', match[1])
            require(len(parts) == entry["number"] and list(dict.fromkeys(parts)) == entry["items"], f"{key}: show cues")
    langs = [get_json(r / "assets/viccolor/lang/zh_cn.json") for r in (
        RES, ROOT / "fabric/mc-1.20.1/src/main/resources", ROOT / "forge/mc-1.20.1/src/main/resources")]
    for item in catalog:
        key = item["id"]
        require(re.fullmatch("[a-z0-9_]+", key) is not None, key)
        require((SITE / "works" / f"{key}.jpg").stat().st_size > 1000, key + ": missing still")
        require(0 <= item["cue"] < item["ticks"], key + ": time")
        label = "vfx.viccolor." + ("show." if key in shows else "example.") + key
        require(all(lang[label] == item["name"] for lang in langs), key + ": translation")
        if key in shows:
            require(item["cmd"] == "/particlevic show " + key and set(item["items"]) <= work_ids, key + ": show command")
            continue
        path = RES / LIBRARY / (key + ".vfx.json")
        data = get_json(path)
        source = hashlib.sha256(path.read_text(encoding="utf-8").encode()).hexdigest()[:16]
        require(source == item["source"], key + ": project changed, verify the in-game command and thumbnail")
        require(data["id"] == "studio:" + key and len(data["layers"]) == item["count"], key + ": layer count")
        require(item["cmd"].startswith("/particlevic play studio:" + key + " ")
                and re.search(r" hash=[a-f0-9]{12}$", item["cmd"]) is not None, key + ": command")
    page = (SITE / "index.html").read_text(encoding="utf-8")
    require((SITE / "MIT.txt").read_bytes() == (ROOT / "docs/licensing/MIT.txt").read_bytes(),
            "Missing or changed standalone site license")
    require('id="license"' in page and 'href="#license"' in page and 'href="MIT.txt"' in page,
            "Missing site licensing links")
    require("Minecraft-linking-exception.txt" in page and "creativecommons.org/licenses/by/4.0/" in page,
            "Missing source or creative license terms")
    # The header owns the wordmark. Keep the opening scene free of repeated logos.
    header = re.search(r"<header\b.*?</header>", page, re.S)
    cover = re.search(r'<section\b[^>]*id="premiere".*?</section>', page, re.S)
    mark = 'src="media/home/wordmark.webp"'
    require(header and mark in header[0] and page.count(mark) == 1,
            "home: expected one wordmark in the navigation")
    require(cover and 'src="media/vc.png"' not in header[0] + cover[0]
            and '<h1 id="headline">群星入境</h1>' in cover[0], "home: title and brand placement")
    # Keep the cover, its deep links and both image sizes tied to the catalog.
    scenes = re.findall(r'<button data-scene="([a-z0-9_]+)" aria-label="([^"]+)"', page)
    names = {item["id"]: item["name"] for item in catalog}
    require(len(scenes) == len(set(k for k, _ in scenes)) == 5, "home: five distinct scenes expected")
    require(f'href="#work-{scenes[0][0]}"' in page and f'src="media/home/{scenes[0][0]}.webp"' in page,
            "home: initial work and background must agree")
    for key, label in scenes:
        require(names.get(key) == label, f"home: missing or mislabelled work {key}")
        for suffix in ["", "-sm"]:
            path = SITE / "media/home" / f"{key}{suffix}.webp"
            require(path.is_file() and path.stat().st_size > 1000, f"home: missing {path.name}")
    for asset in ["media/home/wordmark.webp", "style.css", "home.css", "home.js", "catalog.js", "app.js"]:
        ref = re.escape(asset) + r'(?:\?v=[\w.-]+)?"'
        require((SITE / asset).is_file() and re.search(r'(?:src|href)="' + ref, page), f"home: missing {asset}")
    for name in (*SHOWCASE, *FILMS):
        for ext in ["mp4", "webp"]:
            require((SITE / "media" / f"{name}.{ext}").stat().st_size > 1000, f"{name}.{ext}")
    probe = shutil.which("ffprobe")
    require('<h2 id="works-title">作品图鉴</h2>' in page
            and '<h2 id="films-title">放映室</h2>' in page
            and '<strong>作品图鉴</strong>' in page,
            "site: check the collection and cinema labels")
    links = re.findall(r'<a\b([^>]*href="media/(\w+)\.mp4(?:\?v=[\d-]+)?"[^>]*)>(.*?)</a>', page, re.S)
    require(len(links) == len(FILMS) and {key for _, key, _ in links} == set(FILMS),
            "cinema: expected one card per film")
    for attributes, name, card in links:
        role, duration = FILMS[name]
        minutes, seconds = divmod(duration, 60)
        require(('id="official-trailer"' in attributes) == (name == "stage"),
                "cinema: the homepage must open stage")
        require(re.search(rf'src="media/{name}\.webp(?:\?v=[\d-]+)?"', card) and f"<span>{role}</span>" in card
                and f"{minutes:02}:{seconds:02}" in card,
                name + ": wrong poster, film role or duration")
        if probe:
            data = subprocess.check_output([
                probe, "-v", "error", "-show_streams", "-of", "json",
                str(SITE / "media" / (name + ".mp4"))
            ])
            streams = json.loads(data)["streams"]
            require(len(streams) == 1 and streams[0]["codec_type"] == "video",
                    name + ": the web edition must be silent")
            video = streams[0]
            require((video["codec_name"], video["width"], video["height"]) == ("h264", 1280, 720)
                    and video["avg_frame_rate"] == "30/1"
                    and abs(float(video["duration"]) - duration) < 0.04,
                    name + ": unexpected web edition")
    print("site OK: 5 home scenes, 46 projects, 4 show plans, 50 thumbnails, 4 demos, 3 films")
    if not probe:
        print("ffprobe unavailable, skipped stream checks")


def check_jar(path: Path) -> None:
    with zipfile.ZipFile(path) as z:
        names = set(z.namelist())
        require(len(names) == len(z.infolist()) and z.testzip() is None, "duplicate or corrupt entry")
        require("Lab.class" not in names and not any(n.startswith(("config/", "logs/", "saves/")) for n in names),
                "local files in release")
        require(z.read("LICENSE") == (ROOT / "LICENSE").read_bytes(), "Missing or stale VicColor license")
        fabric = "fabric.mod.json" in names
        loader = "fabric" if fabric else "forge"
        props = ROOT / loader / "mc-1.20.1/gradle.properties"
        version = re.search(r"(?m)^mod_version=(.+)$", props.read_text(encoding="utf-8"))[1].strip()
        if fabric:
            meta = json.loads(z.read("fabric.mod.json"))
            require(meta["id"] == "viccolor" and meta["version"] == version, "Fabric version")
            require(meta["depends"]["minecraft"] == "1.20.1", "Fabric game version")
            configs = [m if isinstance(m, str) else m["config"] for m in meta["mixins"]]
            require(any(isinstance(m, dict) and m["environment"] == "client" for m in meta["mixins"]), "client mixin scope")
        else:
            meta = tomllib.loads(z.read("META-INF/mods.toml").decode())
            require(meta["mods"][0]["version"] == version and meta["mods"][0]["modId"] == "viccolor", "Forge version")
            require(any(d["modId"] == "minecraft" and d["versionRange"] == "[1.20.1]"
                        for d in meta["dependencies"]["viccolor"]), "Forge game version")
            configs = ["viccolor.mixins.json"]
            require("META-INF/jarjar/metadata.json" in names, "Use the full Forge -all.jar")
        for config in configs:
            mix = json.loads(z.read(config))
            require(mix["refmap"] in names, f"{config}: missing refmap")
            for side in ("mixins", "client", "server"):
                for cls in mix.get(side, []):
                    name = (mix["package"] + "." + cls).replace(".", "/") + ".class"
                    require(name in names, name)
                    if fabric and side != "client":
                        body = z.read(name)
                        require(not (b"Lnet/fabricmc/api/Environment;" in body and b"CLIENT" in body),
                                f"server cannot load {name}")
        for component in ("python-resources", "python-language", "truffle-api", "exp4j"):
            require(any("/" + component + "-" in x and x.endswith(".jar") for x in names), component)
        for part in ("FxClient", "FxServer", "FxShowScreen", "FxStudioScreen", "FxFieldPass"):
            body = z.read(f"{PKG}/vfx/{part}.class")
            require(int.from_bytes(body[6:8], "big") == 61, part + ": expected Java 17")
        expected = [RES / "assets/viccolor/icon.png"]
        for prefix in (LIBRARY, THUMBS, "assets/viccolor/sequences/"):
            files = [f for f in (RES / prefix).rglob("*") if f.is_file()]
            require(files and len(files) == sum(x.startswith(prefix) and not x.endswith("/") for x in names), prefix)
            expected.extend(files)
        for f in expected:
            name = f.relative_to(RES).as_posix()
            require(z.read(name) == f.read_bytes(), f"{name} differs from the authoring assets")
        for ext in ["vsh", "fsh"]:
            require(z.read("assets/viccolor/shaders/core/field." + ext).startswith(b"#version 150"), "GLSL version")
        require(len([x for x in names if x.startswith("data/viccolor/effects/") and x.endswith(".py")]) >= 5, "effects")
    with path.open("rb") as raw:
        digest = hashlib.file_digest(raw, "sha256").hexdigest()
    print(f"{loader} {version} OK: {path.name}  sha256 {digest}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("jars", type=Path, nargs="*", help="1.20.1 Fabric or full Forge JARs")
    args = parser.parse_args()
    check_site()
    for jar in args.jars:
        check_jar(jar)
