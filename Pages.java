package bench;

import java.io.*;
import java.nio.*;
import java.util.*;
import net.jpountz.lz4.*;
import net.jpountz.xxhash.*;
import org.apache.tsfile.common.conf.TSFileDescriptor;
import org.apache.tsfile.compress.ICompressor;
import org.apache.tsfile.enums.TSDataType;
import org.apache.tsfile.file.metadata.enums.*;
import org.apache.tsfile.utils.Binary;
import org.apache.tsfile.write.page.*;
import org.apache.tsfile.write.schema.*;

public class Pages {
  static final String names =
      "counter small sensor temp random float status text regular irregular aligned0 aligned30"
          + " aligned90 synthetic d1 d2 d3 d4 d5 d6 d7 h16 h64 h256 h1024 h4096 h65536";

  static byte[] page(int k, int p) throws Exception {
    Random r = new Random(42L + k * 1234567 + p);
    int n = 4096;
    if (k >= 21) {
      byte[] a = new byte[Integer.parseInt(names.split(" ")[k].substring(1))];
      r.nextBytes(a);
      return a;
    }
    if (k >= 14) {
      byte[] a = new byte[65536];
      for (int i = 0; i < a.length; i++) a[i] = (byte) (i % (k - 13));
      return a;
    }
    if (k == 13) {
      ByteBuffer b = ByteBuffer.allocate(65536);
      r = new Random(42);
      for (int i = 0; i < p * n; i++) r.nextInt(100);
      for (int i = 0; i < n; i++)
        b.putLong(1700000000000L + 1000L * (p * n + i)).putLong(1000 + r.nextInt(100));
      return b.array();
    }
    TSDataType type =
        TSDataType.valueOf(
            "INT64 INT64 INT32 DOUBLE DOUBLE FLOAT BOOLEAN TEXT INT64 INT64 INT64 INT64 INT64"
                .split(" ")[k]);
    TSEncoding enc =
        TSEncoding.valueOf(
            "TS_2DIFF TS_2DIFF TS_2DIFF GORILLA GORILLA GORILLA RLE PLAIN TS_2DIFF TS_2DIFF TS_2DIFF TS_2DIFF TS_2DIFF"
                .split(" ")[k]);
    var s = new MeasurementSchema("s", type, enc, CompressionType.LZ4);
    var comp = ICompressor.getCompressor(CompressionType.LZ4);
    var w = k < 8 ? new PageWriter(s) : null;
    var t = k == 8 || k == 9 ? new TimePageWriter(s.getTimeEncoder(), comp) : null;
    var v = k >= 10 ? new ValuePageWriter(s.getValueEncoder(), comp, type) : null;
    long time = 1700000000000L + p * 10000000L, val = p * 100000L;
    for (int i = 0; i < n; i++) {
      time += k == 9 ? 500 + r.nextInt(1001) : 1000;
      switch (k) {
        case 0:
          w.write(time, val += 1 + r.nextInt(6));
          break;
        case 1:
          w.write(time, (long) r.nextInt(100));
          break;
        case 2:
          w.write(time, 1000 + (int) (200 * Math.sin(i * .012)) + r.nextInt(8));
          break;
        case 3:
          w.write(time, 23 + Math.rint(100 * Math.sin(i * .002) + r.nextGaussian() * 2) / 100);
          break;
        case 4:
          w.write(time, r.nextDouble());
          break;
        case 5:
          w.write(time, (float) (30 + Math.sin(i * .01) + r.nextGaussian() * .01));
          break;
        case 6:
          w.write(time, ((i + p * 17) / 300) % 2 == 0);
          break;
        case 7:
          w.write(
              time,
              new Binary(
                  ("device-state-" + r.nextInt(8))
                      .getBytes(java.nio.charset.StandardCharsets.UTF_8)));
          break;
        case 8:
        case 9:
          t.write(time);
          break;
        default:
          v.write(time, (long) r.nextInt(100), r.nextInt(100) < (k == 10 ? 0 : k == 11 ? 30 : 90));
      }
    }
    ByteBuffer b =
        w != null
            ? w.getUncompressedBytes()
            : t != null ? t.getUncompressedBytes() : v.getUncompressedBytes();
    byte[] a = new byte[b.remaining()];
    b.get(a);
    return a;
  }

  public static void main(String[] args) throws Exception {
    TSFileDescriptor.getInstance().getConfig().setTimeEncoder("TS_2DIFF");
    var c = LZ4Factory.nativeInstance().fastCompressor();
    var h = XXHashFactory.nativeInstance();
    try (var out =
        new DataOutputStream(new BufferedOutputStream(new FileOutputStream("pages.bin")))) {
      int k = 0;
      for (String name : names.split(" ")) {
        long total = 0;
        for (int p = 0; p < 64; p++) {
          byte[] a = page(k, p), b = c.compress(a);
          total += a.length;
          for (byte[] x : new byte[][] {a, b}) {
            out.writeInt(x.length);
            out.write(x);
          }
          out.writeInt(h.hash32().hash(a, 0, a.length, 0));
          out.writeLong(h.hash64().hash(a, 0, a.length, 0L));
        }
        System.out.println(name + " " + total);
        k++;
      }
    }
  }
}
