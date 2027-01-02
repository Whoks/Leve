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

final class KeyboardSurface {
  private final Leaf ime;

  KeyboardSurface(Leaf ime) {
    this.ime = ime;
  }

  LinearLayout line() {
    LinearLayout l = new LinearLayout(ime);
    l.setGravity(17);
    return l;
  }

  TextView label(String s, int size, int color) {
    TextView t = new TextView(ime);
    t.setText(s);
    t.setTextColor(color);
    t.setTextSize(size);
    t.setGravity(17);
    t.setSingleLine();
    return t;
  }

  GradientDrawable shape(int color, int radius) {
    GradientDrawable d = new GradientDrawable();
    d.setColor(color);
    d.setCornerRadius(ime.dp(radius));
    return d;
  }

  private LinearLayout container;
  private View canvas;

  void showCanvas(boolean visible) {
    if (canvas != null) canvas.setVisibility(visible ? View.VISIBLE : View.GONE);
  }

  void clearCanvas() {
    if (canvas != null) {
      container.removeView(canvas);
      canvas = null;
    }
  }

  void expand(View pad) {
    canvas = pad;
    container.addView(pad, 0, new LinearLayout.LayoutParams(-1, 0, 1));
  }

  void canvasInsets(InputMethodService.Insets out) {
    if (canvas == null || !canvas.isShown() || canvas.getHeight() == 0) return;
    // The editor resizes only for the controls. Strokes above them belong to the IME.
    int[] pos = new int[2];
    ime.board.getLocationInWindow(pos);
    out.contentTopInsets = pos[1];
    out.visibleTopInsets = pos[1];
    container.getLocationInWindow(pos);
    out.touchableInsets = InputMethodService.Insets.TOUCHABLE_INSETS_REGION;
    out.touchableRegion.set(pos[0], pos[1],
        pos[0] + container.getWidth(), pos[1] + container.getHeight());
  }

