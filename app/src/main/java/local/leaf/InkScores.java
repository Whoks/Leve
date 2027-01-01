// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import java.nio.FloatBuffer;
import java.util.*;

/** Raster and single-Han decoding shared by the IME and the offline regression tests. */
final class InkScores {
  static final int SIDE = 48, AREA = SIDE * SIDE;

  static float[] raster(List<float[]> strokes) {
    float x0 = Float.MAX_VALUE, x1 = -x0, y0 = x0, y1 = -x0;
    for (float[] s : strokes)
      for (int i = 0; i < s.length; i += 2) {
        x0 = Math.min(x0, s[i]);
        x1 = Math.max(x1, s[i]);
        y0 = Math.min(y0, s[i + 1]);
        y1 = Math.max(y1, s[i + 1]);
      }
    float scale = 41f / Math.max(1, Math.max(x1 - x0, y1 - y0));
    float[] plane = new float[AREA * 3];
    Arrays.fill(plane, 1f);
    for (float[] s : strokes) {
      float ax = 0, ay = 0;
      for (int i = 0; i < s.length; i += 2) {
        float bx = 23.5f + (s[i] - (x1 + x0) / 2) * scale,
            by = 23.5f + (s[i + 1] - (y1 + y0) / 2) * scale;
        if (i == 0) {
          ax = bx;
          ay = by;
        }
        float dx = bx - ax, dy = by - ay, len = Math.max(.0001f, dx * dx + dy * dy);
        for (int y = Math.max(0, (int) Math.min(ay, by) - 2);
            y <= Math.min(47, (int) Math.max(ay, by) + 2);
            y++)
          for (int x = Math.max(0, (int) Math.min(ax, bx) - 2);
              x <= Math.min(47, (int) Math.max(ax, bx) + 2);
              x++) {
            float t = Math.max(0, Math.min(1, ((x - ax) * dx + (y - ay) * dy) / len));
            float u = x - ax - t * dx, v = y - ay - t * dy;
            float color = Math.max(-1f, 2f * ((float) Math.sqrt(u * u + v * v) - 1.15f));
            plane[y * SIDE + x] = Math.min(plane[y * SIDE + x], color);
          }
        ax = bx;
        ay = by;
      }
    }
    System.arraycopy(plane, 0, plane, AREA, AREA);
    System.arraycopy(plane, 0, plane, AREA * 2, AREA);
    return plane;
  }

  final List<String> words = new ArrayList<>();
  float confidence;

  static InkScores decode(FloatBuffer output, int[] codepoints) {
    int n = codepoints.length;
    if (output.remaining() % n != 0) throw new IllegalArgumentException("Unexpected OCR output");
    float[] peak = new float[n];
    while (output.hasRemaining())
      for (int i = 0; i < n; i++) peak[i] = Math.max(peak[i], output.get());
    peak[0] = 0;
    InkScores result = new InkScores();
    int[] top = new int[18];
    for (int i = 1; i < n; i++) {
      if (peak[i] <= 0 || peak[i] <= peak[top[top.length - 1]] || codepoints[i] == 0) continue;
      int k = top.length - 1;
      while (k > 0 && peak[i] > peak[top[k - 1]]) {
        top[k] = top[k - 1];
        k--;
      }
      top[k] = i;
    }
    for (int i : top) if (i != 0) result.words.add(new String(Character.toChars(codepoints[i])));
    result.confidence = peak[top[0]];
    return result;
  }

  List<String> mix(List<String> light) {
    LinkedHashSet<String> ordered = new LinkedHashSet<>();
    // For connected strokes the template matcher may not even index the intended character.
    // Reserve the first two slots for a sufficiently confident image prediction.
    if (confidence >= .05f) ordered.addAll(words.subList(0, Math.min(2, words.size())));
    for (int i = 0; i < Math.max(words.size(), light.size()); i++) {
      if (i < light.size()) ordered.add(light.get(i));
      if (i < words.size()) ordered.add(words.get(i));
    }
    return new ArrayList<>(ordered);
  }
}
