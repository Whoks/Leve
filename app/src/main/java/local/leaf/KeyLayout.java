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

final class KeyLayout {
  private final Leaf ime;

  KeyLayout(Leaf ime) {
    this.ime = ime;
  }

  TextView enterLabel;
  boolean nine = true, numbers;
  final String[] grid = {"分词", "ABC", "DEF", "GHI", "JKL", "MNO", "PQRS", "TUV", "WXYZ"};

  boolean t9() {
    return !ime.hand.active() && nine && !ime.english && !ime.symbols && !numbers;
  }

  int digit(String s) {
    return t9() ? Arrays.asList(grid).indexOf(s) + 1 : 0;
  }

  int rowHeight() {
    return ime.dp(
        (ime.getResources().getConfiguration().orientation == 2 ? 40 : 55)
            * ime.prefs().getInt("height", 100)
            / 100f);
  }

  void layout() {
    ime.toolsPanel.closeExtra();
    ime.keys.removeAllViews();
    ime.candidates.side = null;
    ime.candidates.rail = null;
    if (ime.hand.active()) {
      ime.hand.reset();
      ime.hand.layout();
      return;
    }
    if (t9() || numbers) {
      LinearLayout panel = ime.surfaceUi.line(),
          punct = ime.surfaceUi.line(),
          core = ime.surfaceUi.line();
      ime.keys.addView(panel, -1, rowHeight() * 3);
      ime.candidates.side = punct;
      ime.candidates.rail = new ScrollView(ime);
      ime.candidates.rail.setVerticalScrollBarEnabled(false);
      ime.candidates.rail.addView(ime.candidates.side, -1, -2);
      panel.addView(ime.candidates.rail, new LinearLayout.LayoutParams(0, -1, 1));
      panel.addView(core, new LinearLayout.LayoutParams(0, -1, 4.9f));
      punct.setOrientation(LinearLayout.VERTICAL);
      core.setOrientation(LinearLayout.VERTICAL);
      for (int i = 0; i < 3; i++) {
        LinearLayout r = ime.surfaceUi.line();
        core.addView(r, -1, rowHeight());
        for (int j = 0; j < 3; j++) {
          int n = i * 3 + j;
          add(r, numbers ? String.valueOf(n + 1) : grid[n], 1.3f);
        }
        add(r, new String[] {"⌫", "重输", "0"}[i], 1);
      }
    } else {
      String[] rows =
          ime.symbols
              ? (ime.toolsPanel.asciiPunct()
                  ? new String[] {"@#$%&*+-=/", "()[]<>\"'~", "!?:;,._"}
                  : new String[] {"@#￥%&*+-=/", "（）［］《》“”~", "！？：；、…_"})
              : new String[] {"qwertyuiop", "asdfghjkl", "zxcvbnm"};
      for (int i = 0; i < 3; i++) {
        LinearLayout r = ime.surfaceUi.line();
        ime.keys.addView(r, -1, rowHeight());
        if (i == 1) r.setWeightSum(10);
        if (i == 2) add(r, ime.symbols ? "更多" : "⇧", 1.5f);
        for (char c : rows[i].toCharArray())
          add(r, String.valueOf(ime.gestures.shift.upper ? Character.toUpperCase(c) : c), 1);
        if (i == 2) add(r, "⌫", 1.5f);
      }
    }
    LinearLayout bottom = ime.surfaceUi.line();
    ime.keys.addView(bottom, -1, rowHeight());
    boolean wide = t9() || numbers;
    add(bottom, ime.symbols ? "返回" : "符", 1.4f);
    add(bottom, numbers ? "返回" : "123", 1.3f);
    if (!wide) add(bottom, ime.toolsPanel.asciiPunct() ? "," : "，", .85f);
    add(bottom, ime.english ? "English" : "空格", wide ? 2.8f : 2.6f);
    if (!wide) add(bottom, ime.toolsPanel.asciiPunct() ? "." : "。", .85f);
    add(bottom, ime.english ? "英/中" : "中/英", 1.3f);
    add(bottom, "换行", 1.4f);
  }

  void mode(String action) {
    ime.learning.reset();
    if (!ime.composing.edit.raw.isEmpty()) {
      android.widget.Toast.makeText(ime, "请先选词或清空拼音", Toast.LENGTH_SHORT).show();
      return;
    }
    if (action.equals("布局")) {
      ime.hand.selected = false;
      nine = !nine;
      ime.english = false;
    }
    if (action.equals("中/英") || action.equals("英/中")) ime.english = !ime.english;
    ime.symbols = action.equals("符");
    numbers = action.equals("123");
    ime.gestures.shift.reset();
    layout();
    ime.composing.refresh();
  }