  public View onCreateInputView() {
    canvas = null;
    container = new LinearLayout(ime) {
      @Override
      protected void onMeasure(int width, int height) {
        if (canvas != null && canvas.getVisibility() == VISIBLE
            && MeasureSpec.getMode(height) != MeasureSpec.UNSPECIFIED)
          height = MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(height), MeasureSpec.EXACTLY);
        super.onMeasure(width, height);
      }
    };
    container.setOrientation(LinearLayout.VERTICAL);
    ime.toolsPanel.extra = null;
    ime.candidates.panel = null;
    boolean dark = (ime.getResources().getConfiguration().uiMode & 48) == 32;
    ime.surface = dark ? 0xff191d1c : 0xffeaf0ed;
    ime.key = dark ? 0xff303634 : 0xfffcfdfb;
    ime.ink = dark ? 0xffe2eae6 : 0xff192b27;
    ime.tint = dark ? 0xff374f49 : 0xffcde5df;
    ime.accent = dark ? 0xff95d6c5 : 0xff176957;
    if (Build.VERSION.SDK_INT >= 31) {
      ime.accent =
          ime.getColor(
              dark ? android.R.color.system_accent1_200 : android.R.color.system_accent1_700);
      ime.tint =
          ime.getColor(
              dark ? android.R.color.system_accent2_700 : android.R.color.system_accent2_100);
      ime.surface =
          ime.getColor(
              dark ? android.R.color.system_neutral1_900 : android.R.color.system_neutral1_50);
      ime.key = ime.getColor(dark ? android.R.color.system_neutral1_800 : android.R.color.white);
    }
    ime.board =
        new LinearLayout(ime) {
          public boolean dispatchTouchEvent(MotionEvent e) {
            if (e.getPointerCount() > 1) ime.multiEpoch++;
            return super.dispatchTouchEvent(e);
          }
        };
    ime.board.setOrientation(LinearLayout.VERTICAL);
    ime.board.setBackgroundColor(ime.surface);
    ime.board.setPadding(ime.dp(3), 0, ime.dp(3), ime.dp(5));
    LinearLayout root = ime.board;
    root.addOnAttachStateChangeListener(
        new View.OnAttachStateChangeListener() {
          final ViewTreeObserver.OnPreDrawListener fit = () -> !adjustBars(root);

          public void onViewAttachedToWindow(View v) {
            v.getViewTreeObserver().addOnPreDrawListener(fit);
            v.requestApplyInsets();
          }

          public void onViewDetachedFromWindow(View v) {
            v.getViewTreeObserver().removeOnPreDrawListener(fit);
          }
        });
    ime.pre = new IdleText(ime, ime.accent);
    ime.pre.setId(R.id.preedit);
    ime.pre.setEllipsize(null);
    ime.pre.setGravity(19);
    ime.pre.setPadding(ime.dp(14), 0, ime.dp(14), 0);
    LinearLayout bar = line();
    bar.addView(ime.pre, new LinearLayout.LayoutParams(0, -1, 1));
    TextView close = label("×", 22, ime.accent);
    close.setContentDescription("关闭快捷粘贴");
    close.setVisibility(View.GONE);
    close.setOnClickListener(v -> ime.clipStore.dismiss());
    ime.clipStore.close = close;
    bar.addView(close, ime.dp(44), -1);
    ime.board.addView(bar, -1, ime.dp(24));
    ime.gestures.top = line();
    ime.board.addView(ime.gestures.top, -1, ime.dp(48));
    ime.gestures.palette = line();
    ime.gestures.palette.setVisibility(View.GONE);
    ime.board.addView(ime.gestures.palette, -1, ime.dp(48));
    ime.scroll =
        new HorizontalScrollView(ime) {
          float origin;
          boolean scrolling;

          public boolean onInterceptTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
              origin = event.getX();
              scrolling = false;
            }
            if (action == MotionEvent.ACTION_MOVE && !scrolling) {
              if (Math.abs(event.getX() - origin) < ime.dp(19)) return false;
              scrolling = true;
            }
            return super.onInterceptTouchEvent(event);
          }
        };
    ime.strip = line();
    ime.strip.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
    ime.scroll.setFillViewport(true);
    ime.scroll.addView(ime.strip);
    ime.scroll.setHorizontalScrollBarEnabled(false);
    ime.gestures.top.addView(ime.scroll, new LinearLayout.LayoutParams(0, -1, 1));
    ime.candidates.arrow =
        ime.candidates.icon(R.drawable.ic_keyboard_arrow_down, "收起键盘", ime.candidates::togglePanel);
    ime.gestures.top.addView(ime.candidates.arrow, ime.dp(48), -1);
    ime.keys = line();
    ime.keys.setOrientation(LinearLayout.VERTICAL);
    ime.board.addView(ime.keys, -1, -2);
    container.addView(ime.board, -1, -2);
    ime.layoutUi.layout();
    ime.composing.refresh();
    return container;
  }

  boolean adjustBars(View v) {
    if (!v.isAttachedToWindow()) return false;
    WindowInsets insets = v.getRootWindowInsets();
    int bottom = 0;
    if (Build.VERSION.SDK_INT >= 30) {
      int bars = WindowInsets.Type.navigationBars();
      if (insets != null) bottom = insets.getInsetsIgnoringVisibility(bars).bottom;
      if (bottom == 0)
        bottom =
            ime.getSystemService(WindowManager.class)
                .getCurrentWindowMetrics()
                .getWindowInsets()
                .getInsetsIgnoringVisibility(bars)
                .bottom;
    } else if (insets != null) {
      bottom = Math.max(insets.getStableInsetBottom(), insets.getSystemWindowInsetBottom());
    }
    int[] pos = new int[2];
    v.getLocationInWindow(pos);
    int gap = Math.max(0, v.getRootView().getHeight() - pos[1] - v.getHeight());
    int pad = ime.dp(5) + Math.max(0, bottom - gap);
    if (v.getPaddingBottom() == pad) return false;
    v.setPadding(ime.dp(3), 0, ime.dp(3), pad);
    v.requestLayout();
    return true;
  }
}
