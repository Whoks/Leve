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

final class CandidateBar {
  private final Leaf ime;

  CandidateBar(Leaf ime) {
    this.ime = ime;
  }

  ImageButton arrow;
  ScrollView panel;

  ImageButton icon(int resource, String description, Runnable action) {
    ImageButton b = new ImageButton(ime);
    b.setImageResource(resource);
    b.setColorFilter(ime.ink);
    b.setContentDescription(description);
    b.setTooltipText(description);
    b.setBackground(
        new RippleDrawable(
            android.content.res.ColorStateList.valueOf(ime.tint),
            null,
            ime.surfaceUi.shape(ime.key, 24)));
    b.setOnClickListener(v -> action.run());
    return b;
  }

  void toolbar(int resource, String text, Runnable action) {
    ime.strip.addView(
        icon(
            resource,
            text,
            () -> {
              if (ime.composing.edit.raw.isEmpty()) action.run();
            }),
        new LinearLayout.LayoutParams(0, -1, 1));
  }

  void collapse() {
    if (panel != null) {
      ime.board.removeView(panel);
      panel = null;
    }
    ime.keys.setVisibility(View.VISIBLE);
    arrow.setImageResource(R.drawable.ic_keyboard_arrow_down);
    arrow.setContentDescription(ime.composing.edit.raw.isEmpty() ? "收起键盘" : "展开候选");
    arrow.setTooltipText(arrow.getContentDescription());
  }

