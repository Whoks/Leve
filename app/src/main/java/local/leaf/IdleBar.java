// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import android.content.SharedPreferences;
import android.text.TextUtils;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import java.time.ZonedDateTime;
import java.util.*;

final class IdleBar {
  final Leaf ime;

  IdleBar(Leaf ime) {
    this.ime = ime;
  }

  IdleTemplate program;
  IdleState state;
  boolean visible, dirty, drawn;
  private final Runnable tick = this::display;
  private final Runnable write = this::flush;
  private final Random random = new Random();

  private SharedPreferences storage() {
    return ime.getSharedPreferences("idleState", 0);
  }

  void reload(boolean reset) {
    pause();
    ime.main.removeCallbacks(write);
    if (reset) {
      dirty = false;
      storage().edit().clear().apply();
    } else flush();
    program = null;
    state = null;
    String source = ime.prefs().getString("idleSource", "");
    if (ime.preference("idleEnabled", false) && !source.trim().isEmpty()) {
      try {
        program = new IdleTemplate(source);
      } catch (IllegalArgumentException ignored) {
        return;
      }
      state = new IdleState();
      SharedPreferences p = storage();
      state.day = p.getLong("day", Long.MIN_VALUE);
      state.monday = p.getLong("monday", Long.MIN_VALUE);
      for (String k : new String[] {"today", "week", "total"})
        state.frame.values.put(k, p.getLong(k, 0));
      for (String k : program.variables) state.frame.values.put(k, p.getLong("var." + k, 0));
      state.frame.seed = random.nextLong();
    }
    if (ime.emptyInput()) ime.clipStore.displayClip();
  }

  private boolean allowed() {
    if (!visible || program == null || ime.clipStore.privateField()) return false;
    EditorInfo info = ime.getCurrentInputEditorInfo();
    return info != null && (info.imeOptions & EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) == 0;
  }

  void shown() {
    visible = true;
    event("show", 0);
    if (ime.emptyInput()) ime.clipStore.displayClip();
  }

  void hidden() {
    visible = false;
    pause();
    flush();
  }

  void pause() {
    ime.main.removeCallbacks(tick);
    if (drawn && ime.pre != null) {
      ime.pre.setOnClickListener(null);
      ime.pre.setClickable(false);
      ime.pre.setText("");
    }
    drawn = false;
  }

  void flush() {
    ime.main.removeCallbacks(write);
    if (!dirty || state == null) return;
    SharedPreferences.Editor out =
        storage().edit().clear().putLong("day", state.day).putLong("monday", state.monday);
    for (String k : new String[] {"today", "week", "total"}) out.putLong(k, state.frame.get(k));
    for (String k : program.variables) out.putLong("var." + k, state.frame.get(k));
    out.apply();
    dirty = false;
  }

  private void event(String name, int count) {
    if (!allowed()) return;
    state.advance(ZonedDateTime.now(), count);
    state.frame.seed = random.nextLong();
    program.event(name, state.frame);
    if (!dirty && (count > 0 || program.rules.containsKey(name))) {
      dirty = true;
      ime.main.postDelayed(write, 1500);
    }
  }

  void committed(int count) {
    if (count <= 0 || !allowed()) return;
    event("type", count);
    if (ime.emptyInput()) display();
  }

  static int gravity(int index) {
    return android.view.Gravity.CENTER_VERTICAL
        | (index == 1
            ? android.view.Gravity.CENTER_HORIZONTAL
            : index == 2 ? android.view.Gravity.RIGHT : android.view.Gravity.LEFT);
  }

  void display() {
    if (ime.hand.showing()) return;
    ime.main.removeCallbacks(tick);
    if (!allowed()
        || !ime.emptyInput()
        || (ime.clipStore.snippet != null && ime.preference("clipTip", true))) return;
    state.advance(ZonedDateTime.now(), 0);

    ime.pre.setGravity(gravity(ime.prefs().getInt("idleAlign", 0)));
    ime.pre.setVisibility(View.VISIBLE);
    ime.pre.setEllipsize(TextUtils.TruncateAt.END);
    ime.pre.showTemplate(program, state.frame, false);
    if (!drawn && program.interactive)
      ime.pre.setOnClickListener(
          v -> {
            event("tap", 0);
            display();
          });
    drawn = true;
    if (program.ticking) ime.main.postDelayed(tick, 1000 - System.currentTimeMillis() % 1000);
    else if (program.refs.contains("today") || program.refs.contains("week")) {
      ZonedDateTime now = state.frame.now;
      ime.main.postDelayed(
          tick,
          Math.max(
              1000,
              now.toLocalDate().plusDays(1).atStartOfDay(now.getZone()).toInstant().toEpochMilli()
                  - System.currentTimeMillis()));
    }
  }
}
