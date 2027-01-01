// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import android.content.SharedPreferences;
import android.view.inputmethod.*;
import java.util.*;

final class Suggestions {
  final Leaf ime;
  private static java.lang.ref.WeakReference<Suggestions> live =
      new java.lang.ref.WeakReference<>(null);

  static void sync() {
    Suggestions s = live.get();
    if (s != null) s.flush();
  }

  static void forget(android.content.Context context, String word) {
    Suggestions s = live.get();
    SharedPreferences storage = context.getSharedPreferences("rank", 0);
    PersonalRank rank = s == null ? new PersonalRank() : s.rank;
    if (s == null) rank.load(storage.getString("entries", ""));
    rank.resetWord(word, true);
    storage.edit().putString("entries", rank.save()).apply();
  }

  void persist() {
    dirty = true;
    flush();
  }

  final PersonalRank rank = new PersonalRank();
  volatile EnglishLexicon english;
  String prefix = "";
  boolean dirty;

  Suggestions(Leaf host) {
    ime = host;
  }

  SharedPreferences storage() {
    return ime.getSharedPreferences("rank", 0);
  }

  void init() {
    live = new java.lang.ref.WeakReference<>(this);
    rank.load(storage().getString("entries", ""));
  }

  final Runnable save = this::flush;

  void flush() {
    ime.main.removeCallbacks(save);
    if (dirty) {
      storage().edit().putString("entries", rank.save()).apply();
      dirty = false;
    }
  }

  void clear() {
    dirty = false;
    rank.clearScores();
    ime.main.removeCallbacks(save);
  }

  boolean safe() {
    EditorInfo e = ime.getCurrentInputEditorInfo();
    return e != null
        && !ime.clipStore.privateField()
        && (e.imeOptions & EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) == 0
        && (e.inputType & android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) == 0
        && (e.inputType & 15) == 1
        && (e.inputType & 4080) != 16
        && (e.inputType & 4080) != 32
        && (e.inputType & 4080) != 208;
  }

  boolean learn() {
    return ime.preference("learning", true) && safe();
  }

  void remember(String code, String word) {
    if (!learn()) return;
    rank.select(code, word);
    if (!dirty) {
      dirty = true;
      ime.main.postDelayed(save, 1500);
    }
  }

  void reset() {
    ime.main.removeCallbacks(update);
    prefix = "";
  }

  boolean enabled() {
    return ime.english
        && !ime.layoutUi.numbers
        && !ime.symbols
        && ime.toolsPanel.extra == null
        && ime.emptyInput()
        && ime.preference("englishSuggestions", true)
        && safe();
  }

  void afterEdit() {
    ime.main.removeCallbacks(update);
    if (enabled()) ime.main.postDelayed(update, 32);
  }

  final Runnable update = this::refresh;

  String current() {
    InputConnection conn = ime.getCurrentInputConnection();
    if (conn == null) return "";
    CharSequence selection = conn.getSelectedText(0);
    if (selection != null && selection.length() > 0) return "";
    return EnglishLexicon.prefix(conn.getTextBeforeCursor(32, 0));
  }

  void refresh() {
    if (ime.wordMenu != null) ime.wordMenu.dismiss();
    if (!enabled()) return;
    String typed = current();
    int ticket = ++ime.generation;
    if (typed.isEmpty()) {
      ime.composing.refresh();
      return;
    }
    boolean adapt = learn();
    ime.worker.execute(
        () -> {
          if (ticket != ime.generation || english == null) return;
          List<Engine.Pick> options = english.complete(typed);
          try {
            WordStore.get(ime).english(typed, options);
          } catch (android.database.sqlite.SQLiteException ignored) {
          }
          if (adapt) rank.order("en:" + typed.toLowerCase(Locale.ROOT), options);
          rank.promote("en:" + typed.toLowerCase(Locale.ROOT), options);
          ime.main.post(
              () -> {
                if (ticket != ime.generation || !enabled()) return;
                if (options.isEmpty()) {
                  ime.composing.refresh();
                  return;
                }
                ime.candidates.collapse();
                prefix = typed;
                ime.strip.removeAllViews();
                ime.scroll.scrollTo(0, 0);
                ime.composing.choices = options;
                ime.composing.render(options, ticket);
              });
        });
  }

  void choose(Engine.Pick p) {
    ime.learning.reset();
    if (enabled() && prefix.equals(current()) && p.word.startsWith(prefix)) {
      String suffix = p.word.substring(prefix.length());
      InputConnection c = ime.getCurrentInputConnection();
      if (c != null && c.commitText(suffix, 1)) {
        ime.idle.committed(suffix.length());
        remember("en:" + prefix.toLowerCase(Locale.ROOT), p.word.toLowerCase(Locale.ROOT));
      }
    }
    ime.composing.refresh();
  }
}
