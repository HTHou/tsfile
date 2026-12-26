package bench;

import java.io.*;
import java.nio.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import net.jpountz.lz4.*;
import net.jpountz.xxhash.*;
import org.openjdk.jmh.annotations.*;
import org.openjdk.jmh.results.format.*;
import org.openjdk.jmh.runner.*;
import org.openjdk.jmh.runner.options.*;

@State(Scope.Benchmark)
public class Codec {
  @Param("N:small:ac")
  public String key;

  static class Block {
    byte[] a, b, own;
    int h;
    long l;
    ByteBuffer src, base, self;

    static ByteBuffer direct(byte[] a) {
      return ByteBuffer.allocateDirect(a.length).put(a).flip();
    }

    Block(Block p) {
      a = p.a;
      b = p.b;
      h = p.h;
      l = p.l;
    }

    Block(DataInputStream in) throws Exception {
      a = in.readNBytes(in.readInt());
      b = in.readNBytes(in.readInt());
      h = in.readInt();
      l = in.readLong();
    }
  }

  static Map<String, Block[]> data = new LinkedHashMap<>();
  static String last = "";
  static final byte[] buf = new byte[70000];
  static final ByteBuffer out = ByteBuffer.allocateDirect(70000);
  LZ4Compressor c;
  LZ4SafeDecompressor d;
  XXHash32 h;
  XXHash64 l;
  Block[] blocks;
  int op;
  static final String[] ops = "ac ad ao bc bd bo h32 h64 sql".split(" ");
  static LZ4Factory[] fs = {
    LZ4Factory.nativeInstance(), LZ4Factory.safeInstance(), LZ4Factory.fastestInstance()
  };
  static XXHashFactory[] hs = {
    XXHashFactory.nativeInstance(), XXHashFactory.safeInstance(), XXHashFactory.fastestInstance()
  };

  @Setup
  public void setup() {
    String[] parts = key.split(":");
    int f = "NSF".indexOf(parts[0]);
    blocks = data.get(parts[0] + ":" + parts[1]);
    op = Arrays.asList(ops).indexOf(parts[2]);
    c = fs[f].fastCompressor();
    d = fs[f].safeDecompressor();
    h = hs[f].hash32();
    l = hs[f].hash64();
  }

  @Benchmark
  public long run() {
    long x = 0;
    for (Block p : blocks) {
      byte[] a = p.a;
      int n = a.length;
      switch (op) {
        case 0:
          x += c.compress(a, 0, n, buf, 0);
          break;
        case 1:
          x += d.decompress(p.b, 0, p.b.length, buf, 0, n);
          break;
        case 2:
          x += d.decompress(p.own, 0, p.own.length, buf, 0, n);
          break;
        case 3:
          x += c.compress(p.src, 0, n, out, 0, out.capacity());
          break;
        case 4:
          x += d.decompress(p.base, 0, p.b.length, out, 0, n);
          break;
        case 5:
          x += d.decompress(p.self, 0, p.own.length, out, 0, n);
          break;
        case 6:
          x += h.hash(a, 0, n, 0);
          break;
        case 7:
          x += l.hash(a, 0, n, 0L);
          break;
        case 8:
          x += XXHashFactory.fastestInstance().hash64().hash(a, 0, n, 0L);
          break;
      }
    }
    return x;
  }

  static void check(boolean ok) {
    if (!ok) throw new AssertionError();
  }

  public static void main(String[] args) throws Exception {
    String group = args[0], file = args[1];
    boolean hash = group.equals("hash"), variant = group.equals("variant");
    var url =
        String.valueOf(Codec.class.getResource("/net/jpountz/util/ByteArrays.class"));
    System.out.println(
        "LOADED " + url + " " + LZ4Factory.class.getProtectionDomain().getCodeSource());
    if (args.length > 2) check(url.contains("/" + args[2] + "/net/"));
    List<String> keys = new ArrayList<>();
    try (var in = new DataInputStream(new BufferedInputStream(new FileInputStream("pages.bin")));
        var stats = new PrintWriter(file + ".sizes")) {
      int k = -1;
      for (String name : Pages.names.split(" ")) {
        k++;
        Block[] ps = new Block[64];
        for (int i = 0; i < 64; i++) ps[i] = new Block(in);
        if (hash ? k >= 13 && k < 21 : variant ? k >= 21 : k >= 13) continue;
        for (int f = 0; f < 3; f++) {
          if (variant && f != 1) continue;
          String id = "NSF".substring(f, f + 1);
          var c = fs[f].fastCompressor();
          var d = fs[f].safeDecompressor();
          var h = hs[f].hash32();
          var l = hs[f].hash64();
          if (k == 0) System.out.println("IMPL " + id + " " + c + " " + d + " " + h + " " + l);
          long size = 0, compressed = 0, dc = 0;
          Block[] copy = new Block[64];
          for (int i = 0; i < 64; i++) {
            Block p = ps[i];
            byte[] a = p.a;
            int n = a.length;
            size += n;
            check(
                h.hash(a, 0, n, 0) == p.h
                    && l.hash(a, 0, n, 0L) == p.l
                    && XXHashFactory.fastestInstance().hash64().hash(a, 0, n, 0L) == p.l);
            if (!hash) {
              p.own = c.compress(a);
              compressed += p.own.length;
              for (byte[] z : new byte[][] {p.b, p.own})
                check(Arrays.equals(a, d.decompress(z, n)));
              if (!variant) {
                p.src = Block.direct(a);
                p.base = Block.direct(p.b);
                int len = c.compress(p.src, 0, n, out, 0, out.capacity());
                dc += len;
                p.self = Block.direct(new byte[len]);
                p.self.put(0, out, 0, len);
                for (ByteBuffer z : new ByteBuffer[] {p.base, p.self}) {
                  check(d.decompress(z, 0, z.capacity(), out, 0, n) == n);
                  check(out.slice(0, n).equals(p.src));
                }
              }
            }
            copy[i] = p;
          }
          stats.println(id + "," + name + "," + size + "," + compressed + "," + dc);
          for (int j = 0; j < ops.length; j++)
            if (hash ? (f < 2 ? j == 6 || j == 7 : j == 8) : variant ? j == 1 : j < 6)
              keys.add(id + ":" + name + ":" + ops[j]);
          // native and fastest generally share the same implementation; preserve factory-specific
          // compressed blocks
          data.put(id + ":" + name, copy);
          if (f < 2 && !hash && !variant) {
            for (int i = 0; i < 64; i++) ps[i] = new Block(copy[i]);
          }
        }
      }
    }
    Collections.shuffle(keys, new Random(Long.parseLong(System.getProperty("seed", "42"))));
    new Runner(
            new OptionsBuilder()
                .include("bench.Codec.run")
                .param("key", keys.toArray(new String[0]))
                .forks(0)
                .threads(1)
                .mode(Mode.Throughput)
                .timeUnit(TimeUnit.SECONDS)
                .warmupIterations(5)
                .measurementIterations(5)
                .warmupTime(TimeValue.milliseconds(12))
                .measurementTime(TimeValue.milliseconds(18))
                .shouldFailOnError(true)
                .resultFormat(ResultFormatType.JSON)
                .result(file + ".json")
                .build())
        .run();
  }
}
