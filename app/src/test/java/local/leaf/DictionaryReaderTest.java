// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import static org.junit.Assert.*;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import org.junit.*;

public class DictionaryReaderTest {
  private List<String> parse(String name, byte[] data) throws Exception {
    Path file = Files.createTempFile("leve", "dict");
    try {
      Files.write(file, data);
      List<String> words = new ArrayList<>();
      DictionaryReader r =
          new DictionaryReader(
              new FileInputStream("assets/syllables"),
              new FileInputStream("assets/readings.tsv"),
              (w, p, f) -> words.add(w + "|" + p + "|" + f));
      r.read(file.toFile(), name);
      return words;
    } finally {
      Files.deleteIfExists(file);
    }
  }

  @Test
  public void plain() throws Exception {
    List<String> rows =
        parse(
            "demo.txt",
            ("\ufeff青叶输入法\n# ignore\n你好 123\n自定义词\tzi4 ding4 yi4 ci2\t120\nleveboard\n女儿 nǚ ér\n")
                .getBytes("UTF-8"));
    assertEquals(
        Arrays.asList(
            "青叶输入法|qing ye shu ru fa|1",
            "你好|ni hao|123",
            "自定义词|zi ding yi ci|120",
            "leveboard||1",
            "女儿|nv er|1"),
        rows);
    assertEquals("青叶|qing ye|1", parse("c.txt", "青叶\n".getBytes("GB18030")).get(0));
    assertEquals("青叶|qing ye|1", parse("c.txt", "青叶\n".getBytes("UTF-16")).get(0));
  }

  @Test
  public void rime() throws Exception {
    String text =
        "---\n"
            + "name: sample\n"
            + "columns:\n"
            + "  - text\n"
            + "  - weight\n"
            + "  - code\n"
            + "...\n"
            + "重庆\t89%\tchong qing\n"
            + "绿叶\t3\tlv ye\n";
    assertEquals(
        Arrays.asList("重庆|chong qing|89", "绿叶|lv ye|3"),
        parse("r.dict.yaml", text.getBytes("UTF-8")));
    assertEquals(
        "输入法|shu ru fa|75",
        parse("r.dict.yaml", "---\nname: x\n...\n输入法\tshurufa\t75".getBytes("UTF-8")).get(0));
  }

  private byte[] scel(int version) throws Exception {
    ByteBuffer b = ByteBuffer.allocate(12000).order(ByteOrder.LITTLE_ENDIAN);
    b.putInt(0x1540).put((byte) version);
    b.position(0x1540);
    b.putInt(2);
    b.putShort((short) 3).putShort((short) 8).put("qing".getBytes("UTF-16LE"));
    b.putShort((short) 9).putShort((short) 4).put("ye".getBytes("UTF-16LE"));
    b.position(version == 68 ? 0x2628 : 0x26c4);
    b.putShort((short) 2).putShort((short) 4).putShort((short) 3).putShort((short) 9);
    for (String word : new String[] {"青叶", "清夜"})
      b.putShort((short) 4)
          .put(word.getBytes("UTF-16LE"))
          .putShort((short) 10)
          .putShort((short) 77)
          .putLong(0);
    return Arrays.copyOf(b.array(), b.position());
  }

  @Test
  public void binary() throws Exception {
    for (int version : new int[] {68, 69}) {
      byte[] bytes = scel(version);
      assertEquals(Arrays.asList("青叶|qing ye|77", "清夜|qing ye|77"), parse("test.scel", bytes));
      assertThrows(
          IOException.class, () -> parse("test.scel", Arrays.copyOf(bytes, bytes.length - 1)));
    }
  }

  @Test
  public void rejectInvalid() {
    assertThrows(IOException.class, () -> parse("test.scel", new byte[500]));
    assertThrows(IOException.class, () -> parse("test.txt", "***".getBytes("UTF-8")));
    assertThrows(
        IOException.class,
        () -> parse("test.dict.yaml", "---\nname: broken\n青叶".getBytes("UTF-8")));
  }
}