  Drawable cap(int color, int radius) {
    return new InsetDrawable(
        ime.surfaceUi.shape(color, radius), ime.dp(2), ime.dp(3), ime.dp(2), ime.dp(3));
  }

  void add(LinearLayout row, String s, float weight) {
    int num = digit(s);
    boolean space = s.equals("空格") || s.equals("English"), letter = s.matches("[a-zA-Z]");
    boolean enter = s.equals("换行"), del = s.equals("⌫");
    boolean normal =
        letter
            || num != 0
            || space
            || numbers && s.matches("[1-9]")
            || weight < 1.1f && !del && !s.equals("重输");
    int color = enter ? ime.accent : normal ? ime.key : ime.tint;
    String chars = "qwertyuiopasdfghjklzxcvbnm";
    int index = letter ? chars.indexOf(s.toLowerCase(Locale.ROOT)) : -1;
    String hint =
        num > 0
            ? String.valueOf(num)
            : index < 0
                ? ""
                : String.valueOf(
                    (ime.toolsPanel.asciiPunct()
                            ? "1234567890~!@#%\"'*?()-_:;/"
                            : "1234567890~!@#%“”*?()-_:;/")
                        .charAt(index));
    String display = letter && !ime.english ? s.toUpperCase(Locale.ROOT) : s;
    TextView t =
        ime.surfaceUi.label(
            display,
            space || s.length() > 1 ? num > 1 ? 18 : 15 : 21,
            enter ? ime.surface : ime.ink);
    if (enter) enterLabel = t;
    FrameLayout tile = new FrameLayout(ime);
    tile.addView(t, -1, -1);
    if (!hint.isEmpty()) {
      TextView h = ime.surfaceUi.label(hint, 10, ime.ink);
      h.setAlpha(.58f);
      h.setPadding(0, 0, ime.dp(num > 0 ? 6 : 0), 0);
      tile.addView(
          h,
          new FrameLayout.LayoutParams(
              -2, -2, Gravity.TOP | (num > 0 ? Gravity.END : Gravity.CENTER_HORIZONTAL)));
      if (num == 0) t.setPadding(0, ime.dp(8), 0, 0);
    }
    if (s.equals("⇧") && ime.gestures.shift.locked) {
      t.setVisibility(View.GONE);
      ImageView lock = new ImageView(ime);
      lock.setImageResource(R.drawable.ic_shift_lock);
      lock.setColorFilter(ime.accent);
      tile.addView(lock, new FrameLayout.LayoutParams(ime.dp(28), ime.dp(28), 17));
    }
    if (s.equals("⇧") && ime.gestures.shift.upper) {
      t.setTextColor(ime.accent);
      t.setTypeface(null, android.graphics.Typeface.BOLD);
    }
    int radius = normal ? 12 : 18;
    tile.setBackground(cap(color, radius));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, weight);
    row.setMotionEventSplittingEnabled(true);
    row.addView(tile, lp);
    tile.setContentDescription(display);
    tile.setOnClickListener(v -> ime.composing.tap(s));
    tile.setOnTouchListener(
        new View.OnTouchListener() {
          int epoch, threshold, started, step;
          boolean swipeAllowed, held, up;
          float x, y, anchor, latest;
          long start;
          Drag drag;
          int edge;
          long edgeStart;
          final Runnable repeat =
              new Runnable() {
                public void run() {
                  if (edge == 0
                      || drag == null
                      || !drag.active
                      || drag.composing
                      || started != ime.gestures.session
                      || epoch != ime.multiEpoch
                      || !tile.isShown()
                      || !tile.isAttachedToWindow()
                      || !ime.composing.edit.raw.isEmpty()
                      || !ime.preference("edgeRepeat", true)
                      || !ime.preference("swipeDelete", true)
                      || ime.clipStore.privateField()) return;
                  int previous = ime.gestures.undo.size();
                  ime.gestures.scrub(edge);
                  if (previous == ime.gestures.undo.size()) return;
                  ime.main.postDelayed(
                      this, Math.max(34, 85 - (SystemClock.uptimeMillis() - edgeStart) / 25));
                }
              };

          void setEdge(int next) {
            if (edge == next) return;
            ime.main.removeCallbacks(repeat);
            edge = next;
            if (edge != 0) {
              edgeStart = SystemClock.uptimeMillis();
              ime.main.postDelayed(repeat, 350);
            }
          }

          final Runnable hold =
              () -> {
                if (drag != null
                    && !drag.active
                    && !up
                    && started == ime.gestures.session
                    && epoch == ime.multiEpoch
                    && tile.isShown()) {
                  anchor = latest;
                  held = true;
                  if (enter) {
                    if (ime.composing.edit.raw.isEmpty() && ime.sendKey())
                      ime.composing.commit("\n");
                  } else if (letter)
                    ime.gestures.startSlide(
                        Arrays.asList(s.toUpperCase(Locale.ROOT), hint, s.toLowerCase(Locale.ROOT)),
                        1);
                  else ime.gestures.showPalette(num);
                  tile.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                }
              };

          public boolean onTouch(View v, MotionEvent e) {
            int action = e.getActionMasked();
            if (action == 0) {
              ime.gestures.closePalette();
              held = up = false;
              started = ime.gestures.session;
              epoch = ime.multiEpoch;
              latest = x = e.getX();
              y = e.getY();
              start = e.getEventTime();
              drag = new Drag(del, !ime.composing.edit.raw.isEmpty());
              String k =
                  del ? (drag.composing ? "clear." : "delete.") : (drag.composing ? "pre." : "");
              threshold = ime.dp(ime.prefs().getInt(k + "distance", 44));
              drag.delay = ime.prefs().getInt(k + "swipeDelay", 65);
              drag.slope = ime.prefs().getInt(k + "swipeSlope", 18) / 10f;
              step = ime.dp(ime.prefs().getInt(k + "stepDp", 15));
              if (del) ime.gestures.undo.clear();
              if (letter
                  || num != 0
                  || (enter && ime.composing.edit.raw.isEmpty() && ime.sendKey()))
                ime.main.postDelayed(hold, ime.prefs().getInt(enter ? "enterHold" : "holdMs", 420));
              swipeAllowed =
                  del
                      ? !ime.hand.writing() && ime.preference("swipeDelete", true)
                      : drag.composing
                          ? ime.preference("preCursor", false)
                          : ime.preference("cursor", true);
              tile.setBackground(cap(normal ? ime.tint : ime.key, radius));
              return true;
            }
            if (drag == null) return true;
            if (started != ime.gestures.session) action = MotionEvent.ACTION_CANCEL;
            long elapsed = e.getEventTime() - start;
            latest = e.getX();
            float dx = e.getX() - x, dy = e.getY() - y;
            boolean multi = epoch != ime.multiEpoch || e.getPointerCount() > 1;
            if (Math.hypot(dx, dy) > ime.dp(12) || multi) ime.main.removeCallbacks(hold);
            if (action == 2 || action == 1) {
              if (held) {
                int hit = enter ? -1 : ime.gestures.highlight(e.getX() - anchor);
                if (action == 1 && hit >= 0) ime.gestures.literal(ime.gestures.options.get(hit));
              } else if ((letter || num != 0)
                  && !drag.active
                  && !multi
                  && Actions.numberSwipe(
                      dx,
                      dy,
                      elapsed,
                      ime.dp(ime.prefs().getInt("upDp", 44)),
                      ime.prefs().getInt("upMs", 105),
                      ime.prefs().getInt("upSlope", 19) / 10f)) {
                up = true;
              } else if (!up
                  && (letter || num != 0 || del || space || (ime.symbols && s.length() == 1))) {
                int count =
                    drag.updateIfEnabled(swipeAllowed, dx, dy, elapsed, multi, threshold, step);
                if (count != 0 && swipeAllowed) {
                  if (!del) ime.move(count);
                  else if (drag.composing) {
                    ime.composing.edit.clear();
                    ime.composing.refresh();
                  } else if (ime.composing.edit.raw.isEmpty()) ime.gestures.scrub(count);
                }
              }
            }
            if (del) {
              int next = 0;
              if (action == MotionEvent.ACTION_MOVE
                  && drag.active
                  && !drag.composing
                  && swipeAllowed
                  && !multi
                  && ime.preference("edgeRepeat", true)) {
                int[] origin = new int[2];
                ime.board.getLocationOnScreen(origin);
                float pos = e.getRawX() - origin[0], vertical = e.getRawY() - origin[1];
                if (vertical >= 0 && vertical <= ime.board.getHeight())
                  next = pos <= ime.dp(18) ? -1 : pos >= ime.board.getWidth() - ime.dp(18) ? 1 : 0;
              }
              setEdge(next);
            }
            if (action == 1 || action == 3) {
              ime.main.removeCallbacks(hold);
              if (del) {
                if (action == 1 && drag.active && !drag.composing && swipeAllowed)
                  ime.deletion.record(
                      ime.gestures.undo.size() > 12 ? "" : ime.gestures.undo.remaining(), false);
                ime.gestures.undo.clear();
              }
              tile.setBackground(cap(color, radius));
              if (action == 3 && held) ime.gestures.closePalette();
              if (action == 1 && !drag.active && !held) {
                if (up) ime.gestures.literal(hint);
                else v.performClick();
              }
              drag = null;
            }
            return true;
          }
        });
  }
}
