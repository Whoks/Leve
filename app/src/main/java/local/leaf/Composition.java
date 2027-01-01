// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import android.graphics.drawable.*;
import android.inputmethodservice.*;
import android.os.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;

final class Composition {
  private final Leaf ime;

  Composition(Leaf ime) {
    this.ime = ime;
  }

  final Edit edit = new Edit();
  List<Engine.Pick> choices = Collections.emptyList();
  final ArrayList<String> locks = new ArrayList<>();
  Nine prediction;

  void refresh() {
    if (ime.wordMenu != null) ime.wordMenu.dismiss();
    ime.suggestions.reset();
    ime.deletion.reset(false);
    ime.toolsPanel.closeExtra();
    ime.gestures.closePalette();
    ime.candidates.collapse();
    if (ime.layoutUi.enterLabel != null)
      ime.layoutUi.enterLabel.setText(!edit.raw.isEmpty() ? "确认" : ime.sendKey() ? "发送" : "换行");
    prediction = null;
    if (edit.raw.isEmpty()) locks.clear();
    ime.candidates.showRaw();
    if (edit.raw.isEmpty()) {
      ime.strip.removeAllViews();
      ime.scroll.scrollTo(0, 0);
    }
    choices = Collections.emptyList();
    int ticket = ++ime.generation;
    String query = edit.raw;
    boolean nineQuery = ime.layoutUi.t9();
    ArrayList<String> fixed = new ArrayList<>(locks);
    ime.candidates.sidebar();
    if (query.isEmpty()) {
      ime.candidates.toolbar(R.drawable.ic_settings, "快捷设置", ime.toolsPanel::quick);
      ime.candidates.toolbar(
          ime.layoutUi.nine ? R.drawable.ic_keyboard : R.drawable.ic_dialpad,
          "键盘布局",
          ime.toolsPanel::layouts);
      ime.candidates.toolbar(
          R.drawable.ic_language,
          "选择系统输入法",
          () ->
              ((InputMethodManager) ime.getSystemService(ime.INPUT_METHOD_SERVICE))
                  .showInputMethodPicker());
      if (ime.preference("arrows", false)) {
        ime.candidates.toolbar(R.drawable.ic_keyboard_arrow_left, "光标左移", () -> ime.move(-1));
        ime.candidates.toolbar(R.drawable.ic_keyboard_arrow_right, "光标右移", () -> ime.move(1));
      } else {
        ime.candidates.toolbar(R.drawable.ic_content_paste, "剪贴板", ime.clipStore::clips);
        ime.candidates.toolbar(
            R.drawable.ic_emoji_emotions, "表情", () -> ime.toolsPanel.pages(true));
      }
      ime.candidates.toolbar(R.drawable.ic_search, "搜索符号与表情", () -> ime.toolsPanel.lookup(false));
      return;
    }
    boolean initials = ime.preference("initials", true);
    int[] modes = new int[Fuzzy.labels.length];
    for (int i = 0; i < modes.length; i++)
      modes[i] = ime.prefs().getInt(Fuzzy.key(i), ime.prefs().getInt("fuzzy" + Fuzzy.legacy[i], 0));
    String shortcuts = ime.prefs().getString("phrases", "");
    boolean learn = ime.suggestions.learn();
    boolean correct = ime.preference("correct", true);
    ime.worker.execute(
        () -> {
          if (ime.engine == null || ticket != ime.generation) return;
          Nine answer = nineQuery ? new Nine(ime.engine, query, fixed) : null;
          List<Engine.Pick> result = nineQuery ? answer.picks : ime.engine.query(query);
          if (!correct) result.removeIf(p -> p.fix);
          if (initials && query.length() == 1) {
            String initial = nineQuery && !fixed.isEmpty() ? fixed.get(0) : query;
            ime.engine.addInitial(result, initial);
            if (nineQuery && fixed.isEmpty() && !result.isEmpty() && query.equals("5"))
              answer.reading = "l";
          }
          ime.fuzzy.append(ime.engine, query, answer, modes, result);
          if (ime.names != null) {
            String spelling = Actions.roman(nineQuery ? answer.reading : query);
            ime.names.suggest(spelling, query.length(), result);
          }
          try {
            WordStore.get(ime).chinese(query, answer, fixed, result);
          } catch (android.database.sqlite.SQLiteException ignored) {
          }
          Engine.Pick original = result.isEmpty() ? null : result.get(0);
          if (learn) {
            ime.suggestions.rank.order((nineQuery ? "9:" : "26:") + query, result);
          }
          Shortcuts.add(shortcuts, query, nineQuery, result);
          ime.suggestions.rank.promote((nineQuery ? "9:" : "26:") + query, result);
          if (nineQuery
              && !result.isEmpty()
              && result.get(0) != original
              && result.get(0).reading == null
              && fixed.isEmpty()
              && result.get(0).used == query.length()) {
            String[] row = ime.engine.find(query);
            if (row != null)
              for (int i = 2; i < row.length; i++)
                if (row[i].endsWith(":" + result.get(0).word)) {
                  answer.reading = row[i].substring(0, row[i].indexOf(':')).replace((char) 39, ' ');
                  break;
                }
          }
          if (nineQuery
              && !result.isEmpty()
              && result.get(0).reading != null
              && result.get(0).used == query.length()) answer.reading = result.get(0).reading;
          ime.main.post(
              () -> {
                if (ticket != ime.generation) return;
                if (answer != null) {
                  prediction = answer;
                  ime.candidates.showRaw();
                  ime.candidates.sidebar();
                }
                choices = result;
                if (waitingRoman == ticket) {
                  roman();
                  return;
                }
                if (ime.pendingSpace == ticket && !choices.isEmpty()) {
                  select(choices.get(0));
                  return;
                }
                render(result, ticket);
              });
        });
  }

