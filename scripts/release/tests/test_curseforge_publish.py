import contextlib
import hashlib
import io
import json
import os
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.join(os.path.dirname(__file__), ".."))
import curseforge_publish as cf  # noqa: E402

ENV = {"CURSEFORGE_TOKEN": "secret-token", "CURSEFORGE_API_KEY": "secret-key"}
VERSIONS = [{"id": 1, "name": "26.3"}, {"id": 2, "name": "NeoForge"}]


class Fake:
    def __init__(self, files=(), versions=VERSIONS, post=(200, b'{"id": 42}'), post_error=None):
        self.files, self.versions, self.post, self.post_error = list(files), versions, post, post_error
        self.posts = 0

    def __call__(self, method, url, headers, body=None):
        if method == "POST":
            self.posts += 1
            if self.post_error:
                raise self.post_error
            return self.post
        if "game/versions" in url:
            return 200, json.dumps(self.versions).encode()
        return 200, json.dumps({"data": [{"fileName": f} for f in self.files]}).encode()


class PublishTest(unittest.TestCase):
    def setUp(self):
        self.dir = tempfile.TemporaryDirectory()
        self.addCleanup(self.dir.cleanup)
        self.jar = os.path.join(self.dir.name, "autopickupmod-3.2.0.jar")
        with open(self.jar, "wb") as handle:
            handle.write(b"jar-bytes")

    def run_main(self, fake, *extra, env=ENV, version="3.2.0"):
        argv = ["--jar", self.jar, "--version", version, "--project-id", "1",
                "--game-version", "26.3", "--game-version", "NeoForge", *extra]
        out, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
            code = cf.main(argv, transport=fake, env=env)
        return code, out.getvalue() + err.getvalue()

    def test_uploads_once_and_never_logs_secrets(self):
        fake = Fake()
        code, output = self.run_main(fake)
        self.assertEqual((code, fake.posts), (0, 1))
        self.assertNotIn("secret", output)

    def test_dry_run_does_not_post(self):
        fake = Fake()
        code, _ = self.run_main(fake, "--dry-run")
        self.assertEqual((code, fake.posts), (0, 0))

    def test_missing_credentials_fail_before_any_request(self):
        fake = Fake()
        code, _ = self.run_main(fake, env={"CURSEFORGE_TOKEN": "x"})
        self.assertEqual((code, fake.posts), (1, 0))

    def test_duplicate_file_blocks_upload(self):
        fake = Fake(files=["autopickupmod-3.2.0.jar"])
        code, output = self.run_main(fake)
        self.assertEqual((code, fake.posts), (1, 0))
        self.assertIn("already has", output)

    def test_unknown_game_version_blocks_upload(self):
        fake = Fake(versions=[{"id": 1, "name": "26.3"}])
        code, _ = self.run_main(fake)
        self.assertEqual((code, fake.posts), (1, 0))

    def test_malformed_game_versions_response_is_rejected(self):
        fake = Fake(versions={"oops": True})
        code, _ = self.run_main(fake)
        self.assertEqual((code, fake.posts), (1, 0))

    def test_artifact_identity_mismatch_blocks_upload(self):
        self.assertEqual(self.run_main(Fake(), "--sha256", "0" * 64)[0], 1)
        self.assertEqual(self.run_main(Fake(), version="9.9.9")[0], 1)
        good = hashlib.sha256(b"jar-bytes").hexdigest()
        self.assertEqual(self.run_main(Fake(), "--sha256", good)[0], 0)

    def test_timeout_is_ambiguous_and_not_retried(self):
        fake = Fake(post_error=TimeoutError("slow"))
        code, _ = self.run_main(fake)
        self.assertEqual((code, fake.posts), (2, 1))

    def test_unparseable_success_response_is_ambiguous(self):
        for post in [(200, b"<html>"), (200, b'{"id": "x"}'), (502, b"")]:
            fake = Fake(post=post)
            self.assertEqual(self.run_main(fake)[0], 2, post)
            self.assertEqual(fake.posts, 1)

    def test_client_error_is_definitive_failure(self):
        fake = Fake(post=(403, b"{}"))
        self.assertEqual(self.run_main(fake)[0], 1)


if __name__ == "__main__":
    unittest.main()
