// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import static org.junit.Assert.*;

import java.io.*;
import java.util.*;
import org.junit.Test;

public class InputStressTest {
  @Test
  public void randomEditsAgainstReference() {
    Random rng = new Random(72643426);
    Edit edit = new Edit();
    StringBuilder reference = new StringBuilder();
    int pos = 0;
    for (int i = 0; i < 50000; i++) {
      int action = rng.nextInt(10);
      if (action < 5) {
        String key = Integer.toString(2 + rng.nextInt(8));
        edit.insert(key);
        reference.insert(pos++, key);
      } else if (action < 8) {
        int delta = rng.nextInt(17) - 8;
        edit.move(delta);
        pos = Math.max(0, Math.min(reference.length(), pos + delta));
      } else if (action == 8) {
        edit.back(false);
        if (pos > 0) reference.deleteCharAt(--pos);
      } else {
        edit.clear();
        reference.setLength(0);
        pos = 0;
      }
      assertEquals(reference.toString(), edit.raw);
      assertEquals(pos, edit.at);
    }
  }

  @Test
  public void swipingBackRestoresUnicode() {
    String original = "你好🌻abc";
    StringBuilder text = new StringBuilder(original);
    Actions.Editor editor =
        new Actions.Editor() {
          public String remove() {
            if (text.length() == 0) return null;
            int index = text.offsetByCodePoints(text.length(), -1);
            String out = text.substring(index);
            text.setLength(index);
            return out;
          }

          public boolean put(String s) {
            text.append(s);
            return true;
          }
        };
    Actions.Undo undo = new Actions.Undo();
    for (int n = 1; n < 20; n++) {
      undo.slide(-n, editor);
      assertEquals(original, text.toString() + undo.remaining());
      undo.slide(n + 2, editor);
      assertEquals(original, text.toString());
      assertTrue(undo.remaining().isEmpty());
    }
  }

  @Test
  public void fastVerticalAndMultiTouchNeverTrigger() {
    for (int ms = 0; ms < 105; ms++) {
      assertFalse(Actions.numberSwipe(0, -200, ms, 44));
      assertEquals(0, new Drag(true, false).update(-100, 0, ms, true, 44, 15));
    }
  }

  @Test
  public void recordDictionaryLatency() throws Exception {
    Engine e;
    try (InputStream data = new FileInputStream("assets/words")) {
      e = new Engine(data);
    }
    String[] cases = {"nihao", "7264", "zhongguo", "64426", "74263426"};
    long[] samples = new long[300];
    for (int i = -25; i < samples.length; i++) {
      String key = cases[(i + 25) % cases.length];
      long start = System.nanoTime();
      assertFalse(e.query(key).isEmpty());
      if (i >= 0) samples[i] = System.nanoTime() - start;
    }
    Arrays.sort(samples);
    System.out.println(
        "JVM dictionary micros p50=" + samples[150] / 1000 + " p95=" + samples[284] / 1000);
  }
}
