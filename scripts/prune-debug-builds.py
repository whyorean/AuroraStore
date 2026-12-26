#
# SPDX-FileCopyrightText: 2026 Aurora OSS
# SPDX-License-Identifier: GPL-3.0-or-later
#

"""Delete all but the newest debug APKs from the generic package CI uploads them to.

Usage: python3 scripts/prune-debug-builds.py <name> <version> <keep>

Runs in GitLab CI: needs CI_API_V4_URL, CI_PROJECT_ID and CI_JOB_TOKEN. Deleting
package files needs the pipeline to be started by a Maintainer or Owner.
"""

import json
import os
import sys
import urllib.error
import urllib.parse
import urllib.request

API = os.environ["CI_API_V4_URL"]
PROJECT = os.environ["CI_PROJECT_ID"]
TOKEN = os.environ["CI_JOB_TOKEN"]


def call(method: str, path: str, query: dict | None = None):
    url = f"{API}/projects/{PROJECT}/{path}"
    if query:
        url += "?" + urllib.parse.urlencode(query)
    request = urllib.request.Request(url, method=method, headers={"JOB-TOKEN": TOKEN})
    with urllib.request.urlopen(request) as response:
        body = response.read()
    return json.loads(body) if body else None


def paged(path: str, query: dict) -> list:
    items, page = [], 1
    while batch := call("GET", path, {**query, "per_page": 100, "page": page}):
        items += batch
        page += 1
    return items


def main() -> int:
    name, version, keep = sys.argv[1], sys.argv[2], int(sys.argv[3])

    packages = paged("packages", {"package_type": "generic", "package_name": name})
    package = next(
        (p for p in packages if p["name"] == name and p["version"] == version), None
    )
    if package is None:
        print(f"No generic package {name}/{version}")
        return 1

    files = paged(f"packages/{package['id']}/package_files", {})
    stale = sorted(files, key=lambda f: f["id"], reverse=True)[keep:]
    for file in stale:
        call("DELETE", f"packages/{package['id']}/package_files/{file['id']}")
        print(f"Deleted {file['file_name']} ({file['created_at']})")
    print(f"Kept the newest {len(files) - len(stale)} of {len(files)} files.")
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except urllib.error.HTTPError as error:
        print(f"{error.code} {error.reason} from {error.url}")
        sys.exit(1)
