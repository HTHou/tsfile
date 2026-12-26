package bench;

import java.io.*;
import java.lang.management.*;
import java.nio.file.Files;
import java.util.*;
import org.apache.tsfile.common.conf.TSFileDescriptor;
import org.apache.tsfile.enums.TSDataType;
import org.apache.tsfile.file.metadata.enums.*;
import org.apache.tsfile.read.TsFileReader;
import org.apache.tsfile.read.common.Path;
import org.apache.tsfile.read.expression.QueryExpression;
import org.apache.tsfile.write.TsFileWriter;
import org.apache.tsfile.write.record.Tablet;
import org.apache.tsfile.write.schema.*;

public class End {
  static final String dev = "root.sg.d";
  static final int N = Integer.getInteger("rows", 262144);
  static final long epoch = 1700000000000L;
  static final com.sun.management.ThreadMXBean tm =
      (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
  static final com.sun.management.OperatingSystemMXBean os =
      (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
  static final List<GarbageCollectorMXBean> gc = ManagementFactory.getGarbageCollectorMXBeans();
  static long now, cpu, bytes, count, ms;

  static long gc(boolean time) {
    long a = 0;
    for (var b : gc) a += time ? b.getCollectionTime() : b.getCollectionCount();
    return a;
  }

  static void start() {
    count = gc(false);
    ms = gc(true);
    bytes = tm.getThreadAllocatedBytes(Thread.currentThread().getId());
    cpu = os.getProcessCpuTime();
    now = System.nanoTime();
  }

  static String end() {
    long wall = System.nanoTime() - now;
    long used = os.getProcessCpuTime() - cpu;
    long allocated = tm.getThreadAllocatedBytes(Thread.currentThread().getId()) - bytes;
    return (3e9 * N / wall)
        + ","
        + wall
        + ","
        + used
        + ","
        + allocated
        + ","
        + (gc(false) - count)
        + ","
        + (gc(true) - ms);
  }

  public static void main(String[] args) throws Exception {
    var cfg = TSFileDescriptor.getInstance().getConfig();
    cfg.setTimeEncoder("TS_2DIFF");
    cfg.setLz4UseJni(true);
    System.err.println(net.jpountz.lz4.LZ4Factory.fastestInstance());
    List<Path> paths =
        List.of(new Path(dev, "a", true), new Path(dev, "b", true), new Path(dev, "c", true));
    long[] a = new long[N];
    int[] b = new int[N];
    double[] c = new double[N];
    Random rng = new Random(42);
    long acc = 0;
    for (int i = 0; i < N; i++) {
      a[i] = acc += 1 + rng.nextInt(6);
      b[i] = 1000 + (int) (200 * Math.sin(i * .012)) + rng.nextInt(8);
      c[i] = 23 + Math.rint(100 * Math.sin(i * .002) + rng.nextGaussian() * 2) / 100;
    }
    byte[] scratch = new byte[65536];
    for (int i = -5; i < 5; i++)
      for (int j = 0; j < 4; j++) {
        int mode = (j + i + 8 + Integer.parseInt(args[0])) % 4;
        boolean aligned = mode >= 2;
        var codec = mode % 2 == 0 ? CompressionType.UNCOMPRESSED : CompressionType.LZ4;
        cfg.setCompressor(codec.name());
        List<IMeasurementSchema> schemas =
            List.of(
                new MeasurementSchema("a", TSDataType.INT64, TSEncoding.TS_2DIFF, codec),
                new MeasurementSchema("b", TSDataType.INT32, TSEncoding.TS_2DIFF, codec),
                new MeasurementSchema("c", TSDataType.DOUBLE, TSEncoding.GORILLA, codec));
        var t = new Tablet(dev, schemas, N);
        for (int z = 0; z < N; z++) {
          t.addTimestamp(z, epoch + 1000L * z);
          t.addValue(z, 0, a[z]);
          t.addValue(z, 1, b[z]);
          t.addValue(z, 2, c[z]);
        }
        File file = File.createTempFile("tsbench", ".tsfile");
        Files.delete(file.toPath());
        start();
        try (var w = new TsFileWriter(file)) {
          if (aligned) {
            w.registerAlignedTimeseries(dev, schemas);
            w.writeAligned(t);
          } else {
            for (var s : schemas) w.registerTimeseries(dev, s);
            w.writeTree(t);
          }
        }
        String write = end();
        try (var stream = new FileInputStream(file)) {
          while (stream.read(scratch) > 0) {}
        }
        long[] ra = new long[N], rt = new long[N];
        int[] rb = new int[N];
        double[] rc = new double[N];
        int z = 0;
        start();
        try (var reader = new TsFileReader(file)) {
          var q = reader.query(QueryExpression.create(paths, null));
          while (q.hasNext()) {
            var row = q.next();
            rt[z] = row.getTimestamp();
            var fields = row.getFields();
            ra[z] = fields.get(0).getLongV();
            rb[z] = fields.get(1).getIntV();
            rc[z] = fields.get(2).getDoubleV();
            z++;
          }
        }
        String read = end();
        if (z != N || !Arrays.equals(a, ra) || !Arrays.equals(b, rb) || !Arrays.equals(c, rc))
          throw new AssertionError("rows " + z);
        for (int m = 0; m < N; m++) if (rt[m] != epoch + m * 1000L) throw new AssertionError();
        if (i >= 0) {
          String prefix = i + "," + aligned + "," + codec + "," + file.length() + ",";
          System.out.println(prefix + "write," + write);
          System.out.println(prefix + "read," + read);
        }
        Files.delete(file.toPath());
      }
  }
}
