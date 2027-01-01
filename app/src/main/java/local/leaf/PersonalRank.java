// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import java.util.*;

/** Bounded, per-code dictionary preferences. Never receives editor contents. */
final class PersonalRank {
  private final LinkedHashMap<String, Integer> scores = new LinkedHashMap<>();
  final LinkedHashMap<String, String> pins = new LinkedHashMap<>();
  static final int PIN_LIMIT = 512;

  synchronized void resetWord(String word, boolean forgetPins) {
    scores.keySet().removeIf(k -> k.substring(k.indexOf(' ') + 1).equals(word));
    if (forgetPins) pins.values().removeIf(word::equals);
  }

  synchronized int scoreCount() {
    return scores.size();
  }

  synchronized void clearScores() {
    scores.clear();
  }

  synchronized boolean pinned(String code, String word) {
    return word.equals(pins.get(code));
  }

  synchronized void togglePin(String code, String word) {
    if (pinned(code, word)) {
      pins.remove(code);
      return;
    }
    pins.remove(code);
    pins.put(code, word);
    if (pins.size() > PIN_LIMIT) pins.remove(pins.keySet().iterator().next());
  }

  synchronized void promote(String code, List<Engine.Pick> options) {
    String word = pins.get(code);
    if (word == null) return;
    for (int i = 0; i < options.size(); i++) {
      String w = options.get(i).word;
      if (word.equals(code.startsWith("en:") ? w.toLowerCase(Locale.ROOT) : w)) {
        if (i > 0) options.add(0, options.remove(i));
        return;
      }
    }
  }

  static final int LIMIT = 1500;

  synchronized void load(String data) {
    scores.clear();
    pins.clear();
    for (String row : data.split("\n")) {
      if (row.startsWith("0 !")) {
        int space = row.indexOf(' ', 3);
        if (space > 3 && space <= 73 && row.length() <= 140 && pins.size() < PIN_LIMIT)
          pins.put(row.substring(3, space), row.substring(space + 1));
        continue;
      }
      int sep = row.indexOf(' ');
      if (sep <= 0) continue;
      try {
        scores.put(row.substring(sep + 1), Integer.parseInt(row.substring(0, sep)));
      } catch (NumberFormatException ignored) {
      }
    }
  }

  synchronized String save() {
    StringBuilder out = new StringBuilder();
    scores.forEach((k, v) -> out.append(v).append(' ').append(k).append('\n'));
    pins.forEach((k, v) -> out.append("0 !").append(k).append(' ').append(v).append('\n'));
    return out.toString();
  }

  synchronized void select(String code, String word) {
    if (code.isEmpty() || code.length() > 70 || word.length() > 48 || word.contains("\n")) return;
    String key = code + " " + word;
    int hits = scores.getOrDefault(key, 0);
    scores.remove(key);
    scores.put(key, Math.min(10000, hits + 1));
    if (scores.size() > LIMIT) scores.remove(scores.keySet().iterator().next());
  }

  synchronized void order(String code, List<Engine.Pick> choices) {
    if (scores.isEmpty() || choices.size() < 2) return;
    Map<String, Integer> points = new HashMap<>();
    for (Engine.Pick p : choices) {
      int hits =
          scores.getOrDefault(
              code + " " + (code.startsWith("en:") ? p.word.toLowerCase(Locale.ROOT) : p.word), 0);
      if (hits > 0) points.put(p.word, hits);
    }
    if (!points.isEmpty())
      choices.sort(
          (a, b) ->
              Integer.compare(points.getOrDefault(b.word, 0), points.getOrDefault(a.word, 0)));
  }
}
