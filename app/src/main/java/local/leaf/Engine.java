// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import java.io.*;
import java.util.*;

class Engine {
  private final String[] rows;

  Engine(InputStream stream) throws IOException {
    ArrayList<String> data = new ArrayList<>();
    try (BufferedReader in = new BufferedReader(new InputStreamReader(stream, "UTF-8"))) {
      String line;
      while ((line = in.readLine()) != null) data.add(line);
    }
    rows = data.toArray(new String[0]);
  }

  // Worker only. Numeric rows retain the syllable boundaries and readings.
  String reading(String word) {
    String suffix = ":" + word;
    int limit = lower("a");
    for (int i = 0; i < limit; i++) {
      String row = rows[i];
      int p = row.indexOf(suffix);
      while (p >= 0) {
        int end = p + suffix.length();
        if (end == row.length() || row.charAt(end) == ' ')
          return Actions.roman(row.substring(row.lastIndexOf(' ', p) + 1, p));
        p = row.indexOf(suffix, p + 1);
      }
    }
    return null;
  }

  int lower(String key) {
    int l = 0, h = rows.length;
    while (l < h) {
      int m = (l + h) >>> 1;
      if (rows[m].compareTo(key) < 0) l = m + 1;
      else h = m;
    }
    return l;
  }

  String[] find(String key) {
    int i = lower(key);
    return i < rows.length && rows[i].startsWith(key + " ") ? rows[i].split(" ") : null;
  }

  static class Pick {
    final String word;
    String reading;
    final int used;
    final boolean fix, literal;

    Pick(String w, int n, boolean f) {
      this(w, n, f, false);
    }

    Pick(String w, int n, boolean f, boolean exact) {
      literal = exact;
      word = w;
      used = n;
      fix = f;
    }
  }

  // Best segmentation, penalizing boundaries between independent words.
  String sentence(String s) {
    int n = s.length();
    double[] score = new double[n + 1];
    Arrays.fill(score, Double.NEGATIVE_INFINITY);
    score[0] = 0;
    String[] text = new String[n + 1];
    text[0] = "";
    for (int i = 0; i < n; i++)
      if (text[i] != null)
        for (int j = i + 1; j <= Math.min(i + 20, n); j++) {
          String[] a = find(s.substring(i, j));
          if (a == null) continue;
          double v = score[i] + Math.log(1 + Double.parseDouble(a[1])) - 18;
          if (v > score[j]) {
            score[j] = v;
            text[j] = text[i] + a[2];
          }
        }
    return text[n];
  }

  void correction(String key, int bonus, Map<String, Double> scores) {
    String[] a = find(key);
    if (a != null && a[2].length() > 1)
      scores.put(
          a[2],
          Math.max(scores.getOrDefault(a[2], 0d), bonus + Math.log(1 + Double.parseDouble(a[1]))));
  }

  void addInitial(List<Pick> picks, String initial) {
    String[] row = find("~" + initial);
    if (row == null) return;
    Set<String> seen = new HashSet<>();
    for (Pick p : picks) seen.add(p.word);
    // Prioritize the common grammatical particle even when its frequency
    // is split between multiple pronunciations in the source dictionary.
    if ((initial.equals("l") || initial.equals("5")) && seen.add("了"))
      picks.add(0, new Pick("了", 1, false));
    for (int i = 2; i < row.length; i++)
      if (seen.add(row[i])) picks.add(new Pick(row[i], 1, false));
  }

  List<Pick> query(String s) {
    LinkedHashMap<String, Pick> out = new LinkedHashMap<>();
    int n = s.length();
    if (n == 0) return new ArrayList<>();
    if (Character.isDigit(s.charAt(0))) return new Nine(this, s, Collections.emptyList()).picks;
    String[] exact = find(s);
    if (exact != null)
      for (int i = 2; i < exact.length; i++) out.put(exact[i], new Pick(exact[i], n, false));
    Map<String, Double> fixes = new HashMap<>();
    if (!Character.isDigit(s.charAt(0)) && n >= 3 && n <= 22) {
      for (int i = 0; i <= n; i++) {
        String l = s.substring(0, i), r = s.substring(i);
        if (r.length() > 1) correction(l + r.charAt(1) + r.charAt(0) + r.substring(2), 4, fixes);
        if (!r.isEmpty()) correction(l + r.substring(1), 1, fixes);
        for (char c = 'a'; c <= 'z'; c++) {
          correction(l + c + r, 0, fixes);
          if (!r.isEmpty()) correction(l + c + r.substring(1), 1, fixes);
        }
      }
    }
    List<String> ranked = new ArrayList<>(fixes.keySet());
    ranked.sort((a, b) -> Double.compare(fixes.get(b), fixes.get(a)));
    String best = exact == null ? sentence(s) : null;
    if (s.contains("'")) {
      StringBuilder joined = new StringBuilder();
      for (String part : s.split("'")) {
        String word = sentence(part);
        if (word == null) {
          joined.setLength(0);
          break;
        }
        joined.append(word);
      }
      if (joined.length() > 0) best = joined.toString();
    }
    if (best != null) out.put(best, new Pick(best, n, false));
    for (String w : ranked.subList(0, Math.min(5, ranked.size())))
      out.putIfAbsent(w, new Pick(w, n, true));
    for (int j = Math.min(18, n - 1); j > 0; j--) {
      String[] a = find(s.substring(0, j));
      if (a != null)
        for (int i = 2; i < a.length; i++) out.putIfAbsent(a[i], new Pick(a[i], j, false));
    }
    return new ArrayList<>(out.values());
  }
}
