#!/usr/bin/env python3
"""Upload one release jar to CurseForge, failing closed on anything ambiguous.

Secrets come from the environment only and are never printed:
  CURSEFORGE_TOKEN     author API token (upload API)
  CURSEFORGE_API_KEY   Core API key, used to detect an already uploaded file
The upload POST is never retried: an unclear outcome fails the run, and the next run
finds the file through the Core API before uploading again.
"""
import argparse
import hashlib
import json
import os
import sys
import urllib.error
import urllib.request
import uuid

UPLOAD_API = "https://minecraft.curseforge.com/api"
CORE_API = "https://api.curseforge.com/v1"
TIMEOUT = 60


class PublishError(Exception):
    """Definitive failure: nothing was uploaded."""


class AmbiguousUpload(PublishError):
    """The upload may or may not have been accepted; never retry blindly."""


def http(method, url, headers, body=None):
    request = urllib.request.Request(url, data=body, headers=headers, method=method)
    try:
        with urllib.request.urlopen(request, timeout=TIMEOUT) as response:
            return response.status, response.read()
    except urllib.error.HTTPError as error:
        return error.code, error.read()


def get_json(transport, url, headers):
    status, body = transport("GET", url, headers)
    if status != 200:
        raise PublishError(f"GET {url} returned HTTP {status}")
    try:
        return json.loads(body)
    except ValueError as error:
        raise PublishError(f"GET {url} returned invalid JSON") from error


def resolve_game_versions(transport, token, names):
    data = get_json(transport, f"{UPLOAD_API}/game/versions", {"X-Api-Token": token})
    if not isinstance(data, list):
        raise PublishError("game versions response is not a list")
    by_name = {}
    for item in data:
        if isinstance(item, dict) and isinstance(item.get("id"), int) and isinstance(item.get("name"), str):
            by_name.setdefault(item["name"], item["id"])
    missing = [n for n in names if n not in by_name]
    if missing:
        raise PublishError(f"CurseForge does not know game versions: {', '.join(missing)}")
    return [by_name[n] for n in names]


def already_uploaded(transport, api_key, project_id, file_name):
    index = 0
    while True:
        data = get_json(transport, f"{CORE_API}/mods/{project_id}/files?index={index}&pageSize=50", {"x-api-key": api_key})
        files = data.get("data") if isinstance(data, dict) else None
        if not isinstance(files, list):
            raise PublishError("files response has no 'data' list")
        if any(isinstance(f, dict) and f.get("fileName") == file_name for f in files):
            return True
        if len(files) < 50:
            return False
        index += 50


def multipart(metadata, file_name, content):
    boundary = uuid.uuid4().hex
    parts = [
        f'--{boundary}\r\nContent-Disposition: form-data; name="metadata"\r\n\r\n{json.dumps(metadata)}\r\n'.encode(),
        f'--{boundary}\r\nContent-Disposition: form-data; name="file"; filename="{file_name}"\r\n'
        "Content-Type: application/java-archive\r\n\r\n".encode(),
        content,
        f"\r\n--{boundary}--\r\n".encode(),
    ]
    return f"multipart/form-data; boundary={boundary}", b"".join(parts)


def publish(transport, args, token, api_key):
    if not os.path.isfile(args.jar):
        raise PublishError(f"jar not found: {args.jar}")
    file_name = os.path.basename(args.jar)
    if args.version not in file_name:
        raise PublishError(f"jar '{file_name}' does not carry version {args.version}")
    with open(args.jar, "rb") as handle:
        content = handle.read()
    digest = hashlib.sha256(content).hexdigest()
    if args.sha256 and args.sha256.lower() != digest:
        raise PublishError("jar sha256 differs from the build output")
    if already_uploaded(transport, api_key, args.project_id, file_name):
        raise PublishError(f"CurseForge already has '{file_name}'")
    ids = resolve_game_versions(transport, token, args.game_version)
    if args.dry_run:
        print(f"dry-run ok: {file_name} sha256={digest} gameVersions={ids}")
        return None
    metadata = {
        "changelog": args.changelog,
        "changelogType": "markdown",
        "displayName": args.version,
        "gameVersions": ids,
        "releaseType": args.release_type,
    }
    content_type, body = multipart(metadata, file_name, content)
    try:
        status, response = transport(
            "POST", f"{UPLOAD_API}/projects/{args.project_id}/upload-file",
            {"X-Api-Token": token, "Content-Type": content_type}, body)
    except OSError as error:
        raise AmbiguousUpload(f"upload outcome unknown ({type(error).__name__}); re-run to re-check") from error
    if 400 <= status < 500:
        raise PublishError(f"CurseForge rejected the upload (HTTP {status})")
    try:
        file_id = json.loads(response)["id"]
    except (ValueError, KeyError, TypeError):
        file_id = None
    if status != 200 or not isinstance(file_id, int):
        raise AmbiguousUpload(f"upload outcome unclear (HTTP {status}); re-run to re-check")
    print(f"uploaded {file_name} as CurseForge file {file_id}")
    return file_id


def main(argv=None, transport=http, env=None):
    env = os.environ if env is None else env
    parser = argparse.ArgumentParser()
    parser.add_argument("--jar", required=True)
    parser.add_argument("--version", required=True)
    parser.add_argument("--project-id", required=True)
    parser.add_argument("--game-version", action="append", required=True)
    parser.add_argument("--release-type", choices=["alpha", "beta", "release"], default="release")
    parser.add_argument("--changelog", default="")
    parser.add_argument("--sha256")
    parser.add_argument("--dry-run", action="store_true")
    args = parser.parse_args(argv)
    token, api_key = env.get("CURSEFORGE_TOKEN"), env.get("CURSEFORGE_API_KEY")
    if not token or not api_key:
        print("::error::CURSEFORGE_TOKEN and CURSEFORGE_API_KEY must be set.", file=sys.stderr)
        return 1
    try:
        publish(transport, args, token, api_key)
    except PublishError as error:
        print(f"::error::{error}", file=sys.stderr)
        return 2 if isinstance(error, AmbiguousUpload) else 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
