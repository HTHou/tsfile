set -eu
mkdir -p classes
export CP='classes:lib/*:lz4-java-1.11.4.jar'
javac -cp "$CP" -d classes Pages.java
java -cp "$CP" bench.Pages
javac -cp "$CP" -d classes Codec.java
python3 isolate.py
for i in v4 v9 v10; do javac --release 9 -cp lz4-java-1.17.0.jar -d "$i" "$i/ByteArrays.java"; done
