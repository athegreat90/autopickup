#!/usr/bin/env python3
"""Compute the release version from the base mod_version and the existing tags.

An unreleased base is released as is; otherwise the patch after the highest existing
MAJOR.MINOR.* tag is used. Existing tags are read from stdin, one per line.
"""
import re
import sys

SEMVER = re.compile(r"^(\d+)\.(\d+)\.(\d+)$")


def next_version(base, tags):
    match = SEMVER.match(base)
    if not match:
        raise ValueError(f"mod_version '{base}' is not strict MAJOR.MINOR.PATCH.")
    major, minor, patch = (int(g) for g in match.groups())
    tags = {t.strip() for t in tags}
    if base not in tags:
        return base
    latest = patch
    for tag in tags:
        m = SEMVER.match(tag)
        if m and (int(m[1]), int(m[2])) == (major, minor):
            latest = max(latest, int(m[3]))
    return f"{major}.{minor}.{latest + 1}"


def read_base(properties_path):
    with open(properties_path, encoding="utf-8") as handle:
        for line in handle:
            if line.startswith("mod_version="):
                return line.split("=", 1)[1].strip()
    raise ValueError("mod_version not found in " + properties_path)


if __name__ == "__main__":
    try:
        print(next_version(read_base(sys.argv[1] if len(sys.argv) > 1 else "gradle.properties"), sys.stdin.read().splitlines()))
    except ValueError as error:
        print(f"::error::{error}", file=sys.stderr)
        sys.exit(1)
