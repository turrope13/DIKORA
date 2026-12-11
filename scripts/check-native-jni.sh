#!/usr/bin/env bash
set -euo pipefail

if (( $# != 1 )) || [[ ! -d "$1" ]]; then
    echo "Usage: $0 <native build output directory>" >&2
    exit 2
fi
root=$1
list=$(mktemp)
trap 'rm -f -- "$list"' EXIT
find "$root" -type f -name 'libdikora_llama_jni.so' -print0 > "$list"
mapfile -d '' -t libraries < "$list"
if (( ${#libraries[@]} == 0 )); then
    echo "No JNI libraries found" >&2
    exit 1
fi

required=(
    'Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeInit'
    'Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeLoadModel'
    'Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeCreateContext'
    'Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeTokenize'
    'Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeEval'
    'Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeSampleNext'
    'Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeTokenPiece'
    'Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeIsEog'
    'Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeFreeContext'
    'Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeFreeModel'
    'Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeGetModelArch'
)

for library in "${libraries[@]}"; do
    echo "Checking $library"
    headers=$(readelf --wide --file-header "$library")
    if ! grep -Eq '^[[:space:]]*Class:[[:space:]]+ELF64[[:space:]]*$' <<< "$headers" ||
        ! grep -Eq '^[[:space:]]*Machine:[[:space:]]+AArch64[[:space:]]*$' <<< "$headers"; then
        echo "Expected ELF64 AArch64: $library" >&2
        exit 1
    fi
    # --defined-only excludes imported/undefined symbols. Match complete names.
    exports=$(nm -D --defined-only --format=posix "$library")
    for symbol in "${required[@]}"; do
        if ! awk -v expected="$symbol" '$1 == expected && $2 ~ /^[TW]$/ { found=1 } END { exit !found }' <<< "$exports"; then
            echo "Missing defined JNI function: $symbol in $library" >&2
            exit 1
        fi
    done
    bash "$(dirname "$0")/check-native-16k.sh" "$(dirname "$library")"
done

echo "Verified ${#libraries[@]} ARM64 JNI libraries"
