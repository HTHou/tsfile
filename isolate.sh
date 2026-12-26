set -eu
export LC_ALL=C
uname -sm
java -version
jar=lz4-java-1.17.0.jar
python3 isolate.py
sed -e 's/LZ4Factory.fastestInstance(),//' -e 's/true,false/false/' -e 's/class Bench/class Decode/' -e 's/k=-3/k=-5/' Bench.java > Decode.java
javac -cp "$jar" Decode.java
for i in v{0..8}; do javac --release 9 -cp "$jar" -d "$i" "$i/ByteArrays.java"; done
mkdir -p ablation
: > ablation/data.txt
for r in 1 2 3 4; do
for v in $(python3 -c "import random; a='stock old v0 v1 v2 v3 v4 v5 v6 v7 v8'.split(); random.Random($r).shuffle(a);print(*a)"); do
mr=true
if [ "$v" = old ]; then mr=false; fi
java -Djdk.util.jar.enableMultiRelease=$mr -Xms512m -Xmx512m -cp "$v:.:$jar" Decode "$v" >> ablation/data.txt
done
done
python3 summary.py ablation/data.txt
