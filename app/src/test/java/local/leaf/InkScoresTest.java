// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import static org.junit.Assert.*;

import java.nio.FloatBuffer;
import java.util.*;
import org.junit.Test;

public class InkScoresTest {
  @Test
  public void rasterIgnoresPenLifts() {
    assertArrayEquals(
        InkScores.raster(Collections.singletonList(new float[] {5, 6, 15, 6, 15, 18})),
        InkScores.raster(Arrays.asList(new float[] {5, 6, 15, 6}, new float[] {15, 6, 15, 18})),
        0f);
  }

  @Test
  public void blankAndLatinDoNotCrowdOutChinese() {
    InkScores s =
        InkScores.decode(
            FloatBuffer.wrap(new float[] {.95f, .01f, .02f, .02f, .01f, .80f, .04f, .15f}),
            new int[] {0, 0, '子', '好'});
    assertEquals(Arrays.asList("好", "子"), s.words);
    assertEquals(Arrays.asList("好", "子", "大"), s.mix(Arrays.asList("大", "好")));
  }

  @Test
  public void weakImageKeepsTemplateFirst() {
    InkScores s = InkScores.decode(FloatBuffer.wrap(new float[] {.99f, .01f}), new int[] {0, '于'});
    assertEquals(Arrays.asList("十", "于"), s.mix(Collections.singletonList("十")));
  }
}
