// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

class Drag {
  final boolean delete, composing;
  boolean active;
  int last, delay = 65;
  float slope = 1.8f;

  Drag(boolean del, boolean raw) {
    delete = del;
    composing = raw;
  }

  // Use a wider exit band so touch noise does not reset the dwell timer.
  static int edge(float x, float y, int width, int height, int band, int slack, int current) {
    if (width <= 0 || height <= 0 || y < -2 * slack || y > height + 2 * slack) return 0;
    int zone = Math.min(width / 5, band);
    if (x <= zone + (current == -1 ? slack : 0)) return -1;
    if (x >= width - zone - (current == 1 ? slack : 0)) return 1;
    return 0;
  }

  // Signed steps from initial contact. Positive steps restore the current gesture’s deleted text.
  int updateIfEnabled(
      boolean enabled, float x, float y, long ms, boolean multi, int threshold, int step) {
    if (!enabled) return 0;
    return update(x, y, ms, multi, threshold, step);
  }

  int update(float x, float y, long ms, boolean multi, int threshold, int step) {
    if (multi) return 0;
    if (!active) {
      if ((delete && x >= 0) || !Edit.activate(x, y, ms, false, threshold, delay, slope)) return 0;
      active = true;
      last = (int) x;
      return x < 0 ? -1 : 1;
    }
    if (delete && composing) return 0;
    int count = (int) ((x - last) / step);

    last += count * step;
    return count;
  }
}
