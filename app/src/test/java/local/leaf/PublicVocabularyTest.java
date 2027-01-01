// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import java.io.FileInputStream;
import org.junit.Test;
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
}

