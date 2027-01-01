// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import java.util.*;

final class Shortcuts {
  static String code(String line) {
    int sep = line.indexOf('\t');
    return sep > 0 && line.substring(0, sep).matches("[a-z]{1,48}") ? line.substring(0, sep) : "";
  }

  static String text(String line) {
    String k = code(line);
    return k.isEmpty() ? line : line.substring(k.length() + 1);
  }

  static void add(String data, String input, boolean nine, List<Engine.Pick> result) {
    int index = 0;
    Set<String> seen = new HashSet<>();
    for (String line : Actions.phrases(data)) {
      String key = code(line);
      if (key.isEmpty() || !(nine ? Fuzzy.digits(key) : key).equals(input)) continue;
      String value = text(line);
      if (value.isEmpty() || !seen.add(value)) continue;
      result.removeIf(p -> p.word.equals(value));
      result.add(index++, new Engine.Pick(value, input.length(), false, true));
    }
  }
}
