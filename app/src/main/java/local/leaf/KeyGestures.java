// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import android.graphics.drawable.*;
import android.inputmethodservice.*;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;

final class KeyGestures {
  private final Leaf ime;

  KeyGestures(Leaf ime) {
    this.ime = ime;
  }

  final Actions.Shift shift = new Actions.Shift();
  final Actions.Undo undo = new Actions.Undo();
  int session;
  LinearLayout top, palette;

  void closePalette() {
    options = Collections.emptyList();
    if (palette != null) {
      palette.setVisibility(View.GONE);
      palette.removeAllViews();
      top.setVisibility(View.VISIBLE);
    }
  }

  void literal(String value) {
    closePalette();
    if (!ime.composing.edit.raw.isEmpty()) {
      if (ime.composing.choices.isEmpty()
          || ime.composing.choices.get(0).used != ime.composing.edit.raw.length()) {
        Toast.makeText(ime, "请先选词或清空拼音", Toast.LENGTH_SHORT).show();
        return;
      }
      ime.composing.select(ime.composing.choices.get(0));
    }
    ime.symbol(value);
  }

  int paletteWidth() {
    return ime.board.getWidth() - ime.dp(8);
  }

  List<String> options = Collections.emptyList();
  int initial;

  void showPalette(int num) {
    List<String> items = new ArrayList<>();
    for (char c : Actions.variants(num).toCharArray()) items.add(String.valueOf(c));
    startSlide(items, items.size() / 2);
  }

  void startSlide(List<String> items, int selected) {
    closePalette();
    options = items;
    initial = selected;
    for (String s : options) {
      TextView t = ime.surfaceUi.label(s, 20, ime.ink);
      LinearLayout.LayoutParams lp =
          new LinearLayout.LayoutParams(
              Math.min(
                  ime.dp(items.size() == 6 ? 40 : 32), paletteWidth() / items.size() - ime.dp(4)),
              -1);
      lp.setMargins(ime.dp(2), ime.dp(1), ime.dp(2), ime.dp(1));
      palette.addView(t, lp);
    }
    top.setVisibility(View.GONE);
    palette.setVisibility(View.VISIBLE);
    highlight(0);
  }

  int highlight(float delta) {
    if (options.isEmpty()) return -1;
    int hit = Symbols.slide(initial, options.size(), delta, ime.dp(23));
    for (int i = 0; i < palette.getChildCount(); i++) {
      TextView t = (TextView) palette.getChildAt(i);
      boolean on = i == hit;
      t.setBackground(ime.surfaceUi.shape(on ? ime.accent : ime.tint, 32));
      t.setTextColor(on ? ime.surface : ime.ink);
    }
    return hit;
  }

  void symbolTouch(TextView key) {
    key.setOnTouchListener(
        new View.OnTouchListener() {
          float x, y;
          Drag drag;
          int started, epoch, threshold, step;
          boolean enabled;

          public boolean onTouch(View view, MotionEvent e) {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) {
              started = session;
              epoch = ime.multiEpoch;
              x = e.getRawX();
              y = e.getRawY();
              drag = new Drag(false, !ime.composing.edit.raw.isEmpty());
              enabled =
                  drag.composing
                      ? ime.preference("preCursor", false)
                      : ime.preference("cursor", true);
              drag.delay = ime.prefs().getInt("swipeDelay", 65);
              drag.slope = ime.prefs().getInt("swipeSlope", 18) / 10f;
              threshold = ime.dp(ime.prefs().getInt("distance", 44));
              step = ime.dp(ime.prefs().getInt("stepDp", 15));
              return true;
            }
            if (drag == null || started != session || a == MotionEvent.ACTION_CANCEL) {
              drag = null;
              return true;
            }
            float dx = e.getRawX() - x, dy = e.getRawY() - y;
            if (enabled && Math.abs(dx) > ime.dp(8) && Math.abs(dx) > Math.abs(dy) * drag.slope)
              view.getParent().requestDisallowInterceptTouchEvent(true);
            int count =
                drag.updateIfEnabled(
                    enabled,
                    dx,
                    dy,
                    e.getEventTime() - e.getDownTime(),
                    epoch != ime.multiEpoch,
                    threshold,
                    step);
            if (count != 0) ime.move(count);
            if (a == MotionEvent.ACTION_UP) {
              if (!drag.active && Math.hypot(dx, dy) < ime.dp(18)) view.performClick();
              drag = null;
            }
            return true;
          }
        });
  }

  void skinTouch(TextView b, String base) {
    b.setOnTouchListener(
        new View.OnTouchListener() {
          float x, y;
          boolean held, cancel;
          final Runnable open =
              () -> {
                if (cancel || !b.isShown() || !b.isAttachedToWindow()) return;
                held = true;
                b.getParent().requestDisallowInterceptTouchEvent(true);
                ArrayList<String> list = new ArrayList<>();
                for (int i = 0; i < 5; i++)
                  list.add(base + new String(Character.toChars(0x1f3fb + i)));
                list.add(2, base);
                startSlide(list, 2);
                b.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
              };

          public boolean onTouch(View v, MotionEvent e) {
            int a = e.getActionMasked();
            if (a == 0) {
              x = e.getRawX();
              y = e.getRawY();
              held = cancel = false;
              ime.main.postDelayed(open, ime.prefs().getInt("emojiHold", 420));
              return true;
            }
            float dx = e.getRawX() - x;
            if (!held && Math.hypot(dx, e.getRawY() - y) > ime.dp(13)) {
              cancel = true;
              ime.main.removeCallbacks(open);
            }
            if (a == 1 || a == 3) {
              ime.main.removeCallbacks(open);
              if (held) {
                int hit = highlight(dx);
                if (a == 1 && hit >= 0) ime.composing.commit(options.get(hit));
                closePalette();
              } else if (!cancel && a == 1) v.performClick();
              cancel = true;
            } else if (held) highlight(dx);
            return true;
          }
        });
  }

  void scrub(int count) {
    InputConnection c = ime.getCurrentInputConnection();
    if (c == null) return;
    EditorInfo info = ime.getCurrentInputEditorInfo();
    int type = info == null ? 0 : info.inputType;
    int variation = type & InputType.TYPE_MASK_VARIATION;
    boolean secret =
        (type & 15) == 2
            ? variation == 16
            : variation == 128 || variation == 144 || variation == 224;
    if (secret) {
      for (int i = 0; i < -count; i++) ime.sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
      return;
    }
    undo.slide(
        count,
        new Actions.Editor() {
          public String remove() {
            CharSequence selected = c.getSelectedText(0);
            if (selected != null && selected.length() > 0) {
              String text = selected.toString();
              return c.commitText("", 1) ? text : null;
            }
            CharSequence before = c.getTextBeforeCursor(2, 0);
            if (before == null || before.length() == 0) return null;
            int end = before.length();
            int cp = Character.codePointBefore(before, end);
            if (cp >= 0xd800 && cp <= 0xdfff) return null;
            String text = new String(Character.toChars(cp));
            return c.deleteSurroundingTextInCodePoints(1, 0)
                    || c.deleteSurroundingText(text.length(), 0)
                ? text
                : null;
          }

          public boolean put(String value) {
            return c.commitText(value, 1);
          }
        });
  }
}
