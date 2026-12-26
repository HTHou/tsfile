set -eu
dest=$1
mkdir -p "$dest"
{ uname -smr; (lscpu || sysctl -n machdep.cpu.brand_string); java -version; shasum -a 256 pages.bin; } > "$dest/env" 2>&1
for group in ${GROUPS_RUN:-page hash variant};do
r=0
for order in "0 1 3 2" "1 2 0 3" "2 3 1 0" "3 0 2 1"; do
r=$((r+1))
for idx in $order;do
versions=(1.11.4 1.15.0 1.16.0 1.17.0);v=${versions[$idx]};tag=$v;patch=;arg=
if [ "$group" = variant ];then
variants=(stock v4 v9 v10);tag=${variants[$idx]};v=1.17.0
if [ "$tag" != stock ];then patch="$tag:";arg=$tag;fi
fi
file=$dest/$group-$tag-$r
echo "$(date) $file"
java -Dseed=$r -Xms512m -Xmx512m -cp "${patch}classes:lib/*:lz4-java-$v.jar" bench.Codec "$group" "$file" $arg > current.log || { tail -50 current.log; exit 1; }
grep -E '^(LOADED|IMPL)' current.log > "$file.impl"
done
done
done
