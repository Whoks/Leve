// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.io.IOException;
import java.util.*;

final class Handwriting {
  static final String[] MODES = {"轻量", "智能", "混合"};
  private final java.util.concurrent.ExecutorService inkWorker =
      java.util.concurrent.Executors.newSingleThreadExecutor();
  private final ArrayList<float[]> original = new ArrayList<>();
  private PaddleInk neural;
  private boolean failed;
  private TextView modeButton;
  private final Runnable release = () -> inkWorker.execute(this::unload);

  private void unload() {
    if (neural != null) neural.close();
    neural = null;
    failed = false;
  }

  static final String UPGRADE = "智能和混合手写需要安装 Leve 全量版（Full）。当前使用轻量手写。";

  static int currentMode(android.content.SharedPreferences prefs) {
    return PaddleInk.AVAILABLE ? prefs.getInt("inkMode", 2) : 0;
  }

  private int mode() {
    return currentMode(ime.prefs());
  }

  void modeChanged() {
    if (modeButton != null) modeButton.setText(MODES[mode()]);
    if (mode() == 0 && !inkWorker.isShutdown()) inkWorker.execute(this::unload);
    if (active() && !drawing && !lines.isEmpty()) recognize();
  }

  void destroy() {
    ime.main.removeCallbacks(release);
    inkWorker.execute(this::unload);
    inkWorker.shutdown();
  }

  final Leaf ime;
  boolean selected;
  volatile InkMatcher matcher;
  private Pad pad;
  private final ArrayList<float[]> lines = new ArrayList<>();
  private boolean drawing;
  private String sound = "";
  private final Runnable expire = this::clearReading;

  Handwriting(Leaf host) {
    ime = host;
  }

  boolean active() {
    return selected && !ime.english && !ime.symbols && !ime.layoutUi.numbers;
  }

  boolean writing() {
    return active() && (drawing || !lines.isEmpty());
  }

  boolean showing() {
    return writing() || !sound.isEmpty();
  }

  void reset() {
    ime.main.removeCallbacks(expire);
    sound = "";
    drawing = false;
    lines.clear();
    original.clear();
    ime.main.removeCallbacks(release);
    if (pad != null && !inkWorker.isShutdown()) ime.main.postDelayed(release, 30000);
    ime.generation++;
    if (pad != null) {
      pad.paths.clear();
      pad.invalidate();
    }
  }

  void clearReading() {
    sound = "";
    if (!writing() && ime.emptyInput()) ime.clipStore.displayClip();
  }

  private boolean expanded() {
    return ime.preference("expandedInk", false);
  }

  private void toggleCanvas() {
    if (drawing) return;
    ime.prefs().edit().putBoolean("expandedInk", !expanded()).apply();
    ime.surfaceUi.clearCanvas();
    if (pad.getParent() != null) ((ViewGroup) pad.getParent()).removeView(pad);
    ime.keys.removeAllViews();
    arrange();
  }

  void layout() {
    pad = new Pad();
    arrange();
  }

  private void arrange() {
    boolean full = expanded();
    LinearLayout area = ime.surfaceUi.line(), side = ime.surfaceUi.line();
    if (full) {
      ime.surfaceUi.expand(pad);
      pad.setBackgroundColor((ime.surface & 0x00ffffff) | 0x99000000);
      side = area;
    } else {
      pad.setBackground(ime.layoutUi.cap(ime.key, 16));
      side.setOrientation(LinearLayout.VERTICAL);
      area.addView(pad, new LinearLayout.LayoutParams(0, -1, 4));
      area.addView(side, new LinearLayout.LayoutParams(0, -1, 1));
    }
    for (String name : new String[] {"⌫", "撤笔", "重写"}) {
      if (full) ime.layoutUi.add(side, name, 1);
      else {
        LinearLayout r = ime.surfaceUi.line();
        side.addView(r, new LinearLayout.LayoutParams(-1, 0, 1));
        ime.layoutUi.add(r, name, 1);
      }
    }
    modeButton =
        ime.toolsPanel.action(
            MODES[mode()], () -> {
              if (PaddleInk.AVAILABLE)
                ime.prefs().edit().putInt("inkMode", (mode() + 1) % 3).apply();
              else Toast.makeText(ime, UPGRADE, Toast.LENGTH_LONG).show();
            });
    modeButton.setTextSize(15);
    modeButton.setTextColor(ime.accent);
    LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(full ? 0 : -1, full ? -1 : 0, 1);
    mp.setMargins(ime.dp(2), ime.dp(3), ime.dp(2), ime.dp(3));
    side.addView(modeButton, mp);
    ime.keys.addView(area, -1, ime.layoutUi.rowHeight() * (full ? 1 : 3));
    LinearLayout bottom = ime.surfaceUi.line();
    ime.keys.addView(bottom, -1, ime.layoutUi.rowHeight());
    TextView toggle = ime.toolsPanel.action(full ? "小窗" : "全屏", this::toggleCanvas);
    toggle.setTextSize(15);
    ime.toolsPanel.cell(bottom, toggle);
    for (String name : new String[] {"符", "123", "空格", "中/英", "换行"})
      ime.layoutUi.add(bottom, name, name.equals("空格") ? 2 : 1.2f);
  }

