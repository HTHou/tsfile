set -eu
dest=$1
mkdir -p "$dest"
{ uname -smr; (lscpu || sysctl -n machdep.cpu.brand_string || true); java -version; shasum -a 256 pages.bin; } > "$dest/env" 2>&1
javac -cp 'classes:lib/*:lz4-java-1.11.4.jar' -d classes End.java
r=0
for order in "0 1 3 2" "1 2 0 3" "2 3 1 0" "3 0 2 1";do
r=$((r+1))
for idx in $order;do
versions=(1.11.4 1.15.0 1.16.0 1.17.0);v=${versions[$idx]}
echo "$(date) $v $r"
java -Xms768m -Xmx768m -cp "classes:lib/*:lz4-java-$v.jar" bench.End "$r" > "$dest/end-$v-$r.csv"
done
done
