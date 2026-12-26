#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"
export LC_ALL=C
sha256sum -c SHA256SUMS
uname -sm
if command -v lscpu >/dev/null; then lscpu | grep -E 'Architecture|Model name|Hypervisor'; fi
java -version
javac -cp lz4-java-1.11.4.jar Bench.java Cross.java
java -cp .:lz4-java-1.11.4.jar Cross 1.11.4 write
dir=$(mktemp -d ./results.XXXXXX)
echo "$dir"
for cls in Bench Cross; do
for v in 1.11.4 1.15.0 1.16.0 1.17.0 1.15.0 1.17.0 1.11.4 1.16.0 1.16.0 1.11.4 1.17.0 1.15.0 1.17.0 1.16.0 1.15.0 1.11.4; do
echo "$cls $v $(uptime)" >> "$dir/load.log"
java -Xms512m -Xmx512m -cp ".:lz4-java-$v.jar" "$cls" "$v" > "$dir/latest"
grep -q 'LZ4Factory:JNI' "$dir/latest" || { echo 'JNI unavailable'; exit 1; }
cat "$dir/latest" >> "$dir/$cls.txt"
done
python3 summary.py "$dir/$cls.txt"
done
