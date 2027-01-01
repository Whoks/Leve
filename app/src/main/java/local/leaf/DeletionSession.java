// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.inputmethod.InputConnection;
import java.util.List;

final class DeletionSession {
  private final Leaf ime;
  private String deleted = "";
  private long last;
  private volatile int serial;
  boolean displayed;
  private final Runnable expire = () -> reset(true);
  private final Runnable lookup = this::lookup;

  DeletionSession(Leaf host) {
    ime = host;
  }

  void reset(boolean restoreToolbar) {
    serial++;
    deleted = "";
    last = 0;
    ime.main.removeCallbacks(expire);
    ime.main.removeCallbacks(lookup);
    boolean restore = displayed && restoreToolbar;
    displayed = false;
    if (restore && ime.emptyInput()) ime.composing.refresh();
  }

  boolean enabled() {
    return ime.preference("reselect", true)
        && !ime.clipStore.privateField()
        && !ime.hand.writing()
        && !ime.english
        && !ime.symbols
        && !ime.layoutUi.numbers
        && ime.emptyInput();
  }

  void tap() {
    InputConnection c = ime.getCurrentInputConnection();
    if (c != null && enabled()) {
      CharSequence selection = c.getSelectedText(0);
      boolean selected = selection != null && selection.length() > 0;
      CharSequence before = selected ? selection : c.getTextBeforeCursor(2, 0);
      if (before != null && before.length() > 0 && before.length() <= 12) {
        String value = before.toString();
        if (!selected) value = value.substring(value.offsetByCodePoints(value.length(), -1));
        if (Reselect.eligible(value)
            && (selected ? c.commitText("", 1) : c.deleteSurroundingTextInCodePoints(1, 0))) {
          record(value, !selected);
          return;
        }
      }
    }
    reset(true);
    ime.sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
  }

  void record(String s, boolean chain) {
    if (!enabled() || !Reselect.eligible(s)) {
      reset(true);
      return;
    }
    long now = SystemClock.uptimeMillis();
    String next = chain && now - last < 850 ? s + deleted : s;
    reset(true);
    deleted = next.length() > 12 ? s : next;
    last = now;
    ime.main.postDelayed(lookup, 120);
    int half = ime.prefs().getInt("reselectHalf", 13);
    if (half <= 360) ime.main.postDelayed(expire, half * 500L);
  }

  private void lookup() {
    if (!enabled()) return;
    int id = serial, version = ime.generation;
    String word = deleted;
    boolean nine = ime.layoutUi.t9();
    ime.worker.execute(
        () -> {
          if (serial != id || ime.engine == null) return;
          List<Engine.Pick> picks = Reselect.find(ime.engine, word, nine);
          ime.main.post(
              () -> {
                if (serial != id
                    || version != ime.generation
                    || !enabled()
                    || ime.toolsPanel.extra != null) return;
                displayed = true;
                ime.composing.choices = picks;
                ime.strip.removeAllViews();
                ime.scroll.scrollTo(0, 0);
                ime.composing.render(picks, version);
              });
        });
  }
}
