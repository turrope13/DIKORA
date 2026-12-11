#!/usr/bin/env bash
set -euo pipefail
scripts=$(cd "$(dirname "$0")/.." && pwd)
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
mkdir -p "$scratch/bin" "$scratch/build/first" "$scratch/build/second"
export PATH="$scratch/bin:$PATH"
export MOCK_SYMBOLS="$scratch/symbols"
export MOCK_MODE=valid
cat > "$MOCK_SYMBOLS" <<'SYMBOLS'
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeInit T 0 1
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeLoadModel T 0 1
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeCreateContext T 0 1
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeTokenize T 0 1
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeEval T 0 1
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeSampleNext T 0 1
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeTokenPiece T 0 1
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeIsEog T 0 1
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeFreeContext T 0 1
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeFreeModel T 0 1
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeGetModelArch T 0 1
SYMBOLS
cat > "$scratch/bin/readelf" <<'MOCK'
#!/usr/bin/env bash
case "$2" in
    --file-header)
        echo '  Class: ELF64'
        if [[ "$MOCK_MODE" == wrong_arch && "$3" == */second/* ]]; then
            echo '  Machine: Advanced Micro Devices X86-64'
        else
            echo '  Machine: AArch64'
        fi ;;
    --program-headers)
        case "$MOCK_MODE" in
            bad_align) echo '  LOAD 0x0 0x0 0x0 0x1 0x1 R E 0x1000' ;;
            malformed) echo '  LOAD 0x0 0x0 0x0 0x1 0x1 R E invalid' ;;
            incongruent) echo '  LOAD 0x4000 0x0 0x0 0x1 0x1 R E 0x8000' ;;
            no_load) echo '  NOTE 0x0 0x0 0x0 0x1 0x1 R 0x4000' ;;
            *) echo '  LOAD 0x0 0x0 0x0 0x1 0x1 R E 0x4000' ;;
        esac ;;
    --dynamic) echo '  (NEEDED) Shared library: [libc.so]' ;;
    *) exit 99 ;;
esac
MOCK
cat > "$scratch/bin/nm" <<'MOCK'
#!/usr/bin/env bash
[[ "$1" == -D && "$2" == --defined-only && "$3" == --format=posix ]] || exit 99
if [[ "$MOCK_MODE" == partial_symbol && "$4" == */second/* ]]; then
    sed '1s/ T /_extra T /' "$MOCK_SYMBOLS"
elif [[ "$MOCK_MODE" == undefined_symbol && "$4" == */second/* ]]; then
    sed '1s/ T / U /' "$MOCK_SYMBOLS"
else
    cat "$MOCK_SYMBOLS"
fi
MOCK
chmod +x "$scratch/bin/readelf" "$scratch/bin/nm"
touch "$scratch/build/first/libdikora_llama_jni.so" "$scratch/build/second/libdikora_llama_jni.so"
bash "$scripts/check-native-jni.sh" "$scratch/build"
for mode in wrong_arch partial_symbol undefined_symbol bad_align malformed incongruent no_load; do
    export MOCK_MODE="$mode"
    if bash "$scripts/check-native-jni.sh" "$scratch/build"; then
        echo "Unexpected acceptance: $mode" >&2
        exit 1
    fi
done
mkdir "$scratch/empty"
if bash "$scripts/check-native-jni.sh" "$scratch/empty"; then exit 1; fi
echo 'Native verification policy tests passed'
