#!/usr/bin/env bash
set -euo pipefail
source "$(dirname "$0")/cache-robolectric-sdks.sh"

scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
export HOME="$scratch/home"
mkdir -p "$HOME"
export MOCK_TRACE="$scratch/trace"
export MOCK_MODE=failover
export MOCK_PAYLOAD="$scratch/payload"
printf 'synthetic verified runtime\n' > "$MOCK_PAYLOAD"
checksum=$(sha512sum "$MOCK_PAYLOAD" | cut -d ' ' -f 1)

# No real network requests; the production function still uses real SHA-512.
curl() {
    local url='' destination=''
    while (($#)); do
        case "$1" in
            https://*) url=$1; shift ;;
            -o) destination=$2; shift 2 ;;
            *) shift ;;
        esac
    done
    [[ -n "$url" && -n "$destination" ]]
    printf '%s\n' "$url" >> "$MOCK_TRACE"
    case "$MOCK_MODE" in
        failover)
            if [[ "$url" == https://repo.maven.apache.org/* ]]; then
                printf 'corrupted\n' > "$destination"
            else
                cp "$MOCK_PAYLOAD" "$destination"
            fi ;;
        failed)
            printf 'partial\n' > "$destination"
            return 28 ;;
        corrupt)
            printf 'bad digest\n' > "$destination" ;;
        *) return 99 ;;
    esac
}

target_for() {
    printf '%s/.m2/repository/org/robolectric/android-all-instrumented/%s/android-all-instrumented-%s.jar' "$HOME" "$1" "$1"
}

cache_sdk test-a "$checksum"
cmp "$MOCK_PAYLOAD" "$(target_for test-a)"
[[ $(wc -l < "$MOCK_TRACE") -eq 2 ]]
grep -q '^https://repo.maven.apache.org/' "$MOCK_TRACE"
grep -q '^https://maven-central.storage-download.googleapis.com/' "$MOCK_TRACE"

# A valid cached file requires no network; a corrupt one must be replaced only on verified success.
cache_sdk test-a "$checksum"
[[ $(wc -l < "$MOCK_TRACE") -eq 2 ]]
printf 'old invalid file\n' > "$(target_for test-a)"
MOCK_MODE=failed
if cache_sdk test-a "$checksum"; then exit 1; fi
[[ $(wc -l < "$MOCK_TRACE") -eq 6 ]]
[[ $(cat "$(target_for test-a)") == 'old invalid file' ]]

MOCK_MODE=corrupt
if cache_sdk test-b "$checksum"; then exit 1; fi
[[ $(wc -l < "$MOCK_TRACE") -eq 10 ]]
[[ ! -e "$(target_for test-b)" ]]
[[ -z $(find "$HOME" -name '.sdk.*' -print -quit) ]]
# A failed promotion must not be reported as a successful download.
MOCK_MODE=failover
mkdir -p "$(target_for test-c)"
if cache_sdk test-c "$checksum"; then exit 1; fi
[[ -d "$(target_for test-c)" ]]
[[ -z $(find "$HOME" -name '.sdk.*' -print -quit) ]]
echo 'Robolectric cache policy tests passed'
