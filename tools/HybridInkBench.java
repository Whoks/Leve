// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import java.io.*;
import java.util.*;

/**
 * Run from project root with desktop ONNX Runtime 1.22.0, reading generated JSON-free stroke
 * fixtures on stdin.
 */
public class HybridInkBench {
  static InputStream asset(String name) throws IOException {
    return new FileInputStream("app/src/main/assets/" + name);
  }

  public static void main(String[] args) throws Exception {
    InkMatcher lite = new InkMatcher(asset("ink.bin"), asset("readings.tsv"));
    try (PaddleInk ocr = new PaddleInk();
        InputStream model = asset("ppocrv5.onnx");
        InputStream dict = asset("ppocrv5.idx")) {
      ocr.load(model, dict);
      BufferedReader in = new BufferedReader(new InputStreamReader(System.in, "UTF-8"));
      String line;
      Map<String, int[]> results = new LinkedHashMap<>();
      while ((line = in.readLine()) != null) {
        String[] fields = line.split(" ");
        List<float[]> raw = new ArrayList<>(), sampled = new ArrayList<>();
        for (int i = 2; i < fields.length; i++) {
          String[] values = fields[i].split(",");
          float[] stroke = new float[values.length];
          for (int k = 0; k < values.length; k++) stroke[k] = Float.parseFloat(values[k]);
          raw.add(stroke);
          sampled.add(InkMatcher.sample(stroke));
        }
        InkScores scores = ocr.recognize(raw);
        List<String> light = lite.match(sampled), mix = scores.mix(light);
        int[] row = results.computeIfAbsent(fields[0], a -> new int[7]);
        row[0]++;
        int k = 1;
        for (List<String> candidates : Arrays.asList(light, scores.words, mix)) {
          int pos = candidates.indexOf(fields[1]);
          if (pos == 0) row[k]++;
          if (pos >= 0 && pos < 6) row[k + 1]++;
          k += 2;
        }
      }
      results.forEach((key, value) -> System.out.println(key + Arrays.toString(value)));
    }
  }
}
