#!/usr/bin/env bash
set -euo pipefail

if (( $# != 1 )) || [[ ! -d "$1" ]]; then
    echo "Использование: $0 <каталог нативных библиотек выбранной сборки>" >&2
    exit 2
fi

status=0
count=0
while IFS= read -r -d '' library; do
    (( count += 1 ))
    echo "$library"
    if ! headers=$(readelf --wide --program-headers "$library"); then
        status=1
        continue
    fi
    loads=0
    while read -r kind offset address physical file_size memory_size rest; do
        [[ "$kind" == LOAD ]] || continue
        (( loads += 1 ))
        alignment=${rest##* }
        if (( alignment < 16384 || (address - offset) % 16384 != 0 )); then
            echo "  Несовместимый сегмент LOAD: смещение $offset, адрес $address, выравнивание $alignment" >&2
            status=1
        fi
    done <<< "$headers"
    if (( loads == 0 )); then
        echo "  Сегменты LOAD отсутствуют" >&2
        status=1
    fi
    readelf --wide --dynamic "$library" | awk '/NEEDED/ { print "  " $NF }'
done < <(find "$1" -type f -name '*.so' -print0)

if (( count == 0 )); then
    echo "В каталоге нет библиотек .so" >&2
    exit 2
fi

exit "$status"
