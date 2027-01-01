// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import java.util.*;

final class Reselect {
  static boolean eligible(String s) {
    return !s.isEmpty()
        && s.length() <= 12
        && s.codePoints()
            .allMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN);
  }

  static List<Engine.Pick> find(Engine engine, String text, boolean nine) {
    ArrayList<Engine.Pick> picks = new ArrayList<>();
    if (!eligible(text)) return picks;
    String py = engine.reading(text);
    if (py != null) {
      String key = nine ? Fuzzy.digits(py) : py;
      String[] a = engine.find(key);
      Set<String> seen = new HashSet<>();
      seen.add(text);
      if (a != null)
        for (int i = 2; i < a.length; i++) {
          String w = nine ? a[i].substring(a[i].indexOf(':') + 1) : a[i];
          if (seen.add(w)) picks.add(new Engine.Pick(w, 0, false));
        }
    }
    picks.add(Math.min(1, picks.size()), new Engine.Pick(text, 0, false, true));
    return picks;
  }
}
