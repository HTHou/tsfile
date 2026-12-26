set -eu
mkdir -p lib
for x in org/openjdk/jmh/jmh-core/1.37/jmh-core-1.37 org/openjdk/jmh/jmh-generator-annprocess/1.37/jmh-generator-annprocess-1.37 net/sf/jopt-simple/jopt-simple/5.0.4/jopt-simple-5.0.4 org/apache/commons/commons-math3/3.6.1/commons-math3-3.6.1 org/antlr/antlr4-runtime/4.13.2/antlr4-runtime-4.13.2 org/slf4j/slf4j-api/2.0.20/slf4j-api-2.0.20 org/xerial/snappy/snappy-java/1.1.10.12/snappy-java-1.1.10.12 com/github/luben/zstd-jni/1.6.0-2/zstd-jni-1.6.0-2 org/tukaani/xz/1.10/xz-1.10; do
if test -f "$HOME/.m2/repository/$x.jar"; then cp "$HOME/.m2/repository/$x.jar" lib/; else curl --retry 3 -fsSL https://repo.maven.apache.org/maven2/$x.jar -o lib/${x##*/}.jar; fi
done
