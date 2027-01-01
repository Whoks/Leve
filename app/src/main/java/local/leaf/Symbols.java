// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import java.io.*;
import java.util.*;

final class Symbols {
  final Map<String, List<String>> index = new LinkedHashMap<>();

  void add(String glyph, String words) {
    for (String word : words.split(" ")) {
      if (word.isEmpty()) continue;
      List<String> values = index.computeIfAbsent(word, k -> new ArrayList<>());
      if (!values.contains(glyph)) values.add(glyph);
    }
  }

  Symbols(InputStream source) throws IOException {
    add("❤️", "aixin hongxin xin love heart 爱心");
    add("😂", "xiaoku haha lol");
    add("👍", "zan dianzan bang thumbs");
    add("😊", "weixiao smile");
    add("🌹", "meigui rose");
    add("⭐", "xingxing wuxing star");
    add("✅", "duigou dui check");
    add("→", "jiantou youjiantou arrow right");
    add("←", "jiantou zuojiantou arrow left");
    add("∞", "wuqiong wuqiongda infinity wuxian");
    add("π", "yuanzhoulv pi");
    add("。", "juhao");
    add("，", "douhao");
    add("？", "wenhao");
    add("！", "gantanhao tanhao");
    add("（", "kuohao zuokuohao");
    add("）", "kuohao youkuohao");
    add("℃", "sheshidu");
    add("×", "chenghao");
    add("÷", "chuhao");
    add("√", "gou genhao");
    add("±", "zhengfuhao");
    try (BufferedReader r = new BufferedReader(new InputStreamReader(source, "UTF-8"))) {
      String line;
      while ((line = r.readLine()) != null) {
        int tab = line.indexOf('\t');
        if (tab > 0) {
          String glyph = line.substring(0, tab);
          add(glyph.equals("❤") ? "❤️" : glyph, line.substring(tab + 1));
        }
      }
    }
    String[] tags =
        "changyong zhongwen yingwen wangluo shuxue jiaobiao xuhao yinbiao pingjia pianjia jiantou teshu pinyin zhuyin shubiao bushou ewen xila lading zhibiao tuyin zangwen"
            .split(" ");
    for (int i = 0; i < tags.length; i++)
      for (String g : Pages.items(Pages.values[i])) {
        String name = Character.getName(g.codePointAt(0));
        add(
            g,
            tags[i] + (name == null ? "" : " " + name.toLowerCase(Locale.ROOT).replace(" ", "")));
      }
  }

  List<String> search(String q) {
    LinkedHashSet<String> hits = new LinkedHashSet<>();
    if (index.containsKey(q)) hits.addAll(index.get(q));
    if (!q.isEmpty())
      for (Map.Entry<String, List<String>> e : index.entrySet()) {
        if (hits.size() >= 100) break;
        if (e.getKey().contains(q)) hits.addAll(e.getValue());
      }
    return new ArrayList<>(hits);
  }

  void suggest(String q, int used, List<Engine.Pick> picks) {
    if (q.length() < 2 || !index.containsKey(q)) return;
    String glyph = index.get(q).get(0);
    if (glyph.codePoints().allMatch(c -> c < 128)) return;
    for (Engine.Pick p : picks) if (p.word.equals(glyph)) return;
    picks.add(Math.min(4, picks.size()), new Engine.Pick(glyph, used, false));
  }

  static String unicode(String code) {
    if (!code.matches("[a-fA-F0-9]{1,6}")) return "";
    int cp = Integer.parseInt(code, 16);
    if (!Character.isValidCodePoint(cp)
        || cp >= 0xd800 && cp <= 0xdfff
        || Character.isISOControl(cp)) return "";
    return new String(Character.toChars(cp));
  }

  static String mate(String s) {
    String pairs = "()[]{}<>（）［］【】《》〈〉「」『』“”‘’〔〕〖〗｛｝";
    int i = pairs.indexOf(s);
    return s.length() == 1 && i >= 0 && i % 2 == 0 ? pairs.substring(i + 1, i + 2) : "";
  }

  static boolean skin(String s) {
    return s.codePointCount(0, s.length()) == 1
        && "👋🤚🖐✋🖖👌🤌🤏✌🤞🤟🤘🤙👈👉👆👇👍👎✊👊🤛🤜👏🙌👐🤲🤝🙏💪".contains(s);
  }

  static int slide(int origin, int size, float dx, int unit) {
    return Math.max(0, Math.min(size - 1, origin + Math.round(dx / unit)));
  }
}
