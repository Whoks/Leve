// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import java.io.FileInputStream;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertEquals;

public class PublicVocabularyTest {
  @Test public void commonReadingsAndConversations() throws Exception {
    Engine engine = new Engine(new FileInputStream("assets/words"));
    for (String example : new String[] {
        "jichang 机场", "5424264 机场", "ditie 地铁", "34843 地铁", "beifen 备份",
        "xukezheng 许可证", "zidingyi 自定义", "kuaidi 快递", "shuo 说", "ka 卡", "chi 吃", "zou 走", "ran 然", "nihao 你好",
        "64426 你好", "wozhidao 我知道", "wenti 问题", "meiguanxi 没关系",
        "7487832 输入法", "yinhang 银行", "chongqing 重庆", "yinyue 音乐",
        "zaijian 再见", "zaoshanghao 早上好",
        "94664486 中国", "xiexie 谢谢", "943943 谢谢"
    }) {
      String[] pair = example.split(" ");
      assertEquals(pair[0], pair[1], engine.query(pair[0]).get(0).word);
    }
  }

  @Test public void initialsAcrossLayouts() throws Exception {
    Engine engine = new Engine(new FileInputStream("assets/words"));
    for (String raw : new String[] {"222222", "333333", "444444", "555555", "666666",
        "777777", "888888", "999999", "hhhhhh", "xxx", "nh", "64", "64426", "7264"}) {
      List<String> locks = Collections.emptyList();
      List<Engine.Pick> picks = Character.isDigit(raw.charAt(0))
          ? new Nine(engine, raw, locks).picks : engine.query(raw);
      String original = picks.isEmpty() ? "" : picks.get(0).word;
      engine.predict(picks, raw, locks);
      if (raw.equals("64426") || raw.equals("7264") || raw.equals("64"))
        assertEquals(original, picks.get(0).word);
      if (raw.equals("64426") || raw.equals("7264")) continue;
      if (raw.equals("nh") || raw.equals("64"))
        assertTrue(picks.stream().anyMatch(p -> p.word.equals("你好")));
      else
        assertTrue(raw, picks.stream().anyMatch(p -> p.abbreviated && p.used == raw.length()
            && p.word.length() == raw.length() && p.word.chars().distinct().count() == 1));
      if (raw.equals("444444") || raw.equals("hhhhhh"))
        assertEquals("哈哈哈哈哈哈", picks.get(0).word);
    }
    List<Engine.Pick> locked = new ArrayList<>();
    engine.predict(locked, "444444", Collections.singletonList("g"));
    assertTrue(locked.stream().noneMatch(p -> p.word.contains("哈")));
  }
}
