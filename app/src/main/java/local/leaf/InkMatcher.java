// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import java.io.*;
import java.util.*;

final class InkMatcher {
  static final int MAX = 48;

  private static final class Model {
    final String text;
    final byte[] points, adjusted;

    Model(int cp, byte[] p) {
      text = new String(Character.toChars(cp));
      points = p;
      int[] original = new int[p.length];
      for (int i = 0; i < p.length; i++) original[i] = p[i] & 255;
      adjusted = new byte[p.length];
      int[] normalized = balanced(original);
      for (int i = 0; i < p.length; i++) adjusted[i] = (byte) normalized[i];
    }
  }

  private final Map<Integer, List<Model>> groups = new HashMap<>();
  private final Map<String, String> sounds = new HashMap<>();

  InkMatcher(InputStream data, InputStream pronunciations) throws IOException {
    try (DataInputStream in = new DataInputStream(new BufferedInputStream(data));
        BufferedReader lines = new BufferedReader(new InputStreamReader(pronunciations, "UTF-8"))) {
      String line;
      while ((line = lines.readLine()) != null) {
        int i = line.indexOf('\t');
        sounds.put(line.substring(0, i), line.substring(i + 1));
      }
      int c;
      while ((c = in.read()) != -1 && c != '\n') {}
      while (true) {
        int cp;
        try {
          cp = in.readInt();
        } catch (EOFException end) {
          break;
        }
        int n = in.readUnsignedByte();
        byte[] p = new byte[n * 10];
        in.readFully(p);
        Model model = new Model(cp, p);
        if (sounds.containsKey(model.text))
          groups.computeIfAbsent(n, k -> new ArrayList<>()).add(model);
      }
    }
  }

  String reading(String s) {
    return sounds.getOrDefault(s, "");
  }

  static float[] sample(float[] points) {
    int count = points.length / 2;
    float[] length = new float[count], out = new float[10];
    for (int i = 1; i < count; i++)
      length[i] =
          length[i - 1]
              + (float)
                  Math.hypot(
                      points[2 * i] - points[2 * i - 2], points[2 * i + 1] - points[2 * i - 1]);
    for (int i = 0, j = 0; i < 5; i++) {
      float d = length[count - 1] * i / 4;
      while (j < count - 1 && length[j] < d) j++;
      float t = j == 0 ? 0 : (d - length[j - 1]) / Math.max(.0001f, length[j] - length[j - 1]);
      for (int k = 0; k < 2; k++)
        out[2 * i + k] =
            j == 0 ? points[k] : points[2 * j - 2 + k] * (1 - t) + points[2 * j + k] * t;
    }
    return out;
  }

  private static int[] normalize(List<float[]> lines) {
    float[] lo = {Float.MAX_VALUE, Float.MAX_VALUE}, hi = {-Float.MAX_VALUE, -Float.MAX_VALUE};
    for (float[] p : lines)
      for (int k = 0; k < 10; k++) {
        lo[k % 2] = Math.min(lo[k % 2], p[k]);
        hi[k % 2] = Math.max(hi[k % 2], p[k]);
      }
    float scale = 250 / Math.max(1, Math.max(hi[0] - lo[0], hi[1] - lo[1]));
    int[] result = new int[lines.size() * 10];
    int index = 0;
    for (float[] p : lines)
      for (int k = 0; k < 10; k++)
        result[index++] = Math.round(127 + (p[k] - (hi[k % 2] + lo[k % 2]) / 2) * scale);
    return result;
  }

  // Partially compensate for wide/narrow handwriting without stretching a single line.
  private static int[] balanced(int[] a) {
    int[] b = a.clone();
    for (int axis = 0; axis < 2; axis++) {
      int radius = 0;
      for (int k = axis; k < a.length; k += 2) radius = Math.max(radius, Math.abs(a[k] - 127));
      if (radius < 42) continue;
      float gain = Math.min(1.65f, 125f / radius);
      for (int k = axis; k < a.length; k += 2) b[k] = 127 + Math.round((a[k] - 127) * gain);
    }
    return b;
  }

  private static int cost(int[] a, int i, byte[] b, int j) {
    int sum = 0;
    for (int k = 0; k < 10; k++) {
      int d = a[10 * i + k] - (b[10 * j + k] & 255);
      sum += d * d;
    }
    return sum / 5;
  }

  // Minimum-cost one-to-one stroke assignment. A dummy row/column absorbs one missing/extra stroke.
  private static final class Assignment {
    final int[] matrix = new int[MAX * MAX],
        u = new int[MAX + 1],
        v = new int[MAX + 1],
        match = new int[MAX + 1],
        prev = new int[MAX + 1],
        min = new int[MAX + 1];
    final boolean[] used = new boolean[MAX + 1];

    int solve(int size) {
      Arrays.fill(u, 0);
      Arrays.fill(v, 0);
      Arrays.fill(match, 0);
      for (int i = 1; i <= size; i++) {
        match[0] = i;
        int j = 0;
        Arrays.fill(min, Integer.MAX_VALUE);
        Arrays.fill(used, false);
        do {
          used[j] = true;
          int row = match[j], delta = Integer.MAX_VALUE, next = 0;
          for (int k = 1; k <= size; k++)
            if (!used[k]) {
              int d = matrix[(row - 1) * size + k - 1] - u[row] - v[k];
              if (d < min[k]) {
                min[k] = d;
                prev[k] = j;
              }
              if (min[k] < delta) {
                delta = min[k];
                next = k;
              }
            }
          for (int k = 0; k <= size; k++)
            if (used[k]) {
              u[match[k]] += delta;
              v[k] -= delta;
            } else min[k] -= delta;
          j = next;
        } while (match[j] != 0);
        do {
          int k = prev[j];
          match[j] = match[k];
          j = k;
        } while (j != 0);
      }
      return -v[0];
    }
  }

  List<String> match(List<float[]> lines) {
    int n = lines.size();
    if (n == 0) return Collections.emptyList();
    int[] a = normalize(lines), adjusted = balanced(a);
    int[] scores = new int[36];
    Arrays.fill(scores, Integer.MAX_VALUE);
    String[] words = new String[scores.length];
    Assignment a1 = new Assignment();
    for (int m = Math.max(1, n - 1); m <= Math.min(MAX, n + 1); m++)
      models:
      for (Model model : groups.getOrDefault(m, Collections.emptyList())) {
        int size = Math.max(n, m), lower = 0;
        for (int i = 0; i < size; i++) {
          int best = Integer.MAX_VALUE;
          for (int j = 0; j < size; j++) {
            int d = 12500;
            if (i < n && j < m) {
              int raw = cost(a, i, model.points, j);
              d = Math.min(20000, (raw + 3 * cost(adjusted, i, model.adjusted, j)) / 4);
            }
            a1.matrix[i * size + j] = d;
            best = Math.min(best, d);
          }
          lower += best;
          if (lower >= scores[scores.length - 1]) continue models;
        }
        int score = a1.solve(size);
        int k = scores.length - 1;
        if (score >= scores[k]) continue;
        while (k > 0 && score < scores[k - 1]) {
          scores[k] = scores[k - 1];
          words[k] = words[k - 1];
          k--;
        }
        scores[k] = score;
        words[k] = model.text;
      }
    ArrayList<String> result = new ArrayList<>();
    for (String w : words) if (w != null) result.add(w);
    return result;
  }
}
