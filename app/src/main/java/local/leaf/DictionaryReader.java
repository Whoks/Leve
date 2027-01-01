// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import java.io.*;
import java.nio.charset.*;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;

/** No YAML execution or external includes. All output goes to a transaction-owned sink. */
final class DictionaryReader {
  static final int MAX_FILE = 32 * 1024 * 1024, MAX_ROWS = 500000;

  interface Sink {
    void put(String word, String py, int weight) throws IOException;
  }

  private final Fuzzy syllables;
  private final Map<Integer, String> readings = new HashMap<>();
  private final Sink sink;
  int accepted, skipped;
  private static final Pattern LATIN = Pattern.compile("[a-z]{2,28}('[a-z]+)?");

  static boolean validWord(String word, String py) {
    if (word.isEmpty()
        || word.length() > 64
        || word.codePoints().anyMatch(c -> Character.isISOControl(c) || c == 0xfffd)) return false;
    if (py.isEmpty()) return LATIN.matcher(word).matches() && word.length() <= 28;
    return py.length() <= 96 && Actions.roman(py).length() <= 64 && py.matches("[a-z]+( [a-z]+)*");
  }

  DictionaryReader(InputStream syllableData, InputStream sounds, Sink sink) throws IOException {
    this.sink = sink;
    syllables = new Fuzzy(syllableData);
    try (BufferedReader in = new BufferedReader(new InputStreamReader(sounds, "UTF-8"))) {
      String row;
      while ((row = in.readLine()) != null) {
        String[] col = row.split("\t", 2);
        if (col.length == 2)
          readings.put(col[0].codePointAt(0), normalize(col[1].split(" ", 2)[0]));
      }
    }
  }

  static String normalize(String code) {
    String n =
        Normalizer.normalize(code.toLowerCase(Locale.ROOT).replace("u:", "v"), Normalizer.Form.NFD)
            .replace("u\u0308", "v")
            .replaceAll("\\p{M}", "")
            .replaceAll("[1-5'’\\s]+", " ")
            .trim();
    return n;
  }

  private String infer(String word) {
    StringJoiner py = new StringJoiner(" ");
    for (int i = 0; i < word.length(); ) {
      int cp = word.codePointAt(i);
      String sound = readings.get(cp);
      if (sound == null) return null;
      py.add(sound);
      i += Character.charCount(cp);
    }
    return py.toString();
  }

  private void entry(String word, String code, int weight) throws IOException {
    if (accepted + skipped >= MAX_ROWS) throw new IOException("单个词库最多 50 万行");
    word = word.trim();
    if (word.isEmpty() || word.length() > 64 || code.length() > 192) {
      skipped++;
      return;
    }
    String py = normalize(code);
    if (py.isEmpty()) {
      if (LATIN.matcher(word.toLowerCase(Locale.ROOT)).matches())
        word = word.toLowerCase(Locale.ROOT);
      else py = infer(word);
    } else if (py.matches("[a-z]{1,64}")) {
      List<String> parts = syllables.split(py);
      if (!parts.isEmpty()) py = String.join(" ", parts);
    }
    if (py == null || !validWord(word, py)) {
      skipped++;
      return;
    }
    if (!py.isEmpty())
      for (String s : py.split(" "))
        if (!syllables.valid.contains(s)) {
          skipped++;
          return;
        }
    sink.put(word, py, weight);
    accepted++;
  }

