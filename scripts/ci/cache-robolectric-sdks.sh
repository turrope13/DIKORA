#!/usr/bin/env bash
set -euo pipefail

cache_sdk() (
    local version=$1 checksum=$2
    local artifact="android-all-instrumented-$version.jar"
    local relative_path="org/robolectric/android-all-instrumented/$version"
    local cache_dir="$HOME/.m2/repository/$relative_path"
    local target="$cache_dir/$artifact"
    mkdir -p "$cache_dir"

    if [[ -f "$target" ]] && printf '%s  %s\n' "$checksum" "$target" | sha512sum -c --status; then
        return
    fi

    local pending
    pending=$(mktemp "$cache_dir/.sdk.XXXXXX")
    trap 'unlink "$pending" 2>/dev/null || true' EXIT
    local mirror
    for mirror in https://repo.maven.apache.org/maven2 https://maven-central.storage-download.googleapis.com/maven2; do
        if curl --fail --silent --show-error --location --retry 2 --retry-delay 2 \
            --connect-timeout 10 --max-time 90 "$mirror/$relative_path/$artifact" -o "$pending" &&
            printf '%s  %s\n' "$checksum" "$pending" | sha512sum -c --status; then
            mv "$pending" "$target"
            echo "Verified Robolectric SDK $version"
            return
        fi
    done
    echo "Unable to download and verify Robolectric SDK $version" >&2
    return 1
)

# Instrumented jars used by Robolectric 4.14.1 for SDK 26, 27, 34 and 35.
# Pin Maven Central's SHA-512 digests for every supported origin.
cache_sdk 8.0.0_r4-robolectric-r1-i7 c55e2053f3ae35d617ce02b0ecd311c1f72fcd671eaff873fb203e106b2dc444b870677b71be546a062045fc0a473926bb1668bd43f9051176826aab3f732aab
cache_sdk 8.1.0-robolectric-4611349-i7 f6b923d67e9165f35592f1baa007f9c25906c2b81b1474ec4e20e2886f5e8bfe2893abaf08b35b8c9d480599620998c65177ef5d0e3b1b5bae89b55dad18e79b
cache_sdk 14-robolectric-10818077-i7 7cdc0b1306e7865f1acd25a363073149654caee5b8e278c5ae37ff4724185724eff39f0b0111800b521e640bb28698d9d2e655134a801569a0f07470e7b5f455
cache_sdk 15-robolectric-12650502-i7 87bdd0341838f5f630e1ff412ab29cb2f06e0f8cb7751f14679d11b4ee6084873001f8f6a8581ae6e139fa7c9a654b632412827430f984ebecc3c2588674f7e7