  void show(String value) {
    ime.idle.pause();
    ime.clipStore.hideClose();
    ime.pre.setCompoundDrawables(null, null, null, null);
    ime.pre.setOnClickListener(null);
    ime.pre.setClickable(false);
    ime.pre.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
    ime.pre.setEllipsize(android.text.TextUtils.TruncateAt.END);
    ime.pre.scrollTo(0, 0);
    ime.pre.setText(value);
    ime.pre.setVisibility(View.VISIBLE);
  }

  void choose(Engine.Pick p) {
    String word = p.word;
    if (!ime.composing.commit(ime.output(word))) return;
    reset();
    ime.composing.refresh();
    sound = word + "   " + matcher.reading(word);
    show(sound);
    ime.main.postDelayed(expire, 3500);
  }

  boolean key(String name) {
    if (!active()) return false;
    if (!sound.isEmpty()) clearReading();
    if (name.equals("重写")) {
      reset();
      ime.composing.refresh();
      return true;
    }
    if (name.equals("撤笔") || name.equals("⌫") && writing()) {
      if (!lines.isEmpty() && !drawing) {
        lines.remove(lines.size() - 1);
        original.remove(original.size() - 1);
        pad.paths.remove(pad.paths.size() - 1);
        pad.invalidate();
        if (lines.isEmpty()) {
          reset();
          ime.composing.refresh();
        } else recognize();
      }
      return true;
    }
    if (writing()) {
      if (name.equals("空格") || name.equals("换行")) {
        if (!ime.composing.choices.isEmpty()) choose(ime.composing.choices.get(0));
      } else Toast.makeText(ime, "请先选字或重写", Toast.LENGTH_SHORT).show();
      return true;
    }
    return false;
  }

  void recognize() {
    int ticket = ++ime.generation;
    ime.candidates.collapse();
    if (lines.isEmpty()) ime.strip.removeAllViews();
    ime.composing.choices = Collections.emptyList();
    show("识别中…");
    List<float[]> input = new ArrayList<>(lines);
    ime.main.removeCallbacks(release);
    ime.main.postDelayed(release, 30000);
    int selectedMode = mode();
    List<float[]> full = new ArrayList<>(original);
    inkWorker.execute(
        () -> {
          if (ticket != ime.generation) return;
          try {
            if (matcher == null)
              matcher =
                  new InkMatcher(
                      ime.getAssets().open("ink.bin"), ime.getAssets().open("readings.tsv"));
          } catch (IOException e) {
            ime.main.post(
                () -> {
                  if (ticket == ime.generation) show("手写资源加载失败");
                });
            return;
          }
          InkScores scores = null;
          if (selectedMode != 0 && !failed) {
            try {
              if (neural == null) {
                try (java.io.InputStream model = ime.getAssets().open("ppocrv5.onnx");
                    java.io.InputStream index = ime.getAssets().open("ppocrv5.idx")) {
                  neural = new PaddleInk();
                  neural.load(model, index);
                }
              }
              if (ticket != ime.generation) return;
              scores = neural.recognize(full);
            } catch (Exception | LinkageError ex) {
              android.util.Log.w("Leve", "Offline OCR unavailable", ex);
              unload();
              failed = true;
            }
          }
          if (ticket != ime.generation) return;
          boolean fallback = selectedMode != 0 && scores == null;
          List<String> words =
              scores == null
                  ? matcher.match(input)
                  : selectedMode == 1 ? scores.words : scores.mix(matcher.match(input));
          ime.main.post(
              () -> {
                if (ticket != ime.generation || !writing()) return;
                List<Engine.Pick> options = new ArrayList<>();
                for (String word : words) options.add(new Engine.Pick(word, 0, false));
                ime.composing.choices = options;
                ime.scroll.scrollTo(0, 0);
                if (words.isEmpty()) {
                  ime.strip.removeAllViews();
                  show("没有匹配，请撤笔或重写");
                  return;
                }
                show((fallback ? "模型不可用 · 已用轻量  " : "") + matcher.reading(words.get(0)));
                ime.composing.render(options, ticket);
              });
        });
  }