  static Charset encoding(File file) throws IOException {
    try (InputStream in = new FileInputStream(file)) {
      int a = in.read(), b = in.read();
      if (a == 255 && b == 254) return StandardCharsets.UTF_16LE;
      if (a == 254 && b == 255) return StandardCharsets.UTF_16BE;
    }
    try (Reader r =
        new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8.newDecoder())) {
      char[] chunk = new char[8192];
      while (r.read(chunk) != -1) {}
      return StandardCharsets.UTF_8;
    } catch (CharacterCodingException e) {
      return Charset.forName("GB18030");
    }
  }

  void read(File file, String name) throws IOException {
    if (file.length() > MAX_FILE) throw new IOException("文件超过 32 MiB");
    String ext = name.toLowerCase(Locale.ROOT);
    try (BufferedInputStream in = new BufferedInputStream(new FileInputStream(file))) {
      in.mark(8);
      int a = in.read(), b = in.read();
      in.reset();
      if (ext.endsWith(".scel") || (a == 64 && b == 21)) scel(new DataInputStream(in));
      else
        text(
            new BufferedReader(new InputStreamReader(in, encoding(file).newDecoder())),
            ext.endsWith(".yaml"));
    } catch (EOFException e) {
      throw new IOException("文件不完整，无法导入");
    }
    if (accepted == 0) throw new IOException("未找到可用词条，请检查格式或拼音");
  }

  private static int weight(String value) {
    try {
      return (int)
          Math.max(0, Math.min(1000000000, Double.parseDouble(value.replace("%", "").trim())));
    } catch (NumberFormatException bad) {
      return 1;
    }
  }

  private static String line(Reader in) throws IOException {
    StringBuilder s = new StringBuilder();
    int ch;
    while ((ch = in.read()) != -1 && ch != '\n') {
      if (ch != '\r' && ch != 0xfeff) s.append((char) ch);
      if (s.length() > 16384) throw new IOException("文本行过长，请检查格式");
    }
    return ch == -1 && s.length() == 0 ? null : s.toString();
  }

  private void text(Reader in, boolean yaml) throws IOException {
    String row;
    boolean header = false, columns = false, custom = false;
    List<String> fields = new ArrayList<>();
    while ((row = line(in)) != null) {
      String trim = row.trim();
      if (trim.isEmpty() || trim.startsWith("#")) continue;
      if (trim.equals("---")) {
        header = true;
        yaml = true;
        continue;
      }
      if (trim.equals("...")) {
        header = false;
        columns = false;
        continue;
      }
      if (header) {
        if (trim.startsWith("columns:")) {
          custom = columns = true;
          String value = trim.substring(8).replace("[", "").replace("]", "").trim();
          if (!value.isEmpty()) fields.addAll(Arrays.asList(value.split("\\s*,\\s*")));
        } else if (columns && trim.startsWith("-"))
          fields.add(trim.substring(1).trim().split("\\s+", 2)[0]);
        else columns = false;
        continue;
      }
      if (yaml && trim.matches("[a-z_]+:.*")) continue;
      String[] cols = row.split("\t", -1);
      if (custom) {
        int w = fields.indexOf("text"), p = fields.indexOf("code"), f = fields.indexOf("weight");
        if (w < 0 || w >= cols.length) {
          skipped++;
          continue;
        }
        entry(
            cols[w],
            p < 0 || p >= cols.length ? "" : cols[p],
            f < 0 || f >= cols.length ? 1 : weight(cols[f]));
        continue;
      }
      if (cols.length > 1) {
        String code = cols[1].trim();
        boolean onlyWeight = code.matches("[0-9.]+%?");
        entry(
            cols[0],
            onlyWeight ? "" : code,
            cols.length > 2 ? weight(cols[2]) : onlyWeight ? weight(code) : 1);
      } else {
        String[] parts = trim.split("[\\s,，]+");
        int end = parts.length;
        int freq = 1;
        if (end > 1 && parts[end - 1].matches("[0-9.]+%?")) freq = weight(parts[--end]);
        entry(parts[0], String.join(" ", Arrays.copyOfRange(parts, 1, end)), freq);
      }
    }
    if (header) throw new IOException("Rime 文件头缺少 ...");
  }

  private static int u16(DataInputStream in) throws IOException {
    return in.readUnsignedByte() | (in.readUnsignedByte() << 8);
  }

  private static void check(boolean ok) throws IOException {
    if (!ok) throw new IOException("不支持的 SCEL 版本或损坏的词库");
  }

  private static String utf16(DataInputStream in, int bytes) throws IOException {
    check(bytes > 0 && bytes <= 4096 && bytes % 2 == 0);
    byte[] b = new byte[bytes];
    in.readFully(b);
    return new String(b, StandardCharsets.UTF_16LE);
  }

  private void scel(DataInputStream in) throws IOException {
    check(u16(in) == 0x1540 && u16(in) == 0);
    int version = in.readUnsignedByte();
    check(version == 0x44 || version == 0x45);
    int offset = version == 0x45 ? 0x26c4 : 0x2628;
    check(in.skipBytes(0x1540 - 5) == 0x1540 - 5);
    int count = u16(in);
    u16(in);
    check(count > 0 && count <= 1024);
    Map<Integer, String> table = new HashMap<>();
    int pos = 0x1544;
    while (pos + 4 <= offset) {
      int key = u16(in), len = u16(in);
      pos += 4;
      if (len == 0) break;
      check(len <= 32 && pos + len <= offset);
      table.put(key, utf16(in, len));
      pos += len;
    }
    check(!table.isEmpty() && in.skipBytes(offset - pos) == offset - pos);
    byte[] scratch = new byte[4096];
    while (in.available() > 0) {
      int n = u16(in), bytes = u16(in);
      if (n == 0 && bytes == 0) {
        while (in.available() > 0) check(in.read() == 0);
        break;
      }
      check(n > 0 && bytes > 0 && bytes <= 512 && bytes % 2 == 0);
      StringJoiner code = new StringJoiner(" ");
      for (int i = 0; i < bytes; i += 2) {
        String py = table.get(u16(in));
        check(py != null);
        code.add(py);
      }
      String py = code.toString();
      for (int i = 0; i < n; i++) {
        String word = utf16(in, u16(in));
        int ext = u16(in);
        check(ext >= 2 && ext <= 4096);
        int freq = u16(in);
        in.readFully(scratch, 0, ext - 2);
        entry(word, py, freq);
      }
    }
  }
}
