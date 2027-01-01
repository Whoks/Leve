// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

class Edit {
  String raw = "";
  int at;

  void insert(String key) {
    raw = raw.substring(0, at) + key + raw.substring(at);
    at += key.length();
  }

  void consume(int n) {
    raw = raw.substring(n);
    at = raw.length();
  }

  void clear() {
    consume(raw.length());
  }

  boolean move(int delta) {
    if (raw.isEmpty()) return false;
    at = Math.max(0, Math.min(raw.length(), at + delta));
    return true;
  }

  boolean back(boolean swipe) {
    if (swipe) {
      clear();
      return true;
    }
    if (raw.isEmpty()) return false;
    if (at > 0) {
      raw = raw.substring(0, at - 1) + raw.substring(at);
      at--;
    }
    return true;
  }

  static boolean activate(float x, float y, long ms, boolean multi, int threshold) {
    return activate(x, y, ms, multi, threshold, 65, 1.8f);
  }

  static boolean activate(
      float x, float y, long ms, boolean multi, int threshold, int delay, float slope) {
    return !multi && ms >= delay && Math.abs(x) >= threshold && Math.abs(x) > slope * Math.abs(y);
  }
}
