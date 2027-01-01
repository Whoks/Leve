// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import android.content.Context;
import android.graphics.*;
import android.widget.SeekBar;

/** Retain native input and accessibility while drawing a thick, split track. */
final class MaterialSlider extends SeekBar {
  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final int active, inactive;
  private final float d;

  MaterialSlider(Context context, int active, int inactive) {
    super(context);
    this.active = active;
    this.inactive = inactive;
    d = getResources().getDisplayMetrics().density;
    setThumb(null);
    setProgressDrawable(null);
    setBackground(null);
    setPadding((int) (16 * d), 0, (int) (16 * d), 0);
  }

  @Override
  protected synchronized void onDraw(Canvas c) {
    float left = getPaddingLeft(), right = getWidth() - getPaddingRight(), cy = getHeight() / 2f;
    if (getLayoutDirection() == LAYOUT_DIRECTION_RTL) c.scale(-1, 1, getWidth() / 2f, cy);
    float x =
        left
            + (right - left)
                * (getProgress() - getMin())
                / (float) Math.max(1, getMax() - getMin());
    paint.setColor(inactive);
    if (x + 6 * d < right)
      c.drawRoundRect(x + 6 * d, cy - 8 * d, right, cy + 8 * d, 8 * d, 8 * d, paint);
    paint.setColor(active);
    if (x - 6 * d > left)
      c.drawRoundRect(left, cy - 8 * d, x - 6 * d, cy + 8 * d, 8 * d, 8 * d, paint);
    if (x < right - 16 * d) c.drawCircle(right - 8 * d, cy, 2 * d, paint);
    float w = isPressed() ? 1.5f : 2.5f;
    c.drawRoundRect(x - w * d, cy - 19 * d, x + w * d, cy + 19 * d, w * d, w * d, paint);
  }
}
