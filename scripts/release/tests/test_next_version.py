import os
import sys
import unittest

sys.path.insert(0, os.path.join(os.path.dirname(__file__), ".."))
from next_version import next_version  # noqa: E402


class NextVersionTest(unittest.TestCase):
    def test_unreleased_base_is_released_as_is(self):
        self.assertEqual(next_version("3.2.0", ["3.1.0", "3.1.1"]), "3.2.0")

    def test_released_base_bumps_after_highest_patch(self):
        self.assertEqual(next_version("3.1.0", ["3.1.0", "3.1.1", "3.2.0"]), "3.1.2")

    def test_other_minor_and_prerelease_tags_are_ignored(self):
        self.assertEqual(next_version("3.1.0", ["3.1.0", "3.10.5", "3.1.0-RC1", "v3.1.9"]), "3.1.1")

    def test_malformed_base_is_rejected(self):
        for bad in ["3.1", "3.1.0-RC1", "x.y.z", ""]:
            with self.assertRaises(ValueError):
                next_version(bad, [])


if __name__ == "__main__":
    unittest.main()
