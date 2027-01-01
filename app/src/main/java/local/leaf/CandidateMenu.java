// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import android.view.*;
import android.widget.*;
import java.util.Locale;

final class CandidateMenu implements View.OnTouchListener {
  final Leaf ime;
  final Engine.Pick pick;
  final int ticket;
  final boolean english;
  final String code, word;
  TextView anchor;
  float x, y;
  boolean cancelled;
  final Runnable open = this::show;

  CandidateMenu(Leaf ime, Engine.Pick p, int t) {
    this.ime = ime;
    pick = p;
    ticket = t;
    english = !ime.suggestions.prefix.isEmpty();
    word = english ? p.word.toLowerCase(Locale.ROOT) : p.word;
    code =
        english
            ? "en:" + ime.suggestions.prefix.toLowerCase(Locale.ROOT)
            : (ime.layoutUi.t9() ? "9:" : "26:") + ime.composing.edit.raw;
  }

  void bind(TextView v) {
    anchor = v;
    v.setOnTouchListener(this);
    v.setOnLongClickListener(
        a -> {
          show();
          return true;
        });
  }

  public boolean onTouch(View v, MotionEvent e) {
    int a = e.getActionMasked();
    if (a == MotionEvent.ACTION_DOWN) {
      x = e.getRawX();
      y = e.getRawY();
      cancelled = false;
      ime.main.postDelayed(open, ime.prefs().getInt("candidateHold", 420));
    } else {
      if (a == MotionEvent.ACTION_CANCEL
          || Math.abs(e.getRawX() - x) >= ime.dp(19)
          || Math.abs(e.getRawY() - y) > ime.dp(22)) cancelled = true;
      if (cancelled || a == MotionEvent.ACTION_UP) ime.main.removeCallbacks(open);
      if (!cancelled && a == MotionEvent.ACTION_UP) v.performClick();
    }
    return true;
  }

  void refresh() {
    if (ticket != ime.generation) return;
    if (english) ime.suggestions.refresh();
    else ime.composing.refresh();
  }

  void show() {
    cancelled = true;
    if (ticket != ime.generation || !anchor.isShown() || !anchor.isAttachedToWindow()) return;
    if (ime.wordMenu != null) ime.wordMenu.dismiss();
    anchor.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
    LinearLayout box = ime.surfaceUi.line();
    box.setOrientation(LinearLayout.VERTICAL);
    int gap = ime.dp(5);
    box.setPadding(gap, gap, gap, gap);
    PopupWindow pop = new PopupWindow(box, ime.dp(175), -2, false);
    ime.wordMenu = pop;
    pop.setOnDismissListener(
        () -> {
          if (ime.wordMenu == pop) ime.wordMenu = null;
        });
    pop.setOutsideTouchable(true);
    pop.setBackgroundDrawable(ime.surfaceUi.shape(ime.surface, 18));
    pop.setElevation(ime.dp(10));
    PersonalRank rank = ime.suggestions.rank;
    if (word.length() <= 64 && !word.contains("\n")) {
      add(
          box,
          pop,
          rank.pinned(code, word) ? "取消置顶" : "置顶候选词",
          () -> {
            rank.togglePin(code, word);
            ime.suggestions.persist();
            refresh();
          });
    }
    add(
        box,
        pop,
        "重置此词调频",
        () -> {
          rank.resetWord(word, false);
          ime.suggestions.persist();
          refresh();
        });
    pop.showAsDropDown(anchor, 0, 0, Gravity.START);
    String py = english ? "" : pick.reading;
    if (py == null) return;
    WordStore db = WordStore.get(ime);
    WordStore.io.execute(
        () -> {
          WordStore.Learned record;
          try {
            record = db.learned(word, py);
          } catch (RuntimeException ex) {
            return;
          }
          if (record == null) return;
          ime.main.post(
              () -> {
                if (!pop.isShowing() || ticket != ime.generation) return;
                add(
                    box,
                    pop,
                    "删除学习词",
                    () ->
                        WordStore.io.execute(
                            () -> {
                              try {
                                db.change(record, null, null);
                                ime.main.post(
                                    () -> {
                                      Suggestions.forget(ime, word);
                                      refresh();
                                    });
                              } catch (Exception ex) {
                                ime.main.post(
                                    () ->
                                        Toast.makeText(ime, "删除失败，请重新选择", Toast.LENGTH_SHORT)
                                            .show());
                              }
                            }));
                pop.update();
              });
        });
  }

  void add(LinearLayout box, PopupWindow pop, String name, Runnable action) {
    TextView b =
        ime.toolsPanel.action(
            name,
            () -> {
              pop.dismiss();
              if (ticket == ime.generation) action.run();
            });
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, ime.dp(44));
    lp.setMargins(0, ime.dp(2), 0, ime.dp(2));
    box.addView(b, lp);
  }
}
