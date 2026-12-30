import hashlib
import json
from pathlib import Path
import tempfile
import unittest
import zipfile
import library_artifact as lib

class LibraryLockTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name)
        self.lock = {"schema": 1, "repository": lib.REPO, "mod_id": lib.MOD,
                     "version": "0.2.0", "status": "pending", "development_source": "a"*40, "release": None}
    def read(self):
        p = self.root / "lock.json"
        p.write_text(json.dumps(self.lock))
        return lib.load_lock(p)
    def fixture(self):
        jar = self.root / "tyr_library-0.2.0.jar"
        with zipfile.ZipFile(jar, "w") as z:
            z.writestr("META-INF/neoforge.mods.toml", '[[mods]]\nmodId="tyr_library"\nversion="0.2.0"\n')
        m = {"schema": 1, "repository": lib.REPO, "mod_id": lib.MOD, "version": "0.2.0",
             "tag": "v0.2.0", "source_sha": "b"*40, "source_tree": "c"*40, "main_ci": {"run": 1},
             "junit": {"tests": 1, "failures": 0, "errors": 0, "skipped": 0},
             "jar": {"name": jar.name, "sha256": lib.digest(jar), "bytes": jar.stat().st_size}}
        manifest = self.root / "release-manifest.json"
        manifest.write_text(json.dumps(m))
        base = f"https://github.com/{lib.REPO}/releases/download/v0.2.0/"
        self.lock.update(status="verified", release={"tag": "v0.2.0", "source_sha": m["source_sha"],
            "source_tree": m["source_tree"], "verification_run_id": 123,
            "jar_url": base+jar.name, "manifest_url": base+manifest.name,
            "jar_sha256": lib.digest(jar), "manifest_sha256": lib.digest(manifest), "jar_bytes": jar.stat().st_size})
        return jar, manifest
    def test_library_runtime_minimum(self):
        check = lib.verify_library_dependency
        dep = {"modId": "tyr_library", "type": "required", "side": "BOTH",
               "ordering": "AFTER", "versionRange": "[0.4.0,)"}
        check([dep], "0.4.0")
        for deps in ([], [dep, dep], [dict(dep, type="optional")], [dict(dep, side="CLIENT")],
                     [dict(dep, ordering="NONE")], [dict(dep, versionRange="[0.4.0]")],
                     [dict(dep, versionRange="[0.5.0,)")], [dict(dep, versionRange="[0.3.0,)")]):
            with self.subTest(deps=deps), self.assertRaises(ValueError):
                check(deps, "0.4.0")

    def test_either_legacy_owner_disables_library(self):
        package = "io/github/heatwaveqc/tyr/progression/mxp/mixin/"
        lib.verify_damage_hooks([package + "MahouDrainLifeCapacityMixin.class"])
        for hook in ("MahouBoundaryDamageMixin", "MahouTerminalDamageMixin"):
            with self.subTest(hook=hook), self.assertRaisesRegex(ValueError, "Legacy hook disables"):
                lib.verify_damage_hooks([f"{package}{hook}.class"])

    def test_pending_is_not_distributable(self):
        lock = self.read()
        with self.assertRaises(ValueError):
            lib.fetch(lock, self.root / "download")
        with self.assertRaises(ValueError):
            lib.verify_archive(lock, self.root / "fake.jar")
        self.assertFalse((self.root / "download").exists())
    def test_verified_fixture_and_corruption(self):
        jar, manifest = self.fixture()
        lock = self.read()
        lib.verify_files(lock, jar, manifest)
        jar.write_bytes(b"tampered")
        with self.assertRaises(ValueError):
            lib.verify_files(lock, jar, manifest)
    def test_wrong_origin_and_missing_receipt(self):
        self.fixture()
        self.lock["release"]["jar_url"] = "https://example.org/wrong.jar"
        with self.assertRaises(ValueError):
            self.read()
        self.fixture()
        self.lock["release"]["verification_run_id"] = 0
        with self.assertRaises(ValueError):
            self.read()
    def test_manifest_tampering(self):
        jar, manifest = self.fixture()
        lock = self.read()
        manifest.write_text("{}")
        with self.assertRaises(ValueError):
            lib.verify_files(lock, jar, manifest)

if __name__ == "__main__":
    unittest.main()
