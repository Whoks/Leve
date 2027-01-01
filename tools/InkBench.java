// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import java.io.*;
import java.util.*;

class InkBench {
  public static void main(String[] args) throws Exception {
    String file = "app/src/main/assets/ink.bin";
    InkMatcher matcher =
        new InkMatcher(
            new FileInputStream(file), new FileInputStream("app/src/main/assets/readings.tsv"));
    Random r = new Random(428);
    int total = 0, first = 0, six = 0;
    try (DataInputStream in =
        new DataInputStream(new BufferedInputStream(new FileInputStream(file)))) {
      while (in.read() != 10) {}
      while (in.available() > 0) {
        String s = new String(Character.toChars(in.readInt()));
        int n = in.readUnsignedByte();
        byte[] p = new byte[n * 10];
        in.readFully(p);
        if (matcher.reading(s).isEmpty() || n < 2 || n > 18 || r.nextInt(24) != 0) continue;
        List<float[]> a = new ArrayList<>();
        float scale = r.nextBoolean() ? 0.58f : 1.62f;
        if (args.length > 0 && args[0].equals("normal")) scale = 1;
        for (int i = 0; i < n; i++) {
          float[] line = new float[10];
          int x = r.nextInt(35) - 17, y = r.nextInt(35) - 17;
          for (int j = 0; j < 10; j++)
            line[j] =
                ((p[i * 10 + j] & 255) + (j % 2 == 0 ? x : y) + r.nextInt(15) - 7)
                    * (j % 2 == 0 ? scale : 1);
          a.add(line);
        }
        if (args.length > 0 && args[0].equals("shuffle"))
          Collections.shuffle(a, new Random(1001 + total));
        else if (total % 3 == 0) Collections.swap(a, 0, 1);
        if (total % 5 == 0) a.add(1, new float[] {40, 50, 41, 51, 42, 52, 43, 53, 44, 54});
        int k = matcher.match(a).indexOf(s);
        total++;
        if (k == 0) first++;
        if (k >= 0 && k < 6) six++;
      }
      System.out.println(total + " " + first + " " + six);
    }
  }
}
