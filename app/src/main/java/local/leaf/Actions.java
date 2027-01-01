// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import java.util.*;

final class Actions {
  static void consumeLocks(List<String> locks, String raw, int used) {
    int pos = 0, count = 0;
    for (String py : locks) {
      while (pos < raw.length() && raw.charAt(pos) == '\'') pos++;
      if (pos >= used) break;
      pos += py.length();
      count++;
    }
    locks.subList(0, count).clear();
  }

  static boolean unlock(List<String> locks) {
    if (locks.isEmpty()) return false;
    locks.remove(locks.size() - 1);
    return true;
  }

  static String variants(int digit) {
    String abc = Nine.letters[digit];
    return new StringBuilder(abc).reverse().toString() + digit + abc.toUpperCase(Locale.ROOT);
  }

  static ArrayList<String> phrases(String text) {
    ArrayList<String> list = new ArrayList<>();
    for (String line : text.split("\n")) if (!line.trim().isEmpty()) list.add(line);
    return list;
  }

  static boolean numberSwipe(float dx, float dy, long ms, int threshold) {
    return numberSwipe(dx, dy, ms, threshold, 105);
  }

  static boolean numberSwipe(float dx, float dy, long ms, int threshold, int delay) {
    return numberSwipe(dx, dy, ms, threshold, delay, 1.9f);
  }

  static boolean numberSwipe(float dx, float dy, long ms, int threshold, int delay, float slope) {
    return ms >= delay && -dy > Math.abs(dx) * slope && up(dx, dy, threshold);
  }

  static String roman(String text) {
    return text.replace(" ", "").replace("'", "");
  }

  static boolean up(float dx, float dy, int threshold) {
    return dy <= -threshold && -dy > Math.abs(dx) * 1.4;
  }

  static class Shift {
    boolean upper, locked;
    long first = -1;

    void reset() {
      upper = locked = false;
      first = -1;
    }

    void tap(long now, boolean english) {
      if (locked) {
        reset();
        return;
      }
      if (english && upper && first >= 0 && now - first <= 350) {
        locked = true;
        first = -1;
      } else {
        upper = !upper;
        first = upper ? now : -1;
      }
    }
  }

  interface Editor {
    String remove();

    boolean put(String text);
  }

  static class Undo {
    private final Deque<String> stack = new ArrayDeque<>();

    int size() {
      return stack.size();
    }

    String remaining() {
      return String.join("", stack);
    }

    void clear() {
      stack.clear();
    }

    void slide(int amount, Editor editor) {
      while (amount < 0) {
        String removed = editor.remove();
        if (removed == null || removed.isEmpty()) return;
        stack.push(removed);
        amount++;
      }
      while (amount > 0 && !stack.isEmpty()) {
        if (!editor.put(stack.peek())) return;
        stack.pop();
        amount--;
      }
    }
  }
}
