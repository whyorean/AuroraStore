#
# SPDX-FileCopyrightText: 2026 Aurora OSS
# SPDX-License-Identifier: GPL-3.0-or-later
#

"""Check the current versionCode's changelogs against F-Droid's length limit.

Usage: python3 scripts/check-changelogs.py [versionCode]

Exits 1 if the en-US changelog is missing, empty or too long, and 3 if only
translations are too long.
"""

import re
import sys
from pathlib import Path

# F-Droid cuts "What's new" text off after this many characters.
LIMIT = 500

ROOT = Path(__file__).resolve().parent.parent
METADATA = ROOT / "fastlane/metadata/android"


def main() -> int:
    if len(sys.argv) > 1:
        version_code = sys.argv[1]
    else:
        gradle = (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")
        match = re.search(r"^\s*versionCode = (\d+)", gradle, re.MULTILINE)
        if not match:
            print("No versionCode in app/build.gradle.kts")
            return 1
        version_code = match[1]

    name = f"{version_code}.txt"
    english = METADATA / "en-US/changelogs" / name
    if not english.is_file() or not english.read_text(encoding="utf-8").strip():
        print(f"{english.relative_to(ROOT)} is missing or empty")
        return 1

    too_long = {}
    for path in sorted(METADATA.glob(f"*/changelogs/{name}")):
        length = len(path.read_text(encoding="utf-8").rstrip())
        if length > LIMIT:
            too_long[path.parent.parent.name] = length

    for locale, length in too_long.items():
        print(f"{locale}: {length} characters, over F-Droid's {LIMIT}")
    if "en-US" in too_long:
        return 1
    if too_long:
        print(f"F-Droid will cut these translations of {name} off.")
        return 3
    print(f"Every changelog for versionCode {version_code} fits F-Droid's limit.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
