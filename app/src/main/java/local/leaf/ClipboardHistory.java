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

final class ClipboardHistory {
  private final Leaf ime;

  ClipboardHistory(Leaf ime) {
    this.ime = ime;
  }

  final ArrayList<String> history = new ArrayList<>();
  android.content.ClipboardManager clipboard;
  boolean listening;
  final android.content.ClipboardManager.OnPrimaryClipChangedListener watcher =
      () -> {
        capture(true);
        afterSelection();
      };
  TextView close;

  void hideClose() {
    if (close != null) close.setVisibility(View.GONE);
  }

  private static String fingerprint(String s) {
    try {
      return android.util.Base64.encodeToString(
          java.security.MessageDigest.getInstance("SHA-256")
              .digest(s.getBytes(java.nio.charset.StandardCharsets.UTF_8)),
          android.util.Base64.NO_WRAP);
    } catch (java.security.NoSuchAlgorithmException e) {
      throw new AssertionError(e);
    }
  }

  void dismiss() {
    if (snippet != null)
      ime.prefs().edit().putString("dismissedClip", fingerprint(snippet)).apply();
    ime.main.removeCallbacks(expire);
    expireNow();
  }

  String snippet;
  long lastClip;
  final Runnable expire = this::expireNow;

  private void expireNow() {
    snippet = null;
    if (ime.emptyInput()) displayClip();
  }

  boolean privateField() {
    EditorInfo info = ime.getCurrentInputEditorInfo();
    if (info == null) return true;
    int v = info.inputType & 4080;
    return (info.inputType & 15) == 2 ? v == 16 : v == 128 || v == 144 || v == 224;
  }

  long since;

  void reschedule() {
    ime.main.removeCallbacks(expire);
    if (snippet == null) return;
    int seconds = ime.prefs().getInt("tipSecs", 45);
    if (seconds > 180) return;
    long left = seconds * 1000L - (System.currentTimeMillis() - since);
    if (left <= 0) expire.run();
    else ime.main.postDelayed(expire, left);
  }

  void displayClip() {
    if (ime.hand.showing()) {
      hideClose();
      return;
    }
    ime.pre.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
    ime.idle.pause();
    ime.pre.setOnClickListener(null);
    ime.pre.setClickable(false);
    ime.pre.setCompoundDrawables(null, null, null, null);
    ime.pre.setEllipsize(null);
    ime.pre.scrollTo(0, 0);
    if (snippet == null || privateField() || !ime.preference("clipTip", true)) {
      hideClose();
      ime.pre.setText("");
      ime.pre.setVisibility(View.INVISIBLE);
      ime.idle.display();
      return;
    }
    ime.pre.setVisibility(View.VISIBLE);
    close.setVisibility(View.VISIBLE);
    Drawable icon = ime.getDrawable(R.drawable.ic_content_paste).mutate();
    icon.setTint(ime.accent);
    icon.setBounds(0, 0, ime.dp(17), ime.dp(17));
    ime.pre.setCompoundDrawables(icon, null, null, null);
    ime.pre.setCompoundDrawablePadding(ime.dp(6));
    ime.pre.setEllipsize(android.text.TextUtils.TruncateAt.END);
    ime.pre.setText(snippet.replace('\n', ' '));
    ime.pre.setOnClickListener(
        v -> {
          if (snippet != null && ime.composing.edit.raw.isEmpty() && !privateField()) {
            ime.composing.commit(snippet);
            expire.run();
          }
        });
  }

  String lastText = "";
  final Runnable retry = () -> capture(false, true);

  void afterSelection() {
    if (!listening) return;
    ime.main.removeCallbacks(retry);
    ime.main.postDelayed(retry, 180);
  }

  void trim() {
    int max = ime.prefs().getInt("historyCount", 20);
    while (history.size() > max) history.remove(history.size() - 1);
  }

  void capture(boolean event) {
    capture(event, false);
  }

  void capture(boolean event, boolean retrying) {
    if (!listening || !ime.preference("history", true) || privateField()) return;
    try {
      android.content.ClipData clip = clipboard.getPrimaryClip();
      if (clip == null || clip.getItemCount() == 0) {
        expire.run();
        return;
      }
      android.os.PersistableBundle meta = clip.getDescription().getExtras();
      if (meta != null && meta.getBoolean("android.content.extra.IS_SENSITIVE", false)) {
        expire.run();
        return;
      }
      CharSequence cs = clip.getItemAt(0).getText();
      if (cs == null || cs.length() == 0 || cs.length() > 10000) {
        expire.run();
        return;
      }
      String text = cs.toString();
      long timestamp = clip.getDescription().getTimestamp();
      if (!event && timestamp == lastClip && text.equals(lastText)) {
        if (ime.emptyInput()) displayClip();
        return;
      }
      long limit = 1000L * ime.prefs().getInt("tipSecs", 45);
      long age =
          event || (retrying && timestamp == 0)
              ? 0
              : Math.max(0, System.currentTimeMillis() - timestamp);
      lastClip = timestamp;
      lastText = text;
      ime.main.removeCallbacks(expire);
      String muted = ime.prefs().getString("dismissedClip", "");
      boolean blocked = !muted.isEmpty() && muted.equals(fingerprint(text));
      if (!blocked && !muted.isEmpty()) ime.prefs().edit().remove("dismissedClip").apply();
      if (!blocked && (limit > 180000L || age < limit) && ime.preference("clipTip", true)) {
        snippet = text;
        since = System.currentTimeMillis() - age;
        reschedule();
        if (ime.emptyInput()) displayClip();
      } else expire.run();
      history.remove(text);
      history.add(0, text);
      trim();
    } catch (SecurityException ignored) {
      expire.run();
    }
  }

  void watch(boolean enabled) {
    if (clipboard == null) clipboard = ime.getSystemService(android.content.ClipboardManager.class);
    if (!ime.preference("history", true)) {
      history.clear();
      lastText = "";
      enabled = false;
    }
    if (listening == enabled) return;
    listening = enabled;
    if (enabled) {
      clipboard.addPrimaryClipChangedListener(watcher);
      capture(false);
    } else {
      ime.main.removeCallbacks(retry);
      clipboard.removePrimaryClipChangedListener(watcher);
    }
  }

  void clips() {
    LinearLayout list = ime.toolsPanel.column(ime.toolsPanel.page("剪贴板"), 0);
    if (!ime.preference("history", true)) {
      ime.toolsPanel.headerBar.getChildAt(2).setVisibility(View.INVISIBLE);
      ime.toolsPanel.entry(list, "前往设置启用剪贴板历史", () -> ime.toolsPanel.settings(false));
      return;
    }
    ime.toolsPanel.headerButton(
        "清空",
        () ->
            ime.toolsPanel.headerButton(
                "确认",
                () -> {
                  history.clear();
                  lastText = "";
                  expire.run();
                  clips();
                }));
    if (history.isEmpty()) list.addView(ime.surfaceUi.label("暂无历史记录", 15, ime.ink), -1, ime.dp(44));
    for (String text : history)
      ime.toolsPanel.entry(
          list,
          text,
          () -> {
            ime.composing.commit(text);
            ime.toolsPanel.closeExtra();
          });
  }
}
