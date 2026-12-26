#!/usr/bin/env bash
#
# SPDX-FileCopyrightText: 2026 Aurora OSS
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Usage: scripts/build-release-flavours.sh [flavor...]   (default: every flavor)

set -u

cd "$(dirname "$0")/.."

flavors=("$@")
if [ ${#flavors[@]} -eq 0 ]; then
    flavors=(vanilla huawei preload tv)
fi

logs=app/build/release-check
mkdir -p "$logs"

failed=0
for flavor in "${flavors[@]}"; do
    capitalized="$(printf '%s' "${flavor:0:1}" | tr '[:lower:]' '[:upper:]')${flavor:1}"
    log="$logs/$flavor.log"
    started=$SECONDS

    printf '%-8s ' "$flavor"
    if ./gradlew "assemble${capitalized}Release" >"$log" 2>&1; then
        apk=$(ls app/build/outputs/apk/"$flavor"/release/*.apk 2>/dev/null | head -n 1)
        size=$(wc -c <"$apk" | awk '{ printf "%.1f MB", $1 / 1048576 }')
        note=""
        case "$apk" in
            *-unsigned.apk) note="  (unsigned: no signing.properties)" ;;
        esac
        printf 'OK      %4ss  %s, %s%s\n' "$((SECONDS - started))" "$apk" "$size" "$note"
    else
        failed=$((failed + 1))
        printf 'FAILED  %4ss  log: %s\n' "$((SECONDS - started))" "$log"
        sed -n '/What went wrong/,/^\* Try/p' "$log" | sed '$d' | sed 's/^/           /'
    fi
done

echo
if [ "$failed" -eq 0 ]; then
    echo "All ${#flavors[@]} release builds passed."
else
    echo "$failed of ${#flavors[@]} release builds failed."
    exit 1
fi
