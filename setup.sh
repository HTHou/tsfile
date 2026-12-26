set -eu
bash deps.sh
for v in 1.11.4 1.15.0 1.16.0 1.17.0; do
curl --retry 4 -fsSLO "https://repo.maven.apache.org/maven2/at/yawk/lz4/lz4-java/$v/lz4-java-$v.jar"
done
shasum -a 256 -c SHA256SUMS
curl --retry 4 -fsSL https://raw.githubusercontent.com/yawkat/lz4-java/v1.17.0/src/java9/net/jpountz/util/ByteArrays.java -o ByteArrays.java
bash build.sh
