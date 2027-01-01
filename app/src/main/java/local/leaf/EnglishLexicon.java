// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import java.io.*;
import java.util.*;

final class EnglishLexicon {
  final Map<String, List<String>> index = new HashMap<>();

  EnglishLexicon(InputStream data) throws IOException {
    try (BufferedReader r = new BufferedReader(new InputStreamReader(data, "UTF-8"))) {
      String s;
      while ((s = r.readLine()) != null) {
        if (s.length() < 2) continue;
        index.computeIfAbsent(s.substring(0, 2), k -> new ArrayList<>()).add(s);
        List<String> first = index.computeIfAbsent(s.substring(0, 1), k -> new ArrayList<>());
        if (first.size() < 40) first.add(s);
      }
    }
  }

  static String prefix(CharSequence before) {
    if (before == null) return "";
    int n = before.length(), i = n;
    while (i > 0) {
      char c = before.charAt(i - 1);
      if (c != '\'' && !(c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z')) break;
      i--;
    }
    if (n - i > 28 || n == i || (i > 0 && "0123456789@_".indexOf(before.charAt(i - 1)) >= 0))
      return "";
    return before.subSequence(i, n).toString();
  }

  List<Engine.Pick> complete(String prefix) {
    List<Engine.Pick> out = new ArrayList<>();
    if (prefix.isEmpty()) return out;
    String q = prefix.toLowerCase(Locale.ROOT);
    boolean caps = q.length() > 1 && prefix.equals(prefix.toUpperCase(Locale.ROOT));
    for (String w :
        index.getOrDefault(q.substring(0, Math.min(2, q.length())), Collections.emptyList())) {
      if (w.length() <= q.length() || !w.startsWith(q)) continue;
      String tail = w.substring(q.length());
      out.add(
          new Engine.Pick(prefix + (caps ? tail.toUpperCase(Locale.ROOT) : tail), 0, false, true));
      if (out.size() >= 36) break;
    }
    return out;
  }
}