  TextView candidate(Engine.Pick p, int ticket) {
    TextView t =
        ime.surfaceUi.label(
            p.literal ? p.word : ime.output(p.word),
            20,
            p == ime.composing.choices.get(0) ? ime.accent : ime.ink);
    if (p.fix) {
      t.setAlpha(.78f);
      t.setPaintFlags(t.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
    }
    t.setPadding(ime.dp(12), 0, ime.dp(12), 0);
    t.setOnClickListener(
        v -> {
          if (ticket == ime.generation) ime.composing.select(p);
        });
    if (!ime.composing.edit.raw.isEmpty() || !ime.suggestions.prefix.isEmpty())
      new CandidateMenu(ime, p, ticket).bind(t);
    return t;
  }

  void togglePanel() {
    if (ime.toolsPanel.extra != null) {
      ime.toolsPanel.closeExtra();
      return;
    }
    if (ime.composing.edit.raw.isEmpty()
        && !ime.deletion.displayed
        && !ime.hand.writing()
        && ime.suggestions.prefix.isEmpty()) {
      ime.requestHideSelf(0);
      return;
    }
    if (panel != null) {
      collapse();
      return;
    }
    if (ime.composing.choices.isEmpty()) return;
    int width = ime.keys.getWidth();
    if (width <= 0) return;
    panel = new ScrollView(ime);
    LinearLayout list = ime.surfaceUi.line();
    list.setOrientation(LinearLayout.VERTICAL);
    panel.addView(list, -1, -2);
    LinearLayout row = null;
    int room = 0;
    for (Engine.Pick p : ime.composing.choices) {
      TextView t = candidate(p, ime.generation);
      t.measure(0, 0);
      int desired = Math.min(width, Math.max(ime.dp(52), t.getMeasuredWidth() + ime.dp(4)));
      if (room < desired) {
        row = ime.surfaceUi.line();
        row.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        list.addView(row, -1, ime.dp(48));
        room = width;
      }
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(desired - ime.dp(4), -1);
      lp.setMargins(ime.dp(2), ime.dp(2), ime.dp(2), ime.dp(2));
      t.setBackground(ime.surfaceUi.shape(ime.key, 14));
      if (t.getMeasuredWidth() > width - ime.dp(4)) {
        t.setSingleLine(false);
        t.setHorizontallyScrolling(false);
        t.setAutoSizeTextTypeUniformWithConfiguration(
            10, 20, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
      }
      row.addView(t, lp);
      room -= desired;
    }
    int h = ime.keys.getHeight();
    ime.keys.setVisibility(View.GONE);
    ime.board.addView(panel, -1, h > 0 ? h : ime.layoutUi.rowHeight() * 4);
    arrow.setImageResource(R.drawable.ic_keyboard_arrow_up);
    arrow.setContentDescription("收起候选");
    arrow.setTooltipText("收起候选");
  }

  LinearLayout side;
  ScrollView rail;

  void sidebar() {
    if (side == null) return;
    side.removeAllViews();
    rail.scrollTo(0, 0);
    boolean typing = ime.layoutUi.t9() && !ime.composing.edit.raw.isEmpty();
    ArrayList<String> labels = new ArrayList<>();
    if (typing) {
      if (ime.composing.prediction == null) return;
      labels.addAll(ime.composing.prediction.options);
      if (!ime.composing.locks.isEmpty()) labels.add("撤销");
    } else {
      String set = ime.toolsPanel.asciiPunct() ? ",.?!:;~@#%&()+-/" : "，。？！、：；…～“”‘’（）《》【】—·@#%&";
      for (char c : set.toCharArray()) labels.add(String.valueOf(c));
    }
    int ticket = ime.generation;
    for (String item : labels) {
      TextView a = ime.surfaceUi.label(item, typing ? 16 : 21, ime.ink);
      a.setAutoSizeTextTypeUniformWithConfiguration(
          10, typing ? 16 : 21, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
      a.setBackground(ime.surfaceUi.shape(ime.tint, 100));
      LinearLayout.LayoutParams lp =
          new LinearLayout.LayoutParams(-1, ime.layoutUi.rowHeight() * 3 / 4 - ime.dp(2));
      lp.setMargins(ime.dp(2), ime.dp(1), ime.dp(2), ime.dp(1));
      side.addView(a, lp);
      a.setOnClickListener(
          v -> {
            if (ticket != ime.generation) return;
            if (!typing) {
              ime.composing.tap(item);
              return;
            }
            if (item.equals("撤销")) ime.composing.locks.remove(ime.composing.locks.size() - 1);
            else ime.composing.locks.add(item);
            ime.composing.refresh();
          });
    }
  }

  void showRaw() {
    String s = ime.composing.edit.raw;
    if (s.isEmpty()) {
      ime.clipStore.displayClip();
      return;
    }
    ime.idle.pause();
    ime.pre.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
    ime.pre.setOnClickListener(null);
    ime.pre.setClickable(false);
    ime.clipStore.hideClose();
    ime.pre.setCompoundDrawables(null, null, null, null);
    ime.pre.setEllipsize(null);
    ime.pre.setVisibility(View.VISIBLE);
    String text = s;
    int cursor = ime.composing.edit.at, underline = 0;
    if (ime.layoutUi.t9() && !s.isEmpty()) {
      if (ime.composing.prediction == null) {
        if (ime.preference("codes", false)) ime.pre.setText(s);
        else if (s.length() == 1) ime.pre.setText(Nine.fallback(s) + "│");
        else if (ime.clipStore.snippet != null
            && ime.pre.getText().toString().equals(ime.clipStore.snippet.replace('\n', ' ')))
          ime.pre.setText("");
        return;
      }
      text = ime.composing.prediction.reading.replace(' ', (char) 39);
      cursor = Nine.offset(ime.composing.prediction.reading, ime.composing.edit.at);
      underline = Nine.offset(ime.composing.prediction.reading, ime.composing.prediction.confirmed);
    }
    android.text.SpannableString value =
        new android.text.SpannableString(text.substring(0, cursor) + "│" + text.substring(cursor));
    if (underline > 0)
      value.setSpan(
          new android.text.style.UnderlineSpan(), 0, underline + (cursor < underline ? 1 : 0), 33);
    if (ime.layoutUi.t9() && ime.preference("codes", false)) {
      android.text.SpannableStringBuilder line = new android.text.SpannableStringBuilder(value);
      line.append("   ").append(s);
      ime.pre.setText(line);
    } else ime.pre.setText(value);
    ime.pre.post(
        () -> {
          int pos =
              (int) ime.pre.getPaint().measureText(value.toString(), 0, cursorPosition(value));
          ime.pre.scrollTo(Math.max(0, pos - ime.pre.getWidth() + ime.dp(40)), 0);
        });
  }

  int cursorPosition(CharSequence label) {
    return label.toString().indexOf("│") + 1;
  }
}
