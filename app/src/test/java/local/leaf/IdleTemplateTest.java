// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import static org.junit.Assert.*;

import java.time.*;
import java.util.Random;
import org.junit.Test;

public class IdleTemplateTest {
  private final ZonedDateTime now = ZonedDateTime.parse("2026-12-27T09:05:07+08:00");
  private final IdleTemplate.Frame f = new IdleTemplate.Frame(now, 42);

  private String render(String text) {
    return new IdleTemplate(text).render(f);
  }

  @Test
  public void splitLayout() {
    IdleTemplate t =
        new IdleTemplate(
            "@tap n = add(n,1)\n@right {compact(total,1)}\n@left {time('HH:mm')}\n@center {n}");
    f.values.put("total", 234567L);
    t.event("tap", f);
    assertArrayEquals(new String[] {"09:05", "1", "234.5k"}, t.layout(f));
    assertEquals("@left hello", render("@@left hello"));
    assertThrows(IllegalArgumentException.class, () -> new IdleTemplate("@left abc\n无分区"));
  }

  @Test
  public void numbers() {
    assertEquals("234k", render("{compact(234567)}"));
    assertEquals("999.99k", render("{compact(999999,2)}"));
    assertEquals("2.00m", render("{compact(2000000,2)}"));
    assertEquals("-1b", render("{compact(sub(0,1000000000))}"));
    assertEquals("12", render("{compact(12,1)}"));
    assertEquals("0.67 —", render("{ratio(2,3,2)} {ratio(2,0,3)}"));
    assertEquals("-9.22e", IdleTemplate.compact(Long.MIN_VALUE, 2));
  }

  @Test
  public void pinsAndReset() {
    PersonalRank r = new PersonalRank();
    r.select("9:64", "你");
    r.select("26:ni", "你");
    r.select("9:64", "米");
    r.togglePin("9:64", "米");
    PersonalRank copy = new PersonalRank();
    copy.load(r.save());
    copy.resetWord("你", false);
    assertEquals(1, copy.scoreCount());
    assertFalse(copy.pinned("26:mi", "米"));
    copy.clearScores();
    assertTrue(copy.pinned("9:64", "米"));
    copy.togglePin("9:64", "米");
    assertEquals("", copy.save());
  }

  @Test
  public void nestedGreeting() {
    assertEquals("09:05:07  早上好", render(IdleTemplate.EXAMPLES[0]));
    f.now = now.plusHours(3);
    assertEquals("12:05:07  下午好", render(IdleTemplate.EXAMPLES[0]));
    f.now = now.plusHours(12);
    assertEquals("21:05:07  晚上好", render(IdleTemplate.EXAMPLES[0]));
  }

  @Test
  public void elapsedTimeAndDateDependencies() {
    IdleTemplate t = new IdleTemplate("@tap last = epoch\n{today} {sub(epoch,last)}");
    t.event("tap", f);
    f.now = now.plusSeconds(42);
    assertEquals("0 42", t.render(f));
    assertTrue(t.refs.contains("today"));
    assertEquals("@Leve", render("@@Leve"));
  }

  @Test
  public void escape() {
    assertEquals("{早} '", render("{{早}} {'\\''}"));
  }

  @Test
  public void stableDraw() {
    IdleTemplate t = new IdleTemplate(IdleTemplate.EXAMPLES[1]);
    String first = t.render(f);
    assertTrue(t.interactive);
    assertFalse(t.ticking);
    f.now = now.plusSeconds(5);
    assertEquals(first, t.render(f));
    f.seed = 890123412312L;
    assertNotEquals(first, t.render(f));
  }

  @Test
  public void rotate() {
    String s = "{cycle(2,'a','b')}";
    String first = render(s);
    f.now = now.plusSeconds(2);
    assertNotEquals(first, render(s));
    f.now = now.plusSeconds(4);
    assertEquals(first, render(s));
  }

  @Test
  public void petFeedsOnlyOnEvents() {
    IdleTemplate t = new IdleTemplate(IdleTemplate.EXAMPLES[3]);
    f.values.put("chars", 8L);
    t.event("type", f);
    assertTrue(t.render(f).endsWith("饱腹 8"));
    for (int i = 0; i < 100; i++) t.render(f);
    t.event("tap", f);
    assertEquals(7, f.get("food"));
    for (int i = 0; i < 100; i++) t.event("type", f);
    assertEquals(99, f.get("food"));
  }

  @Test
  public void showAndTap() {
    IdleTemplate t = new IdleTemplate("@show n = add(n,1)\n@tap n = mul(n,3)\n{n}");
    t.event("show", f);
    t.event("tap", f);
    assertEquals("3", t.render(f));
  }

  @Test
  public void rolloverAtLocalMonday() {
    IdleState s = new IdleState();
    s.advance(now, 9);
    s.advance(now.plusDays(1), 2);
    assertEquals(2, s.frame.get("today"));
    assertEquals(2, s.frame.get("week"));
    assertEquals(11, s.frame.get("total"));
    s.advance(now.plusDays(2), 0);
    assertEquals(0, s.frame.get("today"));
    assertEquals(2, s.frame.get("week"));
  }

  @Test
  public void mathAndZero() {
    assertEquals("0 0 7", render("{div(8,0)} {mod(1,0)} {if(eq(1,1),sub(9,2),4)}"));
  }

  @Test
  public void rejectInvalid() {
    for (String bad :
        new String[] {
          "{",
          "}",
          "{time('xxx')}",
          "{time('HHHHHH')}",
          "{foo}",
          "{if(1)}",
          "@tap total = 0",
          "{clipboard}",
          "@bad n = 1",
          "{file('/data')}",
          "{pick()}",
          "{cycle(1)}",
          new String(new char[2049]),
          "{" + String.join("", java.util.Collections.nCopies(20, "add(")) + "1}"
        }) {
      assertThrows(bad, IllegalArgumentException.class, () -> render(bad));
    }
  }

  @Test
  public void boundedFuzz() {
    Random generator = new Random(7264);
    String alphabet = "{}abc@#'\"\\()123 ,\n";
    for (int i = 0; i < 4000; i++) {
      StringBuilder b = new StringBuilder();
      for (int j = generator.nextInt(100); j > 0; j--)
        b.append(alphabet.charAt(generator.nextInt(alphabet.length())));
      try {
        assertTrue(render(b.toString()).length() <= 256);
      } catch (IllegalArgumentException expected) {
      }
    }
  }

  @Test
  public void renderCostSmoke() {
    IdleTemplate t = new IdleTemplate(IdleTemplate.EXAMPLES[0]);
    long start = System.nanoTime();
    for (int i = 0; i < 10000; i++) assertEquals("09:05:07  早上好", t.render(f));
    System.out.println("10000 renders (ms) " + (System.nanoTime() - start) / 1000000);
  }
}
