#!/usr/bin/env python3
"""Fail-closed, immutable Tyr Library dependency lock and candidate archive checks."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import subprocess
import tempfile
import tomllib
import zipfile

ROOT = Path(__file__).resolve().parents[1]
LOCK = ROOT / "dependencies/tyr-library.json"
REPO = "Tyr-Development/Tyr-Library"
MOD = "tyr_library"
HEX40 = re.compile(r"[0-9a-f]{40}")
HEX64 = re.compile(r"[0-9a-f]{64}")
VERSION = re.compile(r"[0-9]+\.[0-9]+\.[0-9]+(?:-[0-9A-Za-z.-]+)?")

def require(ok, message):
    if not ok:
        raise ValueError(message)

def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()

def load_lock(path=LOCK):
    lock = json.loads(path.read_text(encoding="utf-8"))
    require(lock["schema"] == 1 and lock["repository"] == REPO and lock["mod_id"] == MOD, "Wrong Library lock identity")
    require(VERSION.fullmatch(lock["version"]) and HEX40.fullmatch(lock["development_source"]), "Invalid planned version or source ref")
    if lock["status"] == "pending":
        require(lock["release"] is None, "Pending lock must not contain a release receipt")
    else:
        require(lock["status"] == "verified", "Invalid Library lock status")
        r = lock["release"]
        version = lock["version"]
        base = f"https://github.com/{REPO}/releases/download/v{version}/"
        require(r["tag"] == "v" + version and HEX40.fullmatch(r["source_sha"]) and HEX40.fullmatch(r["source_tree"]), "Invalid release source identity")
        require(type(r["verification_run_id"]) is int and r["verification_run_id"] > 0, "Missing successful public verification receipt")
        require(r["jar_url"] == base + f"{MOD}-{version}.jar" and r["manifest_url"] == base + "release-manifest.json", "Not exact versioned Library URLs")
        require(HEX64.fullmatch(r["jar_sha256"]) and HEX64.fullmatch(r["manifest_sha256"]), "Missing exact release digests")
        require(type(r["jar_bytes"]) is int and r["jar_bytes"] > 0, "Missing release length")
    return lock

def verify_files(lock, jar, manifest):
    require(lock["status"] == "verified", "Library release not yet verified; no distributable build")
    r = lock["release"]
    version = lock["version"]
    require(jar.name == f"{MOD}-{version}.jar", "Unexpected Library JAR name")
    require(digest(manifest) == r["manifest_sha256"], "Library manifest digest mismatch")
    m = json.loads(manifest.read_text(encoding="utf-8"))
    require(m["schema"] == 1 and m["repository"] == REPO and m["mod_id"] == MOD and m["version"] == version and m["tag"] == r["tag"], "Library manifest identity mismatch")
    require(m["source_sha"] == r["source_sha"] and m["source_tree"] == r["source_tree"], "Library source receipt mismatch")
    require(m["main_ci"] is not None and m["junit"]["tests"] > 0 and not any(m["junit"][k] for k in ("failures", "errors", "skipped")), "Library release missing successful test receipt")
    require(m["jar"]["name"] == jar.name and m["jar"]["sha256"] == r["jar_sha256"] and m["jar"]["bytes"] == r["jar_bytes"], "Library manifest JAR mismatch")
    require(jar.stat().st_size == r["jar_bytes"] and digest(jar) == r["jar_sha256"], "Library JAR hash/length mismatch")
    with zipfile.ZipFile(jar) as z:
        require(z.testzip() is None, "Corrupt Library JAR")
        meta = tomllib.loads(z.read("META-INF/neoforge.mods.toml").decode())
        require(len(meta["mods"]) == 1 and meta["mods"][0]["modId"] == MOD and meta["mods"][0]["version"] == version, "Library native identity mismatch")
    print(f"PASS verified Library {version} {r['source_sha']} {r['jar_sha256']}")

def fetch(lock, dest):
    require(lock["status"] == "verified", "Library public verification pending")
    r = lock["release"]
    require(not dest.exists(), "Use a fresh dependency directory")
    dest.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=dest.parent) as tmp:
        stage = Path(tmp)
        jar = stage / f"{MOD}-{lock['version']}.jar"
        manifest = stage / "release-manifest.json"
        for url, target in ((r["manifest_url"], manifest), (r["jar_url"], jar)):
            subprocess.run(["curl", "--fail", "--location", "--proto", "=https", "--proto-redir", "=https",
                            "--connect-timeout", "20", "--max-time", "180", "--silent", "--show-error",
                            "--output", str(target), url], check=True)
        verify_files(lock, jar, manifest)
        dest.mkdir()
        jar.replace(dest / jar.name)
        manifest.replace(dest / manifest.name)

def verify_library_dependency(dependencies, version):
    library = [dep for dep in dependencies if dep["modId"] == MOD]
    if (len(library) != 1 or library[0].get("type") != "required"
            or library[0].get("side") != "BOTH" or library[0].get("ordering") != "AFTER"
            or library[0].get("versionRange") != f"[{version},)"):
        raise ValueError(f"Expected one required Tyr Library dependency [{version},) on both sides")


def verify_damage_hooks(names):
    # Library yields when either legacy owner hook is on the classpath, even if unregistered.
    for hook in ("MahouBoundaryDamageMixin", "MahouTerminalDamageMixin"):
        require(f"io/github/heatwaveqc/tyr/progression/mxp/mixin/{hook}.class" not in names,
                f"Legacy hook disables Library attribution: {hook}")


def verify_archive(lock, archive):
    require(lock["status"] == "verified", "No artifact without verified published Library")
    props = dict(line.split("=", 1) for line in (ROOT / "gradle.properties").read_text().splitlines() if "=" in line and not line.startswith("#"))
    require(archive.name == f"tyr_progression-{props['mod_version']}.jar", "Unexpected Progression artifact name")
    with zipfile.ZipFile(archive) as z:
        names = z.namelist()
        require(len(names) == len(set(names)) and z.testzip() is None, "Duplicate entries or corrupt Progression archive")
        m = tomllib.loads(z.read("META-INF/neoforge.mods.toml").decode())
        require(len(m["mods"]) == 1 and m["mods"][0]["modId"] == "tyr_progression" and m["mods"][0]["version"] == props["mod_version"], "Wrong Progression identity")
        verify_library_dependency(m["dependencies"]["tyr_progression"], lock["version"])
        verify_damage_hooks(names)
        allowed = ("io/github/heatwaveqc/tyr/progression/", "io/github/heatwaveqc/tmm/transformations/")
        require(all(n.startswith(allowed) for n in names if n.endswith(".class")), "Unexpected bundled dependency classes")
        require(not any(n.lower().endswith(".jar") or n.startswith(("design/", "compat/", "META-INF/jarjar/")) for n in names), "Bundled JAR or archived donor content")
        for n in ("LICENSE", "THIRD_PARTY_NOTICES.md", "tyr_progression/skill_key_catalog.json",
                  "assets/tyr_progression/dracolich/shared.mesh.json"):
            require(n in names and z.getinfo(n).file_size > 0, "Missing required archive content: " + n)
        require(not any(n.endswith("/AugmentState.class") or n.endswith("/Oritech.txt") for n in names), "Retired Oritech material in Progression archive")
        for notice in (ROOT / "third_party_licenses").rglob("*"):
            if notice.is_file():
                require("third_party_licenses/" + notice.relative_to(ROOT / "third_party_licenses").as_posix() in names, "Missing third-party notice")
        n = "tyr_progression_encounters.mixins.json"
        require(n not in names and all(x.get("config") != n for x in m.get("mixins", [])), "Dormant runtime feature leaked: " + n)
        from enchanting_activation import verify_enchanting_archive
        verify_enchanting_archive(z, m)
    print(f"PASS Progression archive {archive.name} {archive.stat().st_size} bytes SHA-256 {digest(archive)}")

def main():
    p = argparse.ArgumentParser()
    p.add_argument("mode", choices=("mode", "fetch", "verify", "archive"))
    p.add_argument("paths", nargs="*", type=Path)
    a = p.parse_args()
    lock = load_lock()
    if a.mode == "mode" and not a.paths:
        print("development" if lock["status"] == "pending" else "published")
    elif a.mode == "fetch" and len(a.paths) == 1:
        fetch(lock, a.paths[0])
    elif a.mode == "verify" and len(a.paths) == 2:
        verify_files(lock, *a.paths)
    elif a.mode == "archive" and len(a.paths) == 1:
        verify_archive(lock, a.paths[0])
    else:
        p.error("mode: no paths; fetch: fresh dir; verify: jar manifest; archive: Progression jar")

if __name__ == "__main__":
    main()
