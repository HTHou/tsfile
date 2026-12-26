set -eu
sed -e 's/public class Pages/public class Tail/' -e '/i % (k - 13)/a\
      for (int j=a.length-128; j<a.length; j++) a[j]=(byte)(8+r.nextInt(248));
' Pages.java > Tail.java
javac -cp 'classes:lib/*:lz4-java-1.11.4.jar' -d classes Tail.java
mv pages.bin original.bin
trap 'mv original.bin pages.bin' EXIT
java -cp 'classes:lib/*:lz4-java-1.11.4.jar' bench.Tail
python3 matches.py
mkdir -p "$1"
mv matches.csv "$1"/matches.csv
GROUPS_RUN=variant bash matrix.sh "$1"
