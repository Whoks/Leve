// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import java.util.*;

// One raw position per key. Spaces in the reading denote inferred boundaries,
// apostrophes denote the user's explicit separator key.
final class Nine {
  final List<Engine.Pick> picks = new ArrayList<>();
  final LinkedHashSet<String> options = new LinkedHashSet<>();
  String reading = "";
  int confirmed;
  static final String[] letters = {
    "", "", "abc", "def", "ghi", "jkl", "mno", "pqrs", "tuv", "wxyz"
  };

  static String fallback(String raw) {
    StringBuilder b = new StringBuilder();
    for (char c : raw.toCharArray()) b.append(c == '\'' ? c : letters[c - '0'].charAt(0));
    return b.toString();
  }

  static int offset(String text, int rawIndex) {
    int i = 0;
    while (i < text.length() && rawIndex > 0) if (text.charAt(i++) != ' ') rawIndex--;
    return i;
  }

  static boolean allowed(String py, int start, Map<Integer, String> locks, int confirmed) {
    if (start >= confirmed) return true;
    for (String syllable : py.split("'")) {
      if (start >= confirmed) return true;
      String lock = locks.get(start);
      if (lock == null
          || !(syllable.equals(lock) || lock.length() == 1 && syllable.startsWith(lock)))
        return false;
      start += syllable.length();
    }
    return true;
  }

  Nine(Engine engine, String raw, List<String> fixed) {
    int n = raw.length();
    Map<Integer, String> locks = new HashMap<>();
    for (String py : fixed) {
      if (confirmed + py.length() > n) break;
      locks.put(confirmed, py);
      confirmed += py.length();
      while (confirmed < n && raw.charAt(confirmed) == '\'') confirmed++;
    }
    for (int len = Math.min(6, n - confirmed); len > 0; len--) {
      String[] a = engine.find(raw.substring(confirmed, confirmed + len));
      if (a == null) continue;
      for (int i = 2; i < a.length; i++) {
        String py = a[i].substring(0, a[i].indexOf(':'));
        if (!py.contains("'")) options.add(py);
      }
    }
    List<String> sorted = new ArrayList<>(options);
    sorted.sort(
        Comparator.comparingInt(String::length)
            .reversed()
            .thenComparing(Comparator.naturalOrder()));
    options.clear();
    options.addAll(sorted);
    if ((options.isEmpty() || n == 1) && confirmed < n)
      for (char c : letters[raw.charAt(confirmed) - '0'].toCharArray()) options.add("" + c);
    double[] score = new double[n + 1];
    Arrays.fill(score, Double.NEGATIVE_INFINITY);
    score[0] = 0;
    String[] words = new String[n + 1], sounds = new String[n + 1];
    words[0] = sounds[0] = "";
    Map<Integer, List<String>> prefixes = new TreeMap<>(Collections.reverseOrder());
    for (int i = 0; i < n; i++) {
      if (sounds[i] == null) continue;
      if (raw.charAt(i) == '\'') {
        sounds[i + 1] = sounds[i] + "'";
        words[i + 1] = words[i];
        score[i + 1] = score[i];
        continue;
      }
      String sep = i == 0 || raw.charAt(i - 1) == '\'' ? "" : " ";
      for (int j = i + 1; j <= Math.min(n, i + 24); j++) {
        if (raw.charAt(j - 1) == '\'') break;
        String[] a = engine.find(raw.substring(i, j));
        if (a == null) continue;
        for (int k = 2; k < a.length; k++) {
          int split = a[k].indexOf(':');
          String py = a[k].substring(0, split);
          if (!allowed(py, i, locks, confirmed)) continue;
          String word = a[k].substring(split + 1);
          if (i == 0) prefixes.computeIfAbsent(j, z -> new ArrayList<>()).add(word);
          double v = score[i] + Math.log(1 + Double.parseDouble(a[1])) - 26 - Math.log(k - 1);
          if (v > score[j]) {
            score[j] = v;
            sounds[j] = sounds[i] + sep + py.replace('\'', ' ');
            words[j] = words[i] == null ? null : words[i] + word;
          }
          if (i > 0) break;
        }
      }
      // An unfinished syllable still has a letter preview.
      if (sounds[i + 1] == null) {
        String partial = locks.getOrDefault(i, fallback(raw.substring(i, i + 1)));
        int end = i + partial.length();
        if (end <= n && sounds[end] == null) {
          sounds[end] = sounds[i] + sep + partial;
          score[end] = score[i] - 60;
        }
      }
    }
    reading = sounds[n] == null ? fallback(raw) : sounds[n];
    Set<String> seen = new HashSet<>();
    if (words[n] != null && !words[n].isEmpty()) {
      picks.add(new Engine.Pick(words[n], n, false));
      seen.add(words[n]);
    }
    for (Map.Entry<Integer, List<String>> group : prefixes.entrySet())
      for (String word : group.getValue())
        if (seen.add(word)) picks.add(new Engine.Pick(word, group.getKey(), false));
  }
}
