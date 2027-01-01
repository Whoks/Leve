// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import java.io.*;
import java.util.*;

final class Traditional {
  private final Map<String, String> dict = new HashMap<>();
  private int longest;

  void load(InputStream input) throws IOException {
    try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, "UTF-8"))) {
      String line;
      while ((line = reader.readLine()) != null) {
        int tab = line.indexOf('\t');
        if (tab < 1 || line.startsWith("#")) continue;
        String from = line.substring(0, tab);
        dict.put(from, line.substring(tab + 1).split(" ", 2)[0]);
        longest = Math.max(longest, tab);
      }
    }
  }

  String apply(String text) {
    StringBuilder out = new StringBuilder();
    for (int i = 0; i < text.length(); ) {
      int end = Math.min(i + longest, text.length());
      String found = null;
      while (end > i && (found = dict.get(text.substring(i, end))) == null) end--;
      if (found == null) {
        out.append(text.charAt(i++));
      } else {
        out.append(found);
        i = end;
      }
    }
    return out.toString();
  }
}