  void render(List<Engine.Pick> result, int ticket) {
    ime.strip.removeAllViews();
    ime.scroll.scrollTo(0, 0);
    for (Engine.Pick pick : result.subList(0, Math.min(96, result.size()))) {
      TextView option = ime.candidates.candidate(pick, ticket);
      ime.strip.addView(option, -2, ime.dp(46));
    }
  }

  int waitingRoman = -1;

  void roman() {
    if (ime.layoutUi.t9() && prediction == null) {
      waitingRoman = ime.generation;
      return;
    }
    String text = ime.layoutUi.t9() ? prediction.reading : edit.raw;
    commit(Actions.roman(text));
    edit.clear();
    refresh();
  }

  boolean commit(String s) {
    InputConnection c = ime.getCurrentInputConnection();
    if (c != null && c.commitText(s, 1)) {
      ime.idle.committed(s.codePointCount(0, s.length()));
      if (ime.english) {
        if (s.length() == 1 && s.matches("[a-zA-Z']")) ime.suggestions.afterEdit();
        else if (!ime.suggestions.prefix.isEmpty()) refresh();
        else ime.suggestions.reset();
      }
      return true;
    }
    return false;
  }

  void select(Engine.Pick p) {
    if (ime.hand.writing()) {
      ime.hand.choose(p);
      return;
    }
    if (!ime.suggestions.prefix.isEmpty()) {
      ime.suggestions.choose(p);
      return;
    }
    boolean continued = ime.learning.continuing();
    String output = p.literal ? p.word : ime.output(p.word);
    boolean success = p.literal ? commit(output) : ime.symbol(output);
    if (!success) return;
    ime.learning.chosen(p, continued, output);
    if (!edit.raw.isEmpty() && !p.literal && p.used > 0)
      ime.suggestions.remember((ime.layoutUi.t9() ? "9:" : "26:") + edit.raw, p.word);
    Actions.consumeLocks(locks, edit.raw, p.used);

    edit.consume(p.used);
    if (edit.raw.startsWith("'")) edit.consume(1);
    refresh();
  }

  void tap(String s) {
    if (ime.english && !s.equals("⇧")) ime.learning.englishKey(s);
    if (!ime.english
        && (s.equals("⌫")
            || s.equals("重输")
            || s.equals("换行")
            || s.equals("中/英")
            || s.equals("123")
            || s.equals("符")
            || s.equals("空格") && edit.raw.isEmpty())) ime.learning.reset();
    if (ime.hand.key(s)) return;
    if (!s.equals("⌫")) ime.deletion.reset(true);
    int n = ime.layoutUi.digit(s);
    if (n > 0) {
      if (n == 1 && (edit.at == 0 || edit.raw.charAt(edit.at - 1) == (char) 39)) return;
      if (edit.at < edit.raw.length()) locks.clear();
      if (edit.raw.length() < 64) {
        edit.insert(n == 1 ? "'" : String.valueOf(n));
        refresh();
      }
      return;
    }
    switch (s) {
      case "⌫":
        if (Actions.unlock(locks)) {
          refresh();
          return;
        }
        if (edit.back(false)) refresh();
        else {
          ime.deletion.tap();
          if (ime.english) ime.suggestions.afterEdit();
        }
        return;
      case "⇧":
        ime.gestures.shift.tap(SystemClock.uptimeMillis(), true);
        ime.layoutUi.layout();
        return;
      case "中/英":
      case "英/中":
      case "符":
      case "123":
      case "返回":
        ime.layoutUi.mode(s);
        return;
      case "更多":
        ime.toolsPanel.pages(false);
        return;
      case "重输":
        edit.clear();
        refresh();
        return;
      case "空格":
      case "English":
        if (edit.raw.isEmpty()) commit(" ");
        else if (!choices.isEmpty()) select(choices.get(0));
        else ime.pendingSpace = ime.generation;
        return;
      case "换行":
        if (ime.english) refresh();
        if (!edit.raw.isEmpty()) roman();
        else if (!ime.sendDefaultEditorAction(true)) ime.sendDownUpKeyEvents(66);
        return;
    }
    if (!ime.english
        && !ime.layoutUi.numbers
        && !ime.symbols
        && !ime.gestures.shift.upper
        && s.matches("[a-z]")) {
      if (edit.raw.length() < 64) {
        edit.insert(s);
        refresh();
      }
    } else {
      if (!edit.raw.isEmpty()) {
        if (choices.isEmpty() || choices.get(0).used != edit.raw.length()) return;
        select(choices.get(0));
      }
      ime.symbol(s);
      if (ime.gestures.shift.upper && !ime.gestures.shift.locked) {
        ime.gestures.shift.reset();
        ime.layoutUi.layout();
      }
    }
  }
}
