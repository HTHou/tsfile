import java.util.*;
import net.jpountz.util.ByteArrays;

class Check {
  public static void main(String[] a) {
    Random r = new Random(22);
    int n = 0;
    for (int dist = 1; dist <= 512; dist++)
      for (int len = 4; len <= 256; len++) {
        int p = dist + r.nextInt(8);
        byte[] dest = new byte[p + len + 7];
        r.nextBytes(dest);
        byte[] ref = dest.clone();
        for (int i = p; i < p + len; i++) ref[i] = ref[i - dist];
        ByteArrays.wildIncrementalCopy(dest, p - dist, p, p + len);
        if (!Arrays.equals(dest, 0, p + len, ref, 0, p + len)) throw new AssertionError();
        n++;
      }
    System.out.println(n + " passed");
  }
}
