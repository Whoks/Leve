// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import java.io.*;

public class Check {
  @org.junit.Test
  public void keyboardRegression() throws Exception {
    main(new String[0]);
  }

  public static void main(String[] args) throws Exception {
    Engine e = new Engine(new FileInputStream("assets/words"));
    for (String s :
        new String[] {
          "nihao",
          "nihoa",
          "nihhao",
          "zhongguo",
          "jintiantianqihenhao",
          "woaini",
          "shurufa",
          "zhogn guo".replace(" ", "")
        }) {
      System.out.print(s + " ");
      e.query(s).stream()
          .limit(6)
          .forEach(p -> System.out.print((p.fix ? "*" : "") + p.word + " "));
      System.out.println();
    }
    assert e.query("nihoa").stream().anyMatch(p -> p.fix && p.word.equals("你好"));
    assert e.query("nihao").get(0).word.equals("你好");
    Edit a = new Edit();
    a.insert("nihao");
    assert a.move(-2);
    a.insert("x");
    assert a.raw.equals("nihxao");
    assert a.back(true) && a.raw.isEmpty() && a.back(true);
    assert !a.back(false);
    assert !Edit.activate(60, 0, 30, false, 44)
        && !Edit.activate(60, 0, 120, true, 44)
        && !Edit.activate(60, 45, 120, false, 44);
    assert Edit.activate(-60, 0, 80, false, 44);
    assert e.query("64426").get(0).word.equals("你好");
    assert e.query("94664486").get(0).word.equals("中国");
    assert e.query("64'426").stream().anyMatch(p -> p.word.equals("你好"));
    String example = "24789439264";
    assert new Nine(e, example, java.util.Collections.emptyList()).reading.equals("bi ru zhe yang");
    assert new Nine(e, "64426", java.util.Collections.emptyList()).reading.equals("ni hao");
    assert new Nine(e, "94664486", java.util.Collections.emptyList()).reading.equals("zhong guo");
    assert Nine.offset("ni hao", 3) == 4;
    for (int i = 1; i <= example.length(); i++) {
      Nine step = new Nine(e, example.substring(0, i), java.util.Collections.emptyList());
      assert step.reading.replace(" ", "").length() == i;
      assert !step.reading.matches(".*[0-9].*");
    }
    Nine result = new Nine(e, example, java.util.Arrays.asList("bi", "ru"));
    System.out.println(result.reading + " " + result.options + " " + result.picks.get(0).word);
    assert result.reading.equals("bi ru zhe yang");
    assert result.picks.get(0).word.equals("比如这样");
    assert result.options.containsAll(java.util.Arrays.asList("xie", "zhe", "xi", "yi"));
    assert new Nine(e, example, java.util.Arrays.asList("bi", "ru", "xie"))
        .reading.equals("bi ru xie yang");
    assert new Nine(e, "64", java.util.Arrays.asList("mi")).picks.get(0).word.equals("密");
    assert new Nine(e, "64'426", java.util.Collections.emptyList()).reading.equals("ni'hao");
    for (String initial : new String[] {"l", "5"}) {
      java.util.List<Engine.Pick> top = e.query(initial);
      e.addInitial(top, initial);
      assert top.get(0).word.equals("了") && top.get(0).used == 1;
      assert top.size() >= 40;
      assert top.stream().map(a1 -> a1.word).distinct().count() == top.size();
      System.out.println(initial + " -> " + top.get(0).word + " / " + top.size());
    }
    Nine locked = new Nine(e, "5", java.util.Arrays.asList("l"));
    e.addInitial(locked.picks, "l");
    assert locked.reading.equals("l") && locked.picks.get(0).word.equals("了");
    assert new Nine(e, "5", java.util.Collections.emptyList()).options.contains("l");
    for (char c = 'a'; c <= 'z'; c++) {
      java.util.List<Engine.Pick> all = e.query("" + c);
      e.addInitial(all, "" + c);
      if ("bpmfdtnlgkhjqxrzcsyw".indexOf(c) >= 0) assert !all.isEmpty() : c;
    }
    java.util.List<String> fixed =
        new java.util.ArrayList<>(java.util.Arrays.asList("zhe", "me", "da", "zi"));
    String raw = "943633294";
    Nine whole = new Nine(e, raw, fixed);
    Engine.Pick first = whole.picks.stream().filter(p -> p.word.equals("这么")).findFirst().get();
    Actions.consumeLocks(fixed, raw, first.used);
    Nine suffix = new Nine(e, raw.substring(first.used), fixed);
    System.out.println(first.word + " -> " + suffix.reading + " " + suffix.picks.get(0).word);
    assert suffix.reading.equals("da zi") && suffix.confirmed == 4;
    assert Actions.unlock(fixed) && fixed.equals(java.util.Arrays.asList("da"));
    assert Actions.unlock(fixed) && !Actions.unlock(fixed);
    fixed.addAll(java.util.Arrays.asList("zhe", "me", "da", "zi"));
    Actions.consumeLocks(fixed, "943'63'32'94", 6);
    assert fixed.equals(java.util.Arrays.asList("da", "zi"));
    Actions.Shift shift = new Actions.Shift();
    shift.tap(0, true);
    assert shift.upper && !shift.locked;
    shift.tap(300, true);
    assert shift.upper && shift.locked;
    shift.tap(390, true);
    assert !shift.upper && !shift.locked;
    shift.tap(500, true);
    shift.tap(1000, true);
    assert !shift.locked;
    assert Actions.variants(2).equals("cba2ABC");
    assert Actions.variants(9).equals("zyxw9WXYZ");
    assert Actions.up(3, -28, 24) && !Actions.up(44, -25, 24);
    StringBuilder buf = new StringBuilder("你🍎好");
    Actions.Undo undo = new Actions.Undo();
    Actions.Editor editor =
        new Actions.Editor() {
          public String remove() {
            if (buf.length() == 0) return null;
            int begin = buf.offsetByCodePoints(buf.length(), -1);
            String tail = buf.substring(begin);
            buf.setLength(begin);
            return tail;
          }

          public boolean put(String x) {
            buf.append(x);
            return true;
          }
        };
    undo.slide(-2, editor);
    assert buf.toString().equals("你");
    undo.slide(1, editor);
    assert buf.toString().equals("你🍎");
    undo.slide(-1, editor);
    undo.slide(5, editor);
    assert buf.toString().equals("你🍎好");
    undo.slide(-1, editor);
    undo.clear();
    undo.slide(1, editor);
    assert buf.toString().equals("你🍎");

    Drag delete = new Drag(true, false);
    assert delete.update(-43, 0, 100, false, 44, 15) == 0;
    assert delete.update(-44, 0, 100, false, 44, 15) == -1;
    assert delete.update(-58, 0, 110, false, 44, 15) == 0;
    assert delete.update(-89, 0, 120, false, 44, 15) == -3;
    assert delete.update(-50, 0, 150, false, 44, 15) == 2;
    assert delete.update(-89, 0, 180, false, 44, 15) == -2;
    Drag clear = new Drag(true, true);
    assert clear.update(-44, 0, 100, false, 44, 15) == -1;
    assert clear.update(-200, 0, 120, false, 44, 15) == 0;
    Drag cursor = new Drag(false, false);
    assert cursor.update(-44, 0, 100, false, 44, 15) == -1;
    assert cursor.update(-74, 0, 120, false, 44, 15) == -2;
    assert cursor.update(-44, 0, 150, false, 44, 15) == 2;
    assert new Drag(true, false).update(44, 0, 100, false, 44, 15) == 0;
    assert !Actions.numberSwipe(1, -53, 84, 44);
    assert !Actions.numberSwipe(3, -35, 130, 44);
    assert !Actions.numberSwipe(30, -46, 130, 44);
    assert Actions.numberSwipe(2, -48, 130, 44);
    assert Actions.roman("bi ru zhe yang").equals("biruzheyang");
    assert Actions.roman("xi'an").equals("xian");
    assert Pages.names.length == 22 && Pages.values.length == 22;
    for (String page : Pages.values) assert !Pages.items(page).isEmpty();
    assert Pages.items(Pages.values[3]).contains("https://");
    assert Pages.items(Pages.emoji[0]).get(0).equals("😀");
    assert Pages.items(Pages.emoji[2]).get(0).equals("❤️");
    Traditional tc = new Traditional();
    tc.load(new FileInputStream("assets/STCharacters.txt"));
    tc.load(new FileInputStream("assets/STPhrases.txt"));
    System.out.println(tc.apply("输入法 汉字 头发 发展 后台"));
    assert tc.apply("输入法 汉字 头发 发展").equals("輸入法 漢字 頭髮 發展");
    Symbols symbols = new Symbols(new FileInputStream("assets/names.tsv"));
    assert symbols.search("aixin").get(0).equals("❤️");
    assert symbols.search("jiantou").contains("→");
    assert symbols.search("smile").size() > 0;
    assert Symbols.unicode("1F600").equals("😀");
    assert Symbols.unicode("110000").isEmpty() && Symbols.unicode("D800").isEmpty();
    assert Symbols.mate("（").equals("）") && Symbols.mate("”").isEmpty();
    assert Symbols.skin("👍") && !Symbols.skin("🍎");
    assert Pages.values[20].startsWith("ᐁᐂᐃ");
    for (String code : new String[] {"aixin", "24946"}) {
      java.util.List<Engine.Pick> list = e.query(code);
      String key =
          code.equals("aixin")
              ? code
              : Actions.roman(new Nine(e, code, java.util.Collections.emptyList()).reading);
      symbols.suggest(key, code.length(), list);
      System.out.println(code + " #5 = " + list.get(4).word);
      assert list.get(4).word.equals("❤️") && list.get(4).used == 5;
    }
    for (int i = 2; i <= 9; i++) {
      String set = Actions.variants(i);
      int mid = set.length() / 2;
      assert set.charAt(Symbols.slide(mid, set.length(), 0, 23)) == '0' + i;
      assert Character.isLowerCase(set.charAt(Symbols.slide(mid, set.length(), -23, 23)));
      assert Character.isUpperCase(set.charAt(Symbols.slide(mid, set.length(), 23, 23)));
    }
    assert Actions.phrases("甲\n\n乙").size() == 2;

    Fuzzy f = new Fuzzy(new FileInputStream("assets/syllables"));
    for (int d = 0; d < 4; d++) {
      int[] modes = {d, d, d, d, d};
      for (String[] pair :
          new String[][] {
            {"pan", "pang"},
            {"lin", "ling"},
            {"sen", "seng"},
            {"na", "la"},
            {"zi", "zhi"},
            {"fa", "ha"},
            {"li", "ri"}
          }) {
        assert f.alternatives(pair[0], modes).contains(pair[1]) == ((d & 1) != 0) : pair[0];
        assert f.alternatives(pair[1], modes).contains(pair[0]) == ((d & 2) != 0) : pair[1];
      }
    }
    for (String rawCode : new String[] {"zhon", "on", "9466", "pan", "lin", "nanjin"}) {
      boolean numeric = rawCode.equals("9466");
      Nine ans = numeric ? new Nine(e, rawCode, java.util.Collections.emptyList()) : null;
      java.util.List<Engine.Pick> picks = e.query(rawCode);
      picks.removeIf(p -> p.fix);
      f.append(e, rawCode, ans, new int[] {1, 0, 0, 0, 0}, picks);
      System.out.print(rawCode + " ");
      picks.stream().limit(7).forEach(p -> System.out.print(p.word + " "));
      System.out.println();
      if (rawCode.equals("zhon") || numeric)
        assert picks.stream().limit(5).anyMatch(p -> p.word.equals("中"));
      if (rawCode.equals("pan")) assert picks.stream().anyMatch(p -> p.word.equals("胖") && p.fix);
      if (rawCode.equals("nanjin")) assert picks.stream().anyMatch(p -> p.word.equals("南京"));
    }
    Drag oldSix = new Drag(false, true);
    oldSix.update(-49, 3, 91, false, 44, 15);
    assert oldSix.active;
    Edit typed = new Edit();
    for (String key : "7264".split("")) {
      Drag hit = new Drag(false, !typed.raw.isEmpty());
      hit.updateIfEnabled(typed.raw.isEmpty(), key.equals("6") ? -49 : 2, 3, 91, false, 44, 15);
      if (!hit.active) typed.insert(key);
    }
    assert typed.raw.equals("7264");
    assert e.query(typed.raw).stream().anyMatch(p -> p.word.equals("胖"));
    System.out.println("rollover: " + typed.raw);

    int[] fine = new int[Fuzzy.labels.length];
    fine[1] = 3;
    fine[5] = 1;
    assert f.alternatives("sen", fine).contains("seng");
    assert !f.alternatives("guan", fine).contains("guang");
    assert !f.alternatives("pan", fine).contains("pang");
    assert f.alternatives("zi", fine).contains("zhi");
    assert !f.alternatives("si", fine).contains("shi");
    fine[0] = 1;
    assert f.alternatives("pan", fine).contains("pang");
    assert !f.alternatives("guan", fine).contains("guang");
    assert !f.alternatives("jian", fine).contains("jiang");
    fine[4] = 2;
    assert f.alternatives("guang", fine).contains("guan");
    assert !f.alternatives("guan", fine).contains("guang");
    String data = "dz\t地址甲\n传统条目\ndz\t地址乙";
    for (boolean nine : new boolean[] {false, true}) {
      String code = nine ? "39" : "dz";
      java.util.List<Engine.Pick> results = e.query(code);
      Shortcuts.add(data, code, nine, results);
      assert results.get(0).literal && results.get(0).word.equals("地址甲");
      assert results.get(1).word.equals("地址乙");
    }
    assert Shortcuts.text("传统条目").equals("传统条目");
    assert e.reading("闪电").equals("shandian");
    assert Fuzzy.digits(e.reading("闪电")).equals("74263426");
    java.util.List<Engine.Pick> deletedChoices = Reselect.find(e, "闪电", true);
    assert deletedChoices.get(0).word.equals("删掉");
    assert deletedChoices.get(1).word.equals("闪电") && deletedChoices.get(1).literal;
    assert deletedChoices.stream().anyMatch(p -> p.word.equals("少点"));
    assert Reselect.find(e, "闪电", false).stream().noneMatch(p -> p.word.equals("删掉"));
    assert Reselect.find(e, "123456", true).isEmpty();
    System.out.print("74263426 → ");
    deletedChoices.stream().limit(6).forEach(p -> System.out.print(p.word + " "));
    System.out.println();
    Drag slow = new Drag(false, false);
    slow.delay = 150;
    assert slow.update(60, 0, 100, false, 44, 15) == 0;
    assert slow.update(60, 0, 160, false, 44, 15) == 1;
    assert !Actions.numberSwipe(0, -50, 110, 44, 150);

    System.out.println("PASS");
  }
}