  private final class Pad extends View {
    final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    final ArrayList<Path> paths = new ArrayList<>();
    final float[] points = new float[2048];
    int used;

    Pad() {
      super(ime);
      setContentDescription("手写区域");
      setBackground(ime.layoutUi.cap(ime.key, 16));
      setClickable(true);
      pen.setStrokeCap(Paint.Cap.ROUND);
      pen.setStrokeJoin(Paint.Join.ROUND);
    }

    // Keep the same ink when switching canvas sizes, including undo history.
    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
      if (oldW <= 0 || oldH <= 0 || w <= 0 || h <= 0 || paths.isEmpty()) return;
      float scale = Math.min((float) w / oldW, (float) h / oldH);
      Matrix matrix = new Matrix();
      matrix.setScale(scale, scale);
      matrix.postTranslate((w - oldW * scale) / 2, (h - oldH * scale) / 2);
      for (Path path : paths) path.transform(matrix);
      for (int i = 0; i < original.size(); i++) {
        float[] stroke = original.get(i).clone();
        matrix.mapPoints(stroke);
        original.set(i, stroke);
        lines.set(i, InkMatcher.sample(stroke));
      }
      if (drawing) matrix.mapPoints(points, 0, points, 0, used / 2);
    }

    protected void onDraw(Canvas c) {
      float x = getWidth() * .5f, y = getHeight() * .5f, r = Math.min(x, y) - ime.dp(9);
      pen.setColor(ime.tint);
      pen.setStyle(Paint.Style.STROKE);
      pen.setStrokeWidth(ime.dp(1));
      c.drawRoundRect(x - r, y - r, x + r, y + r, ime.dp(9), ime.dp(9), pen);
      pen.setPathEffect(new DashPathEffect(new float[] {ime.dp(5), ime.dp(5)}, 0));
      c.drawLine(x - r, y, x + r, y, pen);
      c.drawLine(x, y - r, x, y + r, pen);
      pen.setPathEffect(null);
      if (paths.isEmpty()) {
        pen.setStyle(Paint.Style.FILL);
        pen.setTextSize(ime.dp(15));
        pen.setTextAlign(Paint.Align.CENTER);
        pen.setColor(ime.ink);
        pen.setAlpha(130);
        c.drawText(expanded() ? "全屏手写 · 点小窗退出" : "在此手写", x, y - ime.dp(12), pen);
      }
      pen.setStyle(Paint.Style.STROKE);
      pen.setColor(ime.accent);
      pen.setStrokeWidth(ime.dp(4));
      for (Path path : paths) c.drawPath(path, pen);
    }

    void append(float x, float y) {
      if (used >= points.length) {
        // Keep the entire shape of long joined strokes, including the tail.
        for (int i = 2; i < used / 2; i += 2) {
          points[i] = points[2 * i];
          points[i + 1] = points[2 * i + 1];
        }
        used /= 2;
      }
      points[used++] = x;
      points[used++] = y;
      paths.get(paths.size() - 1).lineTo(x, y);
    }

    @Override
    public boolean performClick() {
      super.performClick();
      return true;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
      int a = e.getActionMasked();
      if (a == MotionEvent.ACTION_DOWN) {
        if (lines.size() >= InkMatcher.MAX) return true;
        ime.deletion.reset(true);
        ime.main.removeCallbacks(expire);
        sound = "";
        ime.generation++;
        drawing = true;
        ime.candidates.collapse();
        if (lines.isEmpty()) ime.strip.removeAllViews();
        ime.composing.choices = Collections.emptyList();
        show("");
        used = 0;
        Path path = new Path();
        path.moveTo(e.getX(), e.getY());
        paths.add(path);
      }
      if (!drawing) return true;
      if (a == MotionEvent.ACTION_CANCEL || a == MotionEvent.ACTION_POINTER_DOWN) {
        paths.remove(paths.size() - 1);
        drawing = false;
        invalidate();
        if (lines.isEmpty()) ime.composing.refresh();
        else recognize();
        return true;
      }
      for (int i = 0; i < e.getHistorySize(); i++) append(e.getHistoricalX(i), e.getHistoricalY(i));
      append(e.getX(), e.getY());
      invalidate();
      if (a == MotionEvent.ACTION_UP) {
        drawing = false;
        float[] stroke = Arrays.copyOf(points, used);
        original.add(stroke);
        lines.add(InkMatcher.sample(stroke));
        performClick();
        recognize();
      }
      return true;
    }
  }
}
