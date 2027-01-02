// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import android.os.SystemClock;
import android.view.inputmethod.InputConnection;
import java.util.*;

final class WordLearning {
  final Leaf ime;

  WordLearning(Leaf host) {
    ime = host;
  }

  private String previous = "", spoken = "", expected = "", latin = "";
  private boolean partial;
  private long last;

  void reset() {
    previous = spoken = expected = latin = "";
    partial = false;
  }

  private boolean enabled() {
    return ime.preference("newWords", true) && ime.suggestions.safe();
  }

  private boolean adjacent(String text) {
    InputConnection ic = ime.getCurrentInputConnection();
    if (ic == null || text.isEmpty()) return false;
    CharSequence selected = ic.getSelectedText(0);
    if (selected != null && selected.length() > 0) return false;
    CharSequence before = ic.getTextBeforeCursor(text.length(), 0);
    return before != null && text.contentEquals(before);
  }

  private void record(String word, String py, int amount) {
    WordStore store = WordStore.get(ime);
    WordStore.io.execute(
        () -> {
          try {
            store.learn(word, py, amount);
          } catch (android.database.sqlite.SQLiteException ignored) {
            /* Continue input even if storage is full. */
          }
        });
  }

  void englishKey(String s) {
    if (!ime.english || !enabled() || ime.symbols || ime.layoutUi.numbers) {
      latin = "";
      return;
    }
    if (s.matches("[a-zA-Z]")) {
      if (latin.length() < 30) latin += s;
      return;
    }
    String typed = latin;
    latin = "";
    if (!(s.equals("English") || s.equals("换行") || s.matches("[.,!?:;]"))
        || typed.length() < 3
        || typed.length() > 24
        || !adjacent(typed)) return;
    String word = typed.toLowerCase(Locale.ROOT);
    EnglishLexicon e = ime.suggestions.english;
    if (e != null
        && !e.index.getOrDefault(word.substring(0, 2), Collections.emptyList()).contains(word))
      record(word, "", 1);
  }

  boolean continuing() {
    return !previous.isEmpty()
        && SystemClock.uptimeMillis() - last < 4500
        && enabled()
        && adjacent(expected);
  }

  void chosen(Engine.Pick pick, boolean continued, String output) {
    String raw = ime.composing.edit.raw;
    if (!enabled()
        || pick.abbreviated
        || pick.literal
        || pick.fix
        || pick.used <= 0
        || pick.used > raw.length()
        || !Reselect.eligible(pick.word)
        || ime.fuzzy == null) {
      reset();
      return;
    }
    String code = Actions.roman(raw.substring(0, pick.used));
    String py = pick.reading;
    if (py == null && ime.layoutUi.t9()) {
      String[] row = ime.engine.find(code);
      if (row != null)
        for (int i = 2; i < row.length; i++)
          if (row[i].endsWith(":" + pick.word)) {
            py = row[i].substring(0, row[i].indexOf(':')).replace('\'', ' ');
            break;
          }
      if (py == null && ime.composing.prediction != null && pick.used == raw.length())
        py = ime.composing.prediction.reading.replace('\'', ' ');
    } else if (py == null) py = String.join(" ", ime.fuzzy.split(code));
    if (py == null
        || !py.matches("[a-z]+( [a-z]+)*")
        || !ime.fuzzy.valid.containsAll(Arrays.asList(py.split(" ")))) {
      reset();
      return;
    }
    boolean more = pick.used < raw.length();
    if (continued && previous.length() + pick.word.length() <= 12) {
      String combined = previous + pick.word, joined = spoken + " " + py;
      if (!more) record(combined, joined, partial ? 2 : 1);
      if (more && partial) {
        previous = combined;
        spoken = joined;
        expected += output;
        last = SystemClock.uptimeMillis();
        return;
      }
    }
    previous = pick.word;
    spoken = py;
    expected = output;
    partial = more;
    last = SystemClock.uptimeMillis();
  }
}
