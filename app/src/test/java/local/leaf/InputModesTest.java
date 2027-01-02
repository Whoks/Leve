// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import static org.junit.Assert.*;

import java.io.*;
import java.util.*;
import org.junit.*;

public class InputModesTest {
  private static EnglishLexicon lex;
  private static InkMatcher ink;

  @Test
  public void edgeDwellToleratesDriftButStopsOutsideBand() {
    assertEquals(-1, Drag.edge(31, 10, 360, 290, 36, 12, 0));
    assertEquals(-1, Drag.edge(43, -10, 360, 290, 36, 12, -1));
    assertEquals(0, Drag.edge(49, 10, 360, 290, 36, 12, -1));
    assertEquals(1, Drag.edge(328, 10, 360, 290, 36, 12, 0));
    assertEquals(1, Drag.edge(317, 10, 360, 290, 36, 12, 1));
    assertEquals(0, Drag.edge(310, 10, 360, 290, 36, 12, 1));
    assertEquals(0, Drag.edge(10, -30, 360, 290, 36, 12, -1));
    assertEquals(0, Drag.edge(31, 10, 360, 290, 18, 12, 0));
  }

  @BeforeClass
  public static void load() throws Exception {
    lex = new EnglishLexicon(new FileInputStream("assets/english.lex"));
    ink =
        new InkMatcher(
            new FileInputStream("assets/ink.bin"), new FileInputStream("assets/readings.tsv"));
  }

  @Test
  public void reverseOrder() {
    write(
        "中",
        new float[] {51, 3, 50, 99},
        new float[] {20, 68, 85, 66},
        new float[] {16, 25, 87, 22, 85, 69},
        new float[] {16, 25, 19, 70});
  }

  @Test
  public void english() {
    assertEquals("hello", lex.complete("hel").get(0).word);
    assertEquals("Hello", lex.complete("Hel").get(0).word);
    assertEquals("HELLO", lex.complete("HEL").get(0).word);
    assertEquals("hel", EnglishLexicon.prefix("你好hel"));
    assertEquals("", EnglishLexicon.prefix("hello "));
    assertEquals("", EnglishLexicon.prefix("a@some"));
    assertTrue(lex.complete("xqzqqq").isEmpty());
  }

  @Test
  public void learning() {
    PersonalRank r = new PersonalRank();
    r.select("en:hel", "help");
    List<Engine.Pick> picks = lex.complete("Hel");
    r.order("en:hel", picks);
    assertEquals("Help", picks.get(0).word);
    r.select("en:hel", "hello");
    r.select("en:hel", "hello");
    PersonalRank other = new PersonalRank();
    other.load(r.save());
    other.order("en:hel", picks);
    assertEquals("Hello", picks.get(0).word);
    other.load("");
    assertEquals("", other.save());
    for (int i = 0; i < 1800; i++) other.select("26:ni", "词" + i);
    assertEquals(PersonalRank.LIMIT, other.save().split("\n").length);
  }

  @Test
  public void pinyinPriority() {
    PersonalRank r = new PersonalRank();
    r.select("9:64", "米");
    List<Engine.Pick> picks =
        new ArrayList<>(
            Arrays.asList(new Engine.Pick("你", 2, false), new Engine.Pick("米", 2, false)));
    r.order("26:ni", picks);
    assertEquals("你", picks.get(0).word);
    r.order("9:64", picks);
    assertEquals("米", picks.get(0).word);
    Shortcuts.add("ni\t自定义", "64", true, picks);
    assertEquals("自定义", picks.get(0).word);
  }

  private void write(String expected, float[]... strokes) {
    List<float[]> data = new ArrayList<>();
    for (float[] line : strokes) data.add(InkMatcher.sample(line));
    List<String> picks = ink.match(data);
    System.out.println(expected + " " + picks.subList(0, Math.min(6, picks.size())));
    assertTrue(picks.toString(), picks.indexOf(expected) >= 0 && picks.indexOf(expected) < 6);
  }

  @Test
  public void strokes() {
    write("一", new float[] {5, 52, 100, 46});
    write("二", new float[] {23, 23, 75, 20}, new float[] {5, 95, 90, 90});
    write("十", new float[] {10, 39, 91, 34}, new float[] {52, 5, 50, 96});
    write("人", new float[] {50, 5, 39, 58, 5, 95}, new float[] {48, 31, 94, 90});
    write(
        "大",
        new float[] {185, 1026, 398, 1016},
        new float[] {291, 937, 173, 1173},
        new float[] {280, 1029, 407, 1166});
    write(
        "中",
        new float[] {16, 25, 19, 70},
        new float[] {16, 25, 87, 22, 85, 69},
        new float[] {20, 68, 85, 66},
        new float[] {51, 3, 50, 99});
  }

  @Test
  public void pronunciations() {
    assertTrue(ink.reading("行").contains("háng"));
    assertTrue(ink.reading("行").contains("xíng"));
    assertTrue(ink.reading("重").contains("zhòng"));
    assertTrue(ink.reading("重").contains("chóng"));
  }
}
