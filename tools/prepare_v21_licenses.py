"""One-time working-tree migration for an authorized VicColor 2.1.0 release.

Dry run by default. --apply changes only the listed first-party source trees
and release metadata. No network calls, Git writes or publication.
"""
import argparse
import re
import shutil
import subprocess
import sys
import tempfile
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


def program_files():
    for folder in TREES:
        src = ROOT / folder / "src"
        for path in sorted(src.glob("*/java/com/viccolor/viccolor/**/*.java")):
            yield path
        shaders = src / "main/resources/assets/viccolor/shaders"
        for path in sorted(shaders.rglob("*")):
            if path.suffix in {".comp", ".vsh", ".fsh"}:
                yield path


def migration():
    """Validate the whole 2.0.0 baseline before writing anything."""
    edits = {}

    def replace(path, old, new):
        if path in edits:
            original, data = edits[path]
        else:
            original = data = path.read_bytes()
        if data.count(old) != 1:
            raise ValueError(f"Expected one old declaration in {path.relative_to(ROOT)}")
        edits[path] = original, data.replace(old, new)

    old_license = (TERMS / "MIT.txt").read_bytes()
    new_license = (TERMS / "GPL-3.0-only.txt").read_bytes()
    for name in ("LICENSE", "fabric/mc-26.1.2/LICENSE"):
        path = ROOT / name
        if path.read_bytes() != old_license:
            raise ValueError(f"Expected the original MIT notice in {name}")
        edits[path] = old_license, new_license
    for loader in LOADERS:
        module = ROOT / loader
        props = module / "gradle.properties"
        original = props.read_bytes()
        edits[props] = original, original
        if not re.search(rb"(?m)^mod_version=2\.0\.0\r?$", original):
            raise ValueError(f"Review {loader} version before migration")
        replace(props, b"mod_version=2.0.0", b"mod_version=2.1.0")
        if loader.startswith("fabric/"):
            replace(module / "src/main/resources/fabric.mod.json",
                    b'"license": "MIT"', f'"license": "{LICENSE_REF}"'.encode())
        else:
            replace(props, b"mod_license=MIT", f"mod_license={LICENSE_REF}".encode())

    for path in program_files():
        data = path.read_bytes()
        if b"SPDX-License-Identifier:" in data or b"Minecraft-linking-exception.txt" in data:
            raise ValueError(f"Review existing license in {path.relative_to(ROOT)}")
        newline = b"\r\n" if b"\r\n" in data else b"\n"
        header = HEADER.replace(b"\n", newline)
        if path.suffix == ".java":
            if not data.startswith(b"package com.viccolor.viccolor"):
                raise ValueError(f"Check Java provenance in {path.relative_to(ROOT)}")
            edits[path] = data, header + data
        else:
            # The GLSL version directive must remain the first line.
            version, sep, rest = data.partition(b"\n")
            if not version.startswith(b"#version ") or not sep:
                raise ValueError(f"Check shader version in {path.relative_to(ROOT)}")
            edits[path] = data, version + sep + header + rest
    if any(path.is_symlink() or not path.resolve().is_relative_to(ROOT) for path in edits):
        raise ValueError("Refusing to update linked or external files")
    return edits


def verify():
    result = subprocess.run([sys.executable, "-B", "tools/check_licenses.py"], cwd=ROOT)
    if result.returncode:
        raise ValueError("Check the source tree and license texts before continuing")


def write_checked(path, expected, replacement):
    """Replace a file only if it still matches the bytes read during planning."""
    relative = path.relative_to(ROOT)
    if path.is_symlink() or not path.resolve().is_relative_to(ROOT):
        raise ValueError(f"Linked or external file: {relative}")
    with tempfile.NamedTemporaryFile(dir=path.parent, delete=False) as handle:
        temp = Path(handle.name)
    try:
        temp.write_bytes(replacement)
        shutil.copymode(path, temp)
        if path.read_bytes() != expected:
            raise ValueError(f"Concurrent edit in {relative}")
        temp.replace(path)
    finally:
        if temp.exists():
            temp.chmod(0o600)
            temp.unlink()


def apply_changes(changes):
    touched = []
    try:
        for path, (original, updated) in changes.items():
            write_checked(path, original, updated)
            touched.append(path)
        verify()
    except BaseException as error:
        failed = []
        for path in reversed(touched):
            original, updated = changes[path]
            try:
                write_checked(path, updated, original)
            except (OSError, ValueError):
                # Keep independent edits intact and continue restoring other files.
                failed.append(str(path.relative_to(ROOT)))
        if failed:
            raise ValueError("Review files not restored: " + ", ".join(failed)) from error
        raise


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apply", action="store_true",
                        help="Apply the reviewed transition to this 2.0.0 checkout")
    args = parser.parse_args()
    try:
        verify()
        changes = migration()
        if args.apply:
            apply_changes(changes)
    except (ValueError, OSError) as error:
        parser.error(str(error))
    print(f"{'Updated' if args.apply else 'Would update'} {len(changes)} files for 2.1.0")
