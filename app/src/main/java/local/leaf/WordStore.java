// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.*;

/** One writer, indexed reads from the IME worker. Library 0 holds personal entries. */
final class WordStore extends SQLiteOpenHelper {
  static final ExecutorService io = Executors.newSingleThreadExecutor();
  private static WordStore instance;

  static synchronized WordStore get(Context c) {
    if (instance == null) {
      instance = new WordStore(c.getApplicationContext());
      io.execute(
          () -> {
            try {
              instance.recover();
            } catch (SQLiteException ignored) {
            }
          });
    }
    return instance;
  }

  private final android.app.Application context;
  private final LinkedHashSet<String> trials = new LinkedHashSet<>();
  private static final int MAX_LIBS = 200, MAX_TOTAL = 1500000;

  private WordStore(Context c) {
    super(c, "lexicon.db", null, 1);
    context = (android.app.Application) c;
    setWriteAheadLoggingEnabled(true);
  }

  public void onCreate(SQLiteDatabase db) {
    db.execSQL(
        "CREATE TABLE lib(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL,enabled INTEGER"
            + " NOT NULL)");
    db.execSQL("INSERT INTO lib VALUES(0,'个人学习',1)");
    db.execSQL(
        "CREATE TABLE entry(lib INTEGER,word TEXT,py TEXT,code TEXT,t9 TEXT,weight"
            + " INTEGER,UNIQUE(lib,word,py))");
    db.execSQL("CREATE INDEX by_code ON entry(code)");
    db.execSQL("CREATE INDEX by_digits ON entry(t9)");
    db.execSQL("CREATE TABLE pending(phrases TEXT,ranking TEXT)");
  }

