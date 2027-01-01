// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import java.io.*;
import java.util.*;

final class Fuzzy {
  static final String[][] pairs = {
    {"an", "ang"},
    {"en", "eng"},
    {"in", "ing"},
    {"ian", "iang"},
    {"uan", "uang"},
    {"z", "zh"},
    {"c", "ch"},
    {"s", "sh"},
    {"n", "l"},
    {"f", "h"},
    {"l", "r"}
  };
  static final int[] legacy = {0, 0, 0, 0, 0, 2, 2, 2, 1, 3, 4};
  static final String[] labels = new String[pairs.length], directions = new String[pairs.length];

  static {
    for (int i = 0; i < pairs.length; i++) {
      labels[i] = String.join(" / ", pairs[i]);
      directions[i] = String.join(" → ", pairs[i]);
    }
  }

  static String key(int i) {
    return "sound_" + pairs[i][0] + "_" + pairs[i][1];
  }

  static int finalPair(String s) {
    for (int i : new int[] {3, 4, 2, 1, 0})
      if (s.endsWith(pairs[i][0]) || s.endsWith(pairs[i][1])) return i;
    return -1;
  }

  final Set<String> valid;

  Fuzzy(InputStream file) throws IOException {
    try (BufferedReader in = new BufferedReader(new InputStreamReader(file, "UTF-8"))) {
      valid = new HashSet<>(Arrays.asList(in.readLine().split(" ")));
    }
  }

  // Only replace a full initial or final inside a real syllable.
  Set<String> alternatives(String py, int[] modes) {
    Set<String> result = new LinkedHashSet<>();
    for (int i = 0; i < pairs.length; i++) {
      for (int j = 0; j < pairs[i].length; j++) {
        if ((modes[modes.length == 5 ? legacy[i] : i] & (1 << (j % 2))) == 0) continue;
        String from = pairs[i][j], to = pairs[i][j ^ 1], word;
        if (i < 5 && finalPair(py) == i && py.endsWith(from))
          word = py.substring(0, py.length() - from.length()) + to;
        else if (i >= 5
            && py.startsWith(from)
            && !(from.length() == 1 && py.startsWith(from + "h")))
          word = to + py.substring(from.length());
        else continue;
        if (valid.contains(word)) result.add(word);
      }
    }
    return result;
  }

  List<String> split(String s) {
    List<String> parts = new ArrayList<>();
    int[] prev = new int[s.length() + 1];
    Arrays.fill(prev, -1);
    prev[0] = 0;
    for (int i = 0; i < s.length(); i++)
      if (prev[i] >= 0)
        for (int j = i + 1; j <= Math.min(i + 6, s.length()); j++)
          if (prev[j] < 0 && valid.contains(s.substring(i, j))) prev[j] = i;
    for (int k = s.length(); k > 0; k = prev[k]) {
      if (prev[k] < 0) return Collections.emptyList();
      parts.add(0, s.substring(prev[k], k));
    }
    return parts;
  }

  static String digits(String py) {
    StringBuilder out = new StringBuilder();
    for (char c : py.toCharArray()) out.append("22233344455566677778889999".charAt(c - 'a'));
    return out.toString();
  }

  void append(Engine engine, String raw, Nine nine, int[] modes, List<Engine.Pick> result) {
    String s = nine == null ? raw : Actions.roman(nine.reading);
    if (s.length() < 2 || s.length() > 36) return;
    Set<String> queries = new LinkedHashSet<>();
    boolean on = s.endsWith("on");
    if (on) queries.add(s + "g");
    if (s.equals("on"))
      Collections.addAll(queries, "zhong", "gong", "dong", "hong", "tong", "kong", "long");
    if (nine != null && nine.confirmed == 0 && raw.endsWith("66")) {
      for (String py : valid)
        if (py.endsWith("ong") && digits(py).equals(raw + "4")) queries.add(py);
    }
    boolean enabled = false;
    for (int m : modes) if (m != 0) enabled = true;
    if (enabled) {
      List<String> parts = nine == null ? split(s) : Arrays.asList(nine.reading.split("[ ']+"));
      int pos = 0;
      for (String py : parts) {
        if (valid.contains(py)) {
          for (String alt : alternatives(py, modes)) {
            String v = s.substring(0, pos) + alt + s.substring(pos + py.length());
            queries.add(v);
            if (queries.size() > 40) break;
          }
        }
        pos += py.length();
      }
      if (nine != null && nine.confirmed == 0 && raw.length() <= 6) {
        for (String py : nine.options)
          if (py.length() == raw.length() && valid.contains(py))
            queries.addAll(alternatives(py, modes));
      }
    }
    if (queries.isEmpty()) return;
    List<String[]> groups = new ArrayList<>();
    for (String q : queries) {
      String[] row = engine.find(q);
      if (row != null) groups.add(row);
    }
    groups.sort((a, b) -> Integer.compare(Integer.parseInt(b[1]), Integer.parseInt(a[1])));
    Set<String> seen = new HashSet<>();
    for (Engine.Pick p : result) {
      if (seen.size() >= 3 || p.used != raw.length() || p.fix) break;
      seen.add(p.word);
    }
    List<Engine.Pick> extra = new ArrayList<>();
    for (int rank = 2; rank < 38 && extra.size() < 60; rank++)
      for (String[] row : groups) {
        if (rank < row.length && seen.add(row[rank]))
          extra.add(new Engine.Pick(row[rank], raw.length(), true));
      }
    if (extra.isEmpty()) return;
    Set<String> promote = new HashSet<>(), kept = new HashSet<>();
    for (int k = 0; k < Math.min(3, extra.size()); k++) promote.add(extra.get(k).word);
    result.removeIf(
        p ->
            promote.contains(p.word) || (p.fix || p.used != raw.length()) && seen.contains(p.word));
    for (Engine.Pick p : result) kept.add(p.word);
    extra.removeIf(p -> kept.contains(p.word));
    int pos = 0;
    if (!on)
      while (pos < Math.min(result.size(), 3)
          && !result.get(pos).fix
          && result.get(pos).used == raw.length()) pos++;
    int take = Math.min(extra.size(), 3);
    result.addAll(pos, extra.subList(0, take));
    result.addAll(extra.subList(take, extra.size()));
  }
}
