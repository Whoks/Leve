// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import android.graphics.Canvas;
import android.text.*;
import android.widget.TextView;

final class IdleText extends TextView {
  private String[] zones;

  IdleText(android.content.Context c, int color) {
    super(c);
    setSingleLine();
    setFontFeatureSettings("'tnum' 1, 'pnum' 0");
    android.text.TextPaint probe = new android.text.TextPaint(getPaint());
    probe.setTextSize(100);
    for (char d = '1'; d <= '9'; d++)
      if (Math.abs(probe.measureText("" + d) - probe.measureText("0")) > .01f) {
        setTypeface(android.graphics.Typeface.MONOSPACE);
        break;
      }
    setTextSize(18);
    setTextColor(color);
  }

  @Override
  protected void onTextChanged(CharSequence text, int start, int before, int after) {
    zones = null;
    super.onTextChanged(text, start, before, after);
  }

  void showTemplate(IdleTemplate t, IdleTemplate.Frame f, boolean preview) {
    String[] split = t.zones.isEmpty() ? null : t.layout(f);
    String text = split == null ? t.render(f) : String.join(" ", split).trim();
    setText(preview && text.isEmpty() ? "空白" : text);
    if (!text.isEmpty()) zones = split;
    invalidate();
  }

  @Override
  protected void onDraw(Canvas c) {
    if (zones == null) {
      super.onDraw(c);
      return;
    }
    c.save();
    c.translate(getScrollX(), getScrollY());
    TextPaint p = getPaint();
    p.setColor(getCurrentTextColor());
    float gap = 8 * getResources().getDisplayMetrics().density;
    float w = Math.max(0, getWidth() - getPaddingLeft() - getPaddingRight());
    float l = p.measureText(zones[0]), m = p.measureText(zones[1]), r = p.measureText(zones[2]);
    float left = w, right = w, center = w;
    if (m > 0) {
      if (l + r > 0) center = Math.min(m, Math.max(w / 3, w - 2 * (Math.max(l, r) + gap)));
      left = right = Math.max(0, (w - center) / 2 - gap);
    } else if (l > 0 && r > 0) {
      float space = Math.max(0, w - gap);
      left = space - Math.min(r, space / 2);
      right = space - Math.min(l, space / 2);
      if (l + r <= space) {
        left = l;
        right = r;
      }
    }
    float baseline =
        (getHeight() + getPaddingTop() - getPaddingBottom() - p.ascent() - p.descent()) / 2;
    for (int i = 0; i < 3; i++) {
      String s =
          TextUtils.ellipsize(
                  zones[i], p, i == 0 ? left : i == 1 ? center : right, TextUtils.TruncateAt.END)
              .toString();
      c.drawText(s, getPaddingLeft() + (w - p.measureText(s)) * i / 2, baseline, p);
    }
    c.restore();
  }
}