  public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
    throw new IllegalStateException("词库版本不受支持");
  }

  SharedPreferences prefs() {
    return context.getSharedPreferences("leaf", 0);
  }

  void notifyChange() {
    prefs().edit().putLong("dictChanged", System.nanoTime()).apply();
  }

  static final class Library {
    final long id, count;
    final String name;
    final boolean enabled;

    Library(Cursor c) {
      id = c.getLong(0);
      name = c.getString(1);
      enabled = c.getInt(2) != 0;
      count = c.getLong(3);
    }
  }

  List<Library> libraries() {
    List<Library> data = new ArrayList<>();
    try (Cursor c =
        getReadableDatabase()
            .rawQuery(
                "SELECT id,name,enabled,(SELECT COUNT(*) FROM entry WHERE lib=id AND (lib<>0 OR"
                    + " weight>=2)) FROM lib ORDER BY id",
                null)) {
      while (c.moveToNext()) data.add(new Library(c));
    }
    return data;
  }

  void enable(long id, boolean on) {
    getWritableDatabase()
        .execSQL("UPDATE lib SET enabled=? WHERE id=? AND id>0", new Object[] {on ? 1 : 0, id});
    notifyChange();
  }

  void remove(long id) {
    SQLiteDatabase db = getWritableDatabase();
    db.beginTransaction();
    try {
      db.delete("entry", "lib=?", new String[] {"" + id});
      if (id != 0) db.delete("lib", "id=?", new String[] {"" + id});
      db.setTransactionSuccessful();
    } finally {
      db.endTransaction();
    }
    if (id == 0) trials.clear();
    notifyChange();
  }

  private static long create(SQLiteDatabase db, String name, boolean enabled) {
    ContentValues cv = new ContentValues();
    cv.put("name", name);
    cv.put("enabled", enabled ? 1 : 0);
    return db.insertOrThrow("lib", null, cv);
  }

  private static SQLiteStatement insert(SQLiteDatabase db) {
    return db.compileStatement(
        "INSERT OR REPLACE INTO entry(lib,word,py,code,t9,weight) VALUES(?,?,?,?,?,?)");
  }

  private static void put(SQLiteStatement stmt, long id, String word, String py, int weight) {
    String code = py.isEmpty() ? "!" + word : Actions.roman(py);
    stmt.bindLong(1, id);
    stmt.bindString(2, word);
    stmt.bindString(3, py);
    stmt.bindString(4, code);
    stmt.bindString(5, py.isEmpty() ? "" : Fuzzy.digits(code));
    stmt.bindLong(6, weight);
    stmt.executeInsert();
  }

  private static long number(SQLiteDatabase db, String sql) {
    return android.database.DatabaseUtils.longForQuery(db, sql, null);
  }

  String importFile(File source, String name) throws IOException {
    SQLiteDatabase db = getWritableDatabase();
    String result;
    db.beginTransaction();
    try (SQLiteStatement stmt = insert(db)) {
      if (number(db, "SELECT count(*) FROM lib") > MAX_LIBS) throw new IOException("外部词库已达 200 个");
      long id = create(db, name, true);
      DictionaryReader reader =
          new DictionaryReader(
              context.getAssets().open("syllables"),
              context.getAssets().open("readings.tsv"),
              (w, p, f) -> put(stmt, id, w, p, f));
      reader.read(source, name);
      long n = number(db, "SELECT count(*) FROM entry WHERE lib=" + id);
      if (number(db, "SELECT count(*) FROM entry WHERE lib>0") > MAX_TOTAL)
        throw new IOException("外部词库总计不能超过 150 万条");
      result = "已导入 " + n + " 条，跳过 " + reader.skipped + " 条，重复 " + (reader.accepted - n) + " 条";
      db.setTransactionSuccessful();
    } finally {
      db.endTransaction();
    }
    notifyChange();
    return result;
  }

  static final class Learned {
    final String word, py;
    final long id;

    Learned(Cursor c) {
      id = c.getLong(0);
      word = c.getString(1);
      py = c.getString(2);
    }
  }

  List<Learned> search(String query, int offset) {
    List<Learned> items = new ArrayList<>();
    String term = query.trim().toLowerCase(Locale.ROOT);
    try (Cursor c =
        getReadableDatabase()
            .rawQuery(
                "SELECT rowid,word,py FROM entry WHERE lib=0 AND (instr(word,?)>0 OR"
                    + " instr(code,?)>0 OR instr(t9,?)>0) ORDER BY rowid DESC LIMIT 41 OFFSET ?",
                new String[] {term, Actions.roman(term), term, "" + offset})) {
      while (c.moveToNext()) items.add(new Learned(c));
    }
    return items;
  }

  Learned learned(String word, String py) {
    try (Cursor c =
        getReadableDatabase()
            .rawQuery(
                "SELECT rowid,word,py FROM entry WHERE lib=0 AND word=? AND py=?",
                new String[] {word, py})) {
      return c.moveToFirst() ? new Learned(c) : null;
    }
  }

  void change(Learned old, String text, String spelling) throws IOException {
    SQLiteDatabase db = getWritableDatabase();
    String[] args = {"" + old.id, old.word, old.py};
    String where = "lib=0 AND rowid=? AND word=? AND py=?";
    int changed;
    if (text == null) changed = db.delete("entry", where, args);
    else {
      String word = text.trim(), py = DictionaryReader.normalize(spelling);
      if (py.isEmpty()) word = word.toLowerCase(Locale.ROOT);
      if (!DictionaryReader.validWord(word, py)) throw new IOException("请检查词条。中文请填写拼音，英文请留空拼音。");
      if (!py.isEmpty()) {
        Fuzzy f = new Fuzzy(context.getAssets().open("syllables"));
        if (!py.contains(" ") && !f.valid.contains(py)) py = String.join(" ", f.split(py));
        if (py.isEmpty()
            || !f.valid.containsAll(Arrays.asList(py.split(" ")))
            || !DictionaryReader.validWord(word, py)) throw new IOException("请用空格分隔有效拼音");
      }
      ContentValues v = new ContentValues();
      v.put("word", word);
      v.put("py", py);
      String code = py.isEmpty() ? "!" + word : Actions.roman(py);
      v.put("code", code);
      v.put("t9", py.isEmpty() ? "" : Fuzzy.digits(code));
      try {
        changed = db.update("entry", v, where, args);
      } catch (SQLiteConstraintException ex) {
        throw new IOException("这个词和读音已存在");
      }
    }
    if (changed == 0) throw new IOException("记录已变化，请重新搜索");
    trials.remove(old.word + "\t" + old.py);
    notifyChange();
  }

  void learn(String word, String py, int amount) {
    if (!DictionaryReader.validWord(word, py)) return;
    if (amount == 1) {
      String pair = word + "\t" + py;
      if (!trials.remove(pair)) {
        trials.add(pair);
        if (trials.size() > 256) trials.remove(trials.iterator().next());
        return;
      }
      amount = 2;
    }
    SQLiteDatabase db = getWritableDatabase();
    db.beginTransaction();
    try (SQLiteStatement stmt = insert(db)) {
      long hits =
          android.database.DatabaseUtils.longForQuery(
              db,
              "SELECT IFNULL(MAX(weight),0) FROM entry WHERE lib=0 AND word=? AND py=?",
              new String[] {word, py});
      put(stmt, 0, word, py, (int) Math.min(1000000, hits + amount));
      if (hits == 0 && number(db, "SELECT count(*) FROM entry WHERE lib=0") > 10000)
        db.execSQL(
            "DELETE FROM entry WHERE rowid IN(SELECT rowid FROM entry WHERE lib=0 ORDER BY"
                + " weight,rowid LIMIT 100)");
      db.setTransactionSuccessful();
    } finally {
      db.endTransaction();
    }
  }

  private static final String VISIBLE =
      " FROM entry JOIN lib ON lib.id=entry.lib WHERE enabled=1 AND (entry.lib!=0 OR weight>=2) ";

  void chinese(String raw, Nine nine, List<String> locks, List<Engine.Pick> result) {
    String key = Actions.roman(raw);
    if (key.isEmpty()) return;
    String column = nine == null ? "code" : "t9";
    String[] args = new String[key.length()];
    StringJoiner marks = new StringJoiner(",");
    for (int i = 0; i < key.length(); i++) {
      args[i] = key.substring(0, key.length() - i);
      marks.add("?");
    }
    Map<Integer, String> fixed = new HashMap<>();
    int locked = 0;
    for (String s : locks) {
      fixed.put(locked, s);
      locked += s.length();
    }
    List<Engine.Pick> full = new ArrayList<>(), partial = new ArrayList<>();
    Set<String> found = new HashSet<>();
    try (Cursor rows =
        getReadableDatabase()
            .rawQuery(
                "SELECT word,py,code"
                    + VISIBLE
                    + " AND "
                    + column
                    + " IN ("
                    + marks
                    + ") ORDER BY length(code) DESC, (entry.lib=0) DESC,weight DESC,entry.lib DESC"
                    + " LIMIT 192",
                args)) {
      while (rows.moveToNext()) {
        String word = rows.getString(0), py = rows.getString(1), code = rows.getString(2);
        if (nine != null && !Nine.allowed(py.replace(' ', (char) 39), 0, fixed, locked)) continue;
        int used = 0, letters = 0;
        while (used < raw.length() && letters < code.length()) {
          if (raw.charAt(used++) != '\'') letters++;
        }
        if (!found.add(word)) continue;
        Engine.Pick p = new Engine.Pick(word, used, false);
        p.reading = py;
        if (used == raw.length()) full.add(p);
        else partial.add(p);
      }
    }
    if (found.isEmpty()) return;
    result.removeIf(p -> found.contains(p.word) && p.used <= maxUsed(full, partial, p.word));
    result.addAll(0, full);
    int at = full.size();
    while (at < result.size() && result.get(at).used == raw.length()) at++;
    result.addAll(at, partial);
  }

  private static int maxUsed(List<Engine.Pick> full, List<Engine.Pick> partial, String w) {
    for (Engine.Pick p : full) if (p.word.equals(w)) return p.used;
    for (Engine.Pick p : partial) if (p.word.equals(w)) return p.used;
    return 0;
  }

  void english(String prefix, List<Engine.Pick> result) {
    String q = prefix.toLowerCase(Locale.ROOT);
    List<Engine.Pick> more = new ArrayList<>();
    Set<String> seen = new HashSet<>();
    try (Cursor rows =
        getReadableDatabase()
            .rawQuery(
                "SELECT word"
                    + VISIBLE
                    + " AND code>? AND code<? ORDER BY (entry.lib=0) DESC, weight DESC,length(word)"
                    + " LIMIT 36",
                new String[] {"!" + q, "!" + q + "{"})) {
      while (rows.moveToNext()) {
        String word = rows.getString(0);
        if (!seen.add(word)) continue;
        String suffix = word.substring(q.length());
        if (prefix.length() > 1 && prefix.equals(prefix.toUpperCase(Locale.ROOT)))
          suffix = suffix.toUpperCase(Locale.ROOT);
        more.add(new Engine.Pick(prefix + suffix, 0, false, true));
      }
    }
    result.removeIf(p -> seen.contains(p.word.toLowerCase(Locale.ROOT)));
    result.addAll(0, more);
  }

  private static final String MAGIC = "Leve-Dictionary-1";

  static void check(boolean ok) throws IOException {
    if (!ok) throw new IOException("备份文件损坏或版本不兼容");
  }

  static void writeText(DataOutputStream out, String s) throws IOException {
    check(s.length() <= 400000);
    byte[] bytes = s.getBytes("UTF-8");
    check(bytes.length <= 8388608);
    out.writeInt(bytes.length);
    out.write(bytes);
  }

  static String readText(DataInputStream in) throws IOException {
    int n = in.readInt();
    check(n >= 0 && n <= 8388608);
    byte[] bytes = new byte[n];
    in.readFully(bytes);
    return new String(bytes, "UTF-8");
  }

  void backup(OutputStream stream) throws IOException {
    try (DataOutputStream out =
        new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(stream)))) {
      out.writeUTF(MAGIC);
      writeText(out, prefs().getString("phrases", ""));
      writeText(out, context.getSharedPreferences("rank", 0).getString("entries", ""));
      List<Library> data = libraries();
      out.writeInt(data.size());
      for (Library lib : data) {
        out.writeUTF(lib.name);
        out.writeBoolean(lib.enabled);
        try (Cursor c =
            getReadableDatabase()
                .rawQuery(
                    "SELECT word,py,weight FROM entry WHERE lib=? ORDER BY rowid",
                    new String[] {"" + lib.id})) {
          out.writeInt(c.getCount());
          while (c.moveToNext()) {
            out.writeUTF(c.getString(0));
            out.writeUTF(c.getString(1));
            out.writeInt(c.getInt(2));
          }
        }
      }
      out.writeUTF(MAGIC);
    }
  }

  // Preferences are journalled in the same transaction; replay after a process interruption.
  void recover() {
    SQLiteDatabase db = getWritableDatabase();
    try (Cursor c = db.rawQuery("SELECT phrases,ranking FROM pending", null)) {
      if (!c.moveToFirst()) return;
      if (!context
          .getSharedPreferences("rank", 0)
          .edit()
          .putString("entries", c.getString(1))
          .commit()) throw new SQLiteException();
      if (!prefs()
          .edit()
          .putString("phrases", c.getString(0))
          .putLong("rankRestore", System.nanoTime())
          .commit()) throw new SQLiteException();
    }
    db.delete("pending", null, null);
    notifyChange();
  }

  String restore(InputStream stream) throws IOException {
    SQLiteDatabase db = getWritableDatabase();
    int externalCount = 0, n;
    db.beginTransaction();
    try (DataInputStream in =
            new DataInputStream(new BufferedInputStream(new GZIPInputStream(stream)));
        SQLiteStatement stmt = insert(db)) {
      check(MAGIC.equals(in.readUTF()));
      String phrases = readText(in), scores = readText(in);
      check(phrases.length() <= 400000 && scores.length() <= 300000);
      PersonalRank restored = new PersonalRank();
      restored.load(scores);
      check(scores.equals(restored.save()) && restored.scoreCount() <= PersonalRank.LIMIT);
      n = in.readInt();
      check(n >= 1 && n <= MAX_LIBS + 1);
      db.delete("entry", null, null);
      db.delete("lib", "id>0", null);
      for (int i = 0; i < n; i++) {
        String name = in.readUTF();
        check(!name.isEmpty() && name.length() <= 256);
        boolean enabled = in.readBoolean();
        long id = i == 0 ? 0 : create(db, name, enabled);
        int rows = in.readInt();
        check(rows >= 0 && rows <= (i == 0 ? 10000 : DictionaryReader.MAX_ROWS));
        if (i > 0) externalCount += rows;
        check(externalCount <= MAX_TOTAL);
        for (int k = 0; k < rows; k++) {
          String word = in.readUTF(), py = in.readUTF();
          int weight = in.readInt();
          check(DictionaryReader.validWord(word, py) && weight >= 0 && weight <= 1000000000);
          put(stmt, id, word, py, weight);
        }
      }
      check(MAGIC.equals(in.readUTF()) && in.read() == -1);
      db.delete("pending", null, null);
      db.execSQL("INSERT INTO pending VALUES(?,?)", new Object[] {phrases, scores});
      db.setTransactionSuccessful();
    } finally {
      db.endTransaction();
    }
    trials.clear();
    recover();
    return "已恢复 " + (n - 1) + " 个外部词库、学习词、常用语和调频记录";
  }
}
