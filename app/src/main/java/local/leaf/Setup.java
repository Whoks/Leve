// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import android.app.*;
import android.content.*;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.ArrayList;

public class Setup extends Activity {
  private SharedPreferences prefs;
  private LinearLayout page, group;
  private ScrollView scroll;
  private TextView status, start;
  private boolean dark;
  private int bg, surface, ink, muted, primary, onPrimary, tonal, onTonal, line;

  AlertDialog.Builder prompt() {
    return new AlertDialog.Builder(this) {
      @Override
      public AlertDialog create() {
        AlertDialog d = super.create();
        d.setOnShowListener(
            ignored -> {
              Window window = d.getWindow();
              window.setBackgroundDrawable(
                  new android.graphics.drawable.InsetDrawable(round(surface, 28), dp(16)));
              window.setDimAmount(.38f);
              window.setLayout(
                  Math.min(getResources().getDisplayMetrics().widthPixels, dp(540)),
                  WindowManager.LayoutParams.WRAP_CONTENT);
              TextView message = d.findViewById(android.R.id.message);
              if (message != null) {
                message.setTextColor(ink);
                message.setTextSize(15);
                message.setLineSpacing(dp(3), 1);
              }
              for (int id : new int[] {-1, -2, -3}) {
                Button b = d.getButton(id);
                if (b == null || b.getVisibility() != View.VISIBLE) continue;
                b.setAllCaps(false);
                b.setTextColor(id == -1 ? onPrimary : primary);
                b.setBackground(ripple(id == -1 ? primary : surface, 24));
                b.setPadding(dp(14), 0, dp(14), 0);
                b.setMinHeight(dp(44));
              }
            });
        return d;
      }
    };
  }

  private int dp(int n) {
    return Math.round(n * getResources().getDisplayMetrics().density);
  }

  private int color(int light, int night) {
    return getColor(dark ? night : light);
  }

  private void palette() {
    if (Build.VERSION.SDK_INT >= 31) {
      bg = color(android.R.color.system_neutral1_50, android.R.color.system_neutral1_900);
      surface = color(android.R.color.system_neutral1_0, android.R.color.system_neutral1_800);
      ink = color(android.R.color.system_neutral1_900, android.R.color.system_neutral1_50);
      muted = color(android.R.color.system_neutral2_700, android.R.color.system_neutral2_200);
      primary = color(android.R.color.system_accent1_700, android.R.color.system_accent1_200);
      onPrimary = color(android.R.color.system_accent1_0, android.R.color.system_accent1_800);
      tonal = color(android.R.color.system_accent2_100, android.R.color.system_accent2_700);
      onTonal = color(android.R.color.system_accent2_900, android.R.color.system_accent2_100);
      line = color(android.R.color.system_neutral2_100, android.R.color.system_neutral2_700);
    } else {
      bg = dark ? 0xff101513 : 0xfff1f6f3;
      surface = dark ? 0xff202724 : Color.WHITE;
      ink = dark ? 0xffe1e9e5 : 0xff171d1a;
      muted = dark ? 0xffbdc9c3 : 0xff46534d;
      primary = dark ? 0xff8bd7bc : 0xff006b50;
      onPrimary = dark ? 0xff003827 : Color.WHITE;
      tonal = dark ? 0xff304c42 : 0xffccebdd;
      onTonal = dark ? 0xffccebdd : 0xff102e23;
      line = dark ? 0xff384640 : 0xffe2ebe6;
    }
  }

  private GradientDrawable round(int c, int r) {
    GradientDrawable d = new GradientDrawable();
    d.setColor(c);
    d.setCornerRadius(dp(r));
    return d;
  }

  private LinearLayout box(boolean vertical) {
    LinearLayout b = new LinearLayout(this);
    b.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
    b.setGravity(Gravity.CENTER_VERTICAL);
    return b;
  }

  private TextView text(String s, int size, int c) {
    TextView t = new TextView(this);
    t.setText(s);
    t.setTextSize(size);
    t.setTextColor(c);
    t.setIncludeFontPadding(false);
    t.setLineSpacing(dp(2), 1);
    return t;
  }

  private TextView label(String s, int size, int c) {
    TextView t = text(s, size, c);
    t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    return t;
  }

  private void place(LinearLayout parent, View v, int h, int x, int y) {
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, h);
    lp.setMargins(dp(x), dp(y), dp(x), 0);
    parent.addView(v, lp);
  }

  private void flexible(LinearLayout parent, View child) {
    parent.addView(child, new LinearLayout.LayoutParams(0, -2, 1));
  }

  private ImageView icon(int id, int c) {
    ImageView image = new ImageView(this);
    image.setImageResource(id);
    image.setColorFilter(c);
    image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    return image;
  }

  private RippleDrawable ripple(int c, int r) {
    return new RippleDrawable(
        ColorStateList.valueOf((primary & 0xffffff) | 0x28000000), round(c, r), null);
  }

  private TextView button(String s) {
    TextView t = label(s, 15, onPrimary);
    t.setGravity(Gravity.CENTER);
    t.setMinHeight(dp(48));
    t.setPadding(dp(18), dp(9), dp(18), dp(9));
    t.setBackground(ripple(primary, 32));
    return t;
  }

  private void section(String title, int id) {
    LinearLayout h = box(false);
    h.setPadding(dp(12), 0, 0, dp(10));
    h.addView(icon(id, primary), dp(21), dp(21));
    TextView name = label(title, 15, primary);
    name.setPadding(dp(8), 0, 0, 0);
    h.addView(name);
    if (Build.VERSION.SDK_INT >= 28) h.setAccessibilityHeading(true);
    place(page, h, -2, 0, 24);
    group = box(true);
    group.setBackground(round(surface, 24));
    group.setClipToOutline(true);
    page.addView(group, -1, -2);
  }

  private LinearLayout row(String title, String description) {
    if (group.getChildCount() != 0) {
      View rule = new View(this);
      rule.setBackgroundColor(line);
      place(group, rule, Math.max(1, dp(1)), 18, 0);
    }
    LinearLayout r = box(false);
    r.setMinimumHeight(dp(60));
    r.setPadding(dp(18), dp(13), dp(16), dp(13));
    LinearLayout info = box(true);
    info.setPadding(0, 0, dp(10), 0);
    info.addView(text(title, 16, ink));
    if (description != null) place(info, text(description, 13, muted), -2, 0, 4);
    flexible(r, info);
    group.addView(r, -1, -2);
    return r;
  }

  // Keep Android's checkable semantics and draw only the track and thumb.
  private class Toggle extends Switch {
    final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);

    Toggle() {
      super(Setup.this);
      setTrackDrawable(null);
      setThumbDrawable(null);
      setShowText(false);
      setBackground(null);
      setWillNotDraw(false);
    }

    @Override
    protected void onDraw(Canvas canvas) {
      float cx = getWidth() / 2f, cy = getHeight() / 2f;
      boolean active = isChecked();
      pen.setColor(active ? primary : muted);
      canvas.drawRoundRect(cx - dp(26), cy - dp(16), cx + dp(26), cy + dp(16), dp(16), dp(16), pen);
      if (!active) {
        pen.setColor(line);
        canvas.drawRoundRect(
            cx - dp(24), cy - dp(14), cx + dp(24), cy + dp(14), dp(14), dp(14), pen);
      }
      pen.setColor(active ? onPrimary : muted);
      canvas.drawCircle(cx + (active ? dp(10) : -dp(10)), cy, dp(active ? 12 : 8), pen);
    }
  }

  private LinearLayout toggle(String id, String name, String help, boolean initial) {
    LinearLayout r = row(name, help);
    r.setBackground(ripple(surface, 0));
    Toggle t = new Toggle();
    t.setChecked(prefs.getBoolean(id, initial));
    t.setClickable(false);
    t.setFocusable(false);
    t.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    r.addView(t, dp(52), dp(34));
    r.setOnClickListener(
        v -> {
          t.toggle();
          prefs.edit().putBoolean(id, t.isChecked()).apply();
          r.invalidate();
        });
    r.setAccessibilityDelegate(
        new View.AccessibilityDelegate() {
          @Override
          public void onInitializeAccessibilityNodeInfo(
              View v, android.view.accessibility.AccessibilityNodeInfo n) {
            super.onInitializeAccessibilityNodeInfo(v, n);
            n.setClassName("android.widget.Switch");
            n.setCheckable(true);
            n.setChecked(t.isChecked());
          }
        });
    return r;
  }

  private EditText field(String placeholder, int id) {
    EditText f = new EditText(this);
    f.setId(id);
    f.setHint(placeholder);
    f.setTextColor(ink);
    f.setHintTextColor(muted);
    f.setTextSize(16);
    f.setBackground(round(bg, 16));
    f.setPadding(dp(14), dp(13), dp(14), dp(13));
    f.setMinHeight(dp(52));
    f.setGravity(Gravity.TOP | Gravity.START);
    f.setHighlightColor((primary & 0xffffff) | 0x44000000);
    f.setLineSpacing(dp(4), 1);
    return f;
  }

  private void idleEditor() {
    section("空闲拼音栏", R.drawable.ic_sentiment_satisfied);
    toggle("idleEnabled", "显示自定义内容", "启用后在本机累计上屏字符数，不保存正文。拼音与快捷粘贴优先。", false);
    IdleText preview = new IdleText(this, primary);
    alignment(preview);
    preview.setId(R.id.idle_preview);
    preview.setSingleLine(true);
    preview.setEllipsize(android.text.TextUtils.TruncateAt.END);
    preview.setPadding(dp(16), dp(14), dp(16), dp(14));
    preview.setBackground(round(tonal, 18));
    place(group, preview, -2, 14, 6);
    EditText input = field("直接输入文字，或选择下方示例", R.id.idle_source);
    input.setMinLines(2);
    input.setMaxLines(8);
    input.setFilters(
        new android.text.InputFilter[] {
          new android.text.InputFilter.LengthFilter(IdleTemplate.LIMIT)
        });
    input.setTypeface(Typeface.MONOSPACE);
    input.setTextSize(14);
    input.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
    input.setInputType(
        android.text.InputType.TYPE_CLASS_TEXT
            | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
            | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
    place(group, input, -2, 14, 6);
    TextView status = text("", 13, muted);
    place(group, status, -2, 18, 4);
    TextView save = button("保存模板");
    save.setId(R.id.idle_save);
    IdleTemplate.Frame demo = new IdleTemplate.Frame(java.time.ZonedDateTime.now(), 42);
    Runnable validate =
        () -> {
          try {
            IdleTemplate t = new IdleTemplate(input.getText().toString());
            demo.now = java.time.ZonedDateTime.now();
            preview.showTemplate(t, demo, true);
            status.setText(t.zones.isEmpty() ? "预览使用模拟数据 · 点预览模拟轻触" : "分区布局优先，整行对齐仅用于普通模板");
            preview.setOnClickListener(
                v -> {
                  demo.seed = new java.util.Random().nextLong();
                  t.event("tap", demo);
                  preview.showTemplate(t, demo, true);
                });
            save.setEnabled(true);
            save.setAlpha(1);
          } catch (IllegalArgumentException ex) {
            preview.setText("请检查模板");
            preview.setOnClickListener(null);
            status.setText(ex.getMessage());
            save.setEnabled(false);
            save.setAlpha(.5f);
          }
        };
    input.addTextChangedListener(
        new android.text.TextWatcher() {
          public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

          public void onTextChanged(CharSequence s, int a, int b, int c) {}

          public void afterTextChanged(android.text.Editable s) {
            validate.run();
          }
        });
    input.setText(prefs.getString("idleSource", ""));
    HorizontalScrollView tray = new HorizontalScrollView(this);
    tray.setHorizontalScrollBarEnabled(false);
    LinearLayout options = box(false);
    tray.addView(options);
    String[] names = {"时钟问候", "抽签", "统计", "宠物", "打卡", "左右分区"};
    for (int i = 0; i < names.length; i++) {
      final int which = i;
      TextView choice = label(names[i], 14, onTonal);
      choice.setGravity(Gravity.CENTER);
      choice.setPadding(dp(14), 0, dp(14), 0);
      choice.setBackground(ripple(tonal, 22));
      choice.setOnClickListener(
          v -> {
            Runnable fill =
                () -> {
                  demo.values.clear();
                  input.setText(IdleTemplate.EXAMPLES[which]);
                  input.setSelection(input.length());
                };
            if (input.length() == 0
                || input.getText().toString().equals(prefs.getString("idleSource", ""))) fill.run();
            else
              prompt()
                  .setMessage("用示例替换未保存的模板？")
                  .setPositiveButton("替换", (d, w) -> fill.run())
                  .setNegativeButton("取消", null)
                  .show();
          });
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(40));
      lp.setMargins(dp(4), dp(4), dp(4), 0);
      options.addView(choice, lp);
    }
    options.setPadding(0, dp(4), 0, dp(8));
    place(group, tray, dp(60), 10, 4);
    LinearLayout actions = box(false);
    TextView guide = label("语法说明", 14, primary);
    guide.setGravity(Gravity.CENTER);
    guide.setMinHeight(dp(48));
    guide.setOnClickListener(
        v ->
            prompt()
                .setTitle("空闲栏模板")
                .setMessage(
                    "普通文字直接显示，表达式写在 { } 中，用 {{ 和 }} 显示花括号。文字参数加单引号。多行会合为一行。\n\n"
                        + "分区排版（覆盖整行对齐）\n"
                        + "@left {time('HH:mm')}\n"
                        + "@right 累计 {compact(total,1)} 字\n"
                        + "还可单独写一行 @center 中间文字。\n\n"
                        + "compact(234567,0) 显示 234k，第二个参数指定小数位，直接截断。ratio(1,3,2) 显示 0.33，四舍五入。支持 0"
                        + " 到 6 位小数。\n\n"
                        + "时间和统计\n"
                        + "{time('HH:mm:ss')}、hour、minute、second、weekday（周一为"
                        + " 1）、epoch（时间戳秒）、today、week、total。统计按上屏字符累计，周一清零本周数据。\n\n"
                        + "函数可以嵌套\n"
                        + "if(条件,成立,否则)、lt / gt / eq、add / sub / mul / div / mod / min /"
                        + " max。pick('甲','乙') 随机选择，点按重抽。cycle(3,'甲','乙') 每 3 秒切换。\n\n"
                        + "事件规则独占一行\n"
                        + "@type n = add(n,chars)\n"
                        + "{n}\n\n"
                        + "@type 上屏时执行，chars 为本次字符数。@tap 点按，@show 键盘出现。自定义变量用小写英文开头，初值为"
                        + " 0，保存在本机。模板间同名变量可复用。密码框与要求禁止个性化学习的输入框停用。")
                .setPositiveButton("知道了", null)
                .show());
    flexible(actions, guide);
    flexible(actions, save);
    save.setOnClickListener(
        v -> {
          prefs.edit().putString("idleSource", input.getText().toString()).apply();
          status.setText(prefs.getBoolean("idleEnabled", false) ? "模板已保存" : "模板已保存，打开上方开关即可显示");
        });
    place(group, actions, -2, 14, 6);
    TextView reset = label("清除统计和自定义变量", 14, primary);
    reset.setGravity(Gravity.CENTER);
    reset.setOnClickListener(
        v ->
            prompt()
                .setMessage("清除全部计数与宠物等变量？模板会保留。")
                .setNegativeButton("取消", null)
                .setPositiveButton(
                    "清除",
                    (d, w) -> {
                      getSharedPreferences("idleState", 0).edit().clear().apply();
                      prefs.edit().putLong("idleReset", System.nanoTime()).apply();
                      demo.values.clear();
                      validate.run();
                      status.setText("统计和变量已清除");
                    })
                .show());
    place(group, reset, dp(48), 12, 2);
  }

  private void inputCard() {
    LinearLayout card = box(false);
    card.setPadding(dp(18), dp(18), dp(14), dp(18));
    card.setBackground(round(tonal, 26));
    place(page, card, -2, 0, 20);
    LinearLayout info = box(true);
    info.setPadding(0, 0, dp(8), 0);
    info.addView(label("青叶输入法", 18, onTonal));
    status = text("", 14, onTonal);
    place(info, status, -2, 0, 5);
    flexible(card, info);
    start = button("启用");
    card.addView(start, -2, -2);
  }

  @Override
  protected void onResume() {
    super.onResume();
    refreshSources();
    refreshPhrases();
    updateInputStatus();
  }

  private void updateInputStatus() {
    if (start == null) return;
    InputMethodManager im = getSystemService(InputMethodManager.class);
    boolean enabled = false, current = false;
    String selected =
        Settings.Secure.getString(getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
    for (InputMethodInfo item : im.getEnabledInputMethodList()) {
      if (getPackageName().equals(item.getPackageName())) {
        enabled = true;
        current = item.getId().equals(selected);
        break;
      }
    }
    status.setText(current ? "正在使用" : enabled ? "已启用，尚未切换" : "尚未启用");
    start.setText(current ? "切换" : enabled ? "使用" : "启用");
    final boolean ready = enabled;
    start.setOnClickListener(
        v -> {
          if (ready) im.showInputMethodPicker();
          else startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
        });
  }

  @Override
  public void onWindowFocusChanged(boolean focus) {
    super.onWindowFocusChanged(focus);
    if (focus && start != null) updateInputStatus();
  }

  private void gestures() {
    section("手势与光标", R.drawable.ic_swap_vert);
    toggle("cursor", "横滑移动正文光标", null, true);
    toggle("preCursor", "横滑移动拼音光标", "只在有拼音待选时生效", false);
    toggle("swipeDelete", "左滑退格键删除", "回拉可恢复刚删的文字。有拼音时只清空拼音。", true);
    link("手势灵敏度", "触发距离、滑动方向、步长和长按时间", 3);
    toggle("edgeRepeat", "边缘连续删除与恢复", "左滑退格后，停在左边缘持续删除，回到右边缘持续恢复。停留越久越快，移开即停。", true);
  }

  private final LinearLayout[] pages = new LinearLayout[6];
  private final int[] offsets = new int[6];
  private final String[] titles = {"设置", "词库", "关于", "手势灵敏度", "模糊音", "常用语与快捷短语"};
  private LinearLayout nav;
  private int current = -1;

  private void link(String name, String note, int index) {
    LinearLayout r = row(name, note);
    r.addView(icon(R.drawable.ic_keyboard_arrow_right, muted), dp(22), dp(22));
    r.setBackground(ripple(surface, 0));
    r.setOnClickListener(v -> go(index));
  }

  private void go(int index) {
    if (current >= 0) {
      offsets[current] = scroll.getScrollY();
      getSystemService(InputMethodManager.class)
          .hideSoftInputFromWindow(scroll.getWindowToken(), 0);
      scroll.removeAllViews();
    }
    current = index;
    page = pages[index];
    if (page == null) {
      page = pages[index] = box(true);
      page.setFocusableInTouchMode(true);
      int inset = Math.max(dp(16), (getResources().getDisplayMetrics().widthPixels - dp(624)) / 2);
      page.setPadding(inset, dp(14), inset, dp(30));
      LinearLayout heading = box(false);
      if (index > 2) {
        ImageView back = icon(R.drawable.ic_keyboard_arrow_left, primary);
        back.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        back.setContentDescription(index == 5 ? "返回词库" : "返回设置");
        back.setPadding(dp(8), dp(8), dp(8), dp(8));
        back.setOnClickListener(v -> go(index == 5 ? 1 : 0));
        heading.addView(back, dp(44), dp(44));
      }
      heading.addView(text(titles[index], index > 2 ? 26 : 32, ink));
      place(page, heading, -2, 8, 8);
      if (index == 0) home();
      if (index == 1) {
        dictionaries();
        learning();
        link("常用语与快捷短语", "查看、添加、编辑短语及触发码", 5);
      }
      if (index == 5) phrases(false);
      if (index == 2) about();
      if (index == 3) sensitivity();
      if (index == 4) {
        section("逐对设置混淆方向", R.drawable.ic_short_text);
        for (int i = 0; i < Fuzzy.labels.length; i++) fuzzy(i);
      }
    }
    scroll.addView(page, -1, -2);
    if (index == 1) refreshSources();
    page.requestFocus();
    scroll.post(() -> scroll.scrollTo(0, offsets[current]));
    nav.removeAllViews();
    int[] icons = {
      R.drawable.ic_settings, R.drawable.ic_chat_bubble_outline, R.drawable.ic_sentiment_satisfied
    };
    for (int i = 0; i < 3; i++) {
      final int dest = i;
      boolean chosen = (index == 5 ? 1 : index > 2 ? 0 : index) == i;
      LinearLayout item = box(true);
      item.setGravity(Gravity.CENTER);
      item.setSelected(chosen);
      ImageView image = icon(icons[i], chosen ? onTonal : muted);
      image.setPadding(0, dp(5), 0, dp(5));
      if (chosen) image.setBackground(round(tonal, 20));
      item.addView(image, dp(62), dp(32));
      TextView caption = label(titles[i], 13, chosen ? primary : muted);
      caption.setGravity(Gravity.CENTER);
      item.addView(caption, -1, dp(24));
      item.setOnClickListener(v -> go(dest));
      nav.addView(item, new LinearLayout.LayoutParams(0, dp(68), 1));
    }
  }

  @Override
  public void onBackPressed() {
    if (current > 0) go(current == 5 ? 1 : 0);
    else super.onBackPressed();
  }

  @Override
  protected void onSaveInstanceState(Bundle out) {
    super.onSaveInstanceState(out);
    out.putInt("tab", current);
  }

  private void alignment(TextView preview) {
    LinearLayout options = box(false);
    String[] labels = {"贴左", "居中", "贴右"};
    Runnable update =
        () -> {
          int selected = prefs.getInt("idleAlign", 0);
          preview.setGravity(IdleBar.gravity(selected));
          for (int i = 0; i < 3; i++) {
            TextView option = (TextView) options.getChildAt(i);
            option.setSelected(i == selected);
            option.setBackground(ripple(i == selected ? primary : tonal, 24));
            option.setTextColor(i == selected ? onPrimary : onTonal);
          }
        };
    for (int i = 0; i < 3; i++) {
      final int which = i;
      TextView opt = label(labels[i], 14, primary);
      opt.setGravity(Gravity.CENTER);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(42), 1);
      lp.setMargins(dp(3), 0, dp(3), 0);
      options.addView(opt, lp);
      opt.setOnClickListener(
          v -> {
            prefs.edit().putInt("idleAlign", which).apply();
            update.run();
          });
    }
    update.run();
    place(group, options, -2, 12, 8);
  }

  private void fuzzy(int i) {
    String key = Fuzzy.key(i), title = Fuzzy.labels[i];
    String[] parts = Fuzzy.directions[i].split(" → ");
    String[] options = {"关闭", Fuzzy.directions[i], parts[1] + " → " + parts[0], "双向互通"};
    LinearLayout r = row(title, null);
    r.setBackground(ripple(surface, 0));
    TextView state = text("", 13, primary);
    state.setMaxWidth(dp(120));
    state.setGravity(Gravity.END);
    r.addView(state, -2, -2);
    r.addView(icon(R.drawable.ic_keyboard_arrow_right, muted), dp(22), dp(22));
    Runnable redraw =
        () -> {
          int mode = prefs.getInt(key, prefs.getInt("fuzzy" + Fuzzy.legacy[i], 0));
          state.setText(options[mode]);
          state.setTextColor(mode == 0 ? muted : primary);
        };
    redraw.run();
    r.setOnClickListener(
        v -> {
          Dialog dialog = new Dialog(this);
          Window w = dialog.getWindow();
          dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
          LinearLayout sheet = box(true);
          sheet.setPadding(dp(16), dp(12), dp(16), dp(16));
          sheet.setBackground(round(surface, 28));
          View handle = new View(this);
          handle.setBackground(round(line, 3));
          LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(34), dp(5));
          lp.gravity = Gravity.CENTER_HORIZONTAL;
          sheet.addView(handle, lp);
          place(sheet, label(title, 22, ink), -2, 12, 20);
          int selected = prefs.getInt(key, prefs.getInt("fuzzy" + Fuzzy.legacy[i], 0));
          for (int k = 0; k < options.length; k++) {
            final int choice = k;
            TextView option = text(options[k], 16, k == selected ? onTonal : ink);
            option.setPadding(dp(18), dp(15), dp(18), dp(15));
            option.setBackground(ripple(k == selected ? tonal : surface, 24));
            option.setSelected(k == selected);
            if (k == selected)
              option.setCompoundDrawablesWithIntrinsicBounds(
                  null, null, getDrawable(R.drawable.ic_leaf_check).mutate(), null);
            option.setCompoundDrawableTintList(ColorStateList.valueOf(onTonal));
            option.setOnClickListener(
                item -> {
                  prefs.edit().putInt(key, choice).apply();
                  redraw.run();
                  dialog.dismiss();
                });
            place(sheet, option, -2, 0, k == 0 ? 14 : 4);
          }
          ScrollView holder = new ScrollView(this);
          holder.addView(sheet);
          dialog.setContentView(holder);
          w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
          w.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
          w.setLayout(
              Math.min(dp(560), getResources().getDisplayMetrics().widthPixels - dp(24)), -2);
          WindowManager.LayoutParams params = w.getAttributes();
          params.y = dp(12);
          w.setAttributes(params);
          dialog.show();
        });
  }

  private LinearLayout phraseList;

  private void editPhrase(int index) {
    startActivity(new Intent(this, PhraseEditor.class).putExtra("phraseIndex", index));
  }

  private void refreshPhrases() {
    if (phraseList == null) return;
    phraseList.removeAllViews();
    ArrayList<String> all = Actions.phrases(prefs.getString("phrases", ""));
    if (all.isEmpty()) place(phraseList, text("还没有常用语。添加时可以设置拼音或缩写。", 14, muted), -2, 2, 10);
    for (int i = 0; i < all.size(); i++) {
      int index = i;
      String item = all.get(i), code = Shortcuts.code(item);
      LinearLayout row = box(false);
      TextView title = text(Shortcuts.text(item) + (code.isEmpty() ? "" : "\n" + code), 15, ink);
      title.setMaxLines(4);
      title.setEllipsize(android.text.TextUtils.TruncateAt.END);
      flexible(row, title);
      for (boolean remove : new boolean[] {false, true}) {
        TextView action = label(remove ? "删除" : "编辑", 14, primary);
        action.setBackground(ripple(tonal, 20));
        action.setGravity(Gravity.CENTER);
        action.setOnClickListener(
            v -> {
              if (!remove) {
                editPhrase(index);
                return;
              }
              prompt()
                  .setTitle("删除这条常用语？")
                  .setMessage(Shortcuts.text(item))
                  .setNegativeButton("取消", null)
                  .setPositiveButton(
                      "删除",
                      (dialog, which) -> {
                        all.remove(index);
                        prefs.edit().putString("phrases", String.join("\n", all)).apply();
                        refreshPhrases();
                      })
                  .show();
            });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(54), dp(46));
        lp.leftMargin = dp(5);
        row.addView(action, lp);
      }
      place(phraseList, row, -2, 0, 12);
    }
  }

  private void phrases(boolean one) {
    if (!one) {
      section("短语列表", R.drawable.ic_chat_bubble_outline);
      group.setPadding(dp(14), dp(14), dp(14), dp(14));
      TextView add = button("新增短语");
      add.setOnClickListener(v -> editPhrase(-1));
      group.addView(add, -1, -2);
      phraseList = box(true);
      group.addView(phraseList, -1, -2);
      refreshPhrases();
      return;
    }
    ArrayList<String> all = Actions.phrases(prefs.getString("phrases", ""));
    int index = getIntent().getIntExtra("phraseIndex", -1);
    if (index >= all.size()) {
      finish();
      return;
    }
    String item = index < 0 ? "" : all.get(index);
    place(page, label(index < 0 ? "新增短语" : "编辑短语", 28, ink), -2, 4, 22);
    group = box(true);
    group.setPadding(dp(16), dp(18), dp(16), dp(18));
    group.setBackground(round(surface, 22));
    place(page, group, -2, 0, 20);
    EditText f = field("输入常用语", R.id.phrase_text);
    f.setSingleLine(true);
    f.setText(Shortcuts.text(item));
    group.addView(f, -1, -2);
    EditText trigger = field("可选，例如 dz 或 dizhi", R.id.phrase_code);
    trigger.setSingleLine(true);
    trigger.setInputType(
        android.text.InputType.TYPE_CLASS_TEXT
            | android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
    trigger.setText(Shortcuts.code(item));
    place(group, trigger, -2, 0, 12);
    place(group, text("输入拼音或缩写后，短语排在首位。九键可直接输入对应数字。留空则仅在常用语列表显示。", 14, muted), -2, 2, 12);
    TextView save = button("保存");
    place(group, save, -2, 0, 14);
    save.setOnClickListener(
        v -> {
          String value = f.getText().toString().trim().replaceAll("[\\t\\n\\r]+", " ");
          String code =
              trigger
                  .getText()
                  .toString()
                  .toLowerCase(java.util.Locale.ROOT)
                  .replaceAll("[ ']+", "");
          if (value.isEmpty()) {
            f.setError("请输入内容");
            return;
          }
          if (!code.matches("[a-z]{0,48}")) {
            trigger.setError("请使用最多 48 个英文字母");
            return;
          }
          String entry = code.isEmpty() ? value : code + "\t" + value;
          if (index < 0) all.add(entry);
          else all.set(index, entry);
          prefs.edit().putString("phrases", String.join("\n", all)).apply();
          finish();
        });
    f.requestFocus();
    f.setSelection(f.length());
    getWindow()
        .setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
  }

  private void tune(String key, String title, String unit, int low, int high, int initial) {
    tune(key, title, unit, low, high, initial, null);
  }

  private void tune(
      String key, String title, String unit, int low, int high, int initial, String tip) {
    LinearLayout r = row(title, tip);
    TextView badge = label("", 14, primary);
    r.addView(badge);
    SeekBar b = new MaterialSlider(this, primary, tonal);
    b.setContentDescription(title);
    b.setMin(low);
    b.setMax(high);
    b.setProgress(prefs.getInt(key, initial));

    Runnable update =
        () ->
            badge.setText(
                (key.equals("tipSecs") || key.equals("reselectHalf")) && b.getProgress() == high
                    ? "持续显示"
                    : key.equals("reselectHalf")
                        ? (b.getProgress() / 2f) + " 秒"
                        : key.endsWith("Slope")
                            ? (b.getProgress() / 10f) + " 倍"
                            : b.getProgress() + " " + unit);
    update.run();
    b.setOnSeekBarChangeListener(
        new SeekBar.OnSeekBarChangeListener() {
          public void onProgressChanged(SeekBar s, int n, boolean user) {
            update.run();
            if (user) prefs.edit().putInt(key, n).apply();
          }

          public void onStartTrackingTouch(SeekBar s) {}

          public void onStopTrackingTouch(SeekBar s) {}
        });
    place(group, b, dp(48), 4, 0);
    if (key.equals("tipSecs") || key.equals("reselectHalf")) {
      badge.setPadding(dp(10), dp(6), dp(10), dp(6));
      badge.setBackground(ripple(tonal, 20));
      badge.setOnClickListener(
          v ->
              prompt()
                  .setTitle(title)
                  .setItems(
                      new String[] {"5 秒", "15 秒", "30 秒", "60 秒", "180 秒", "持续显示"},
                      (d, i) -> {
                        int val =
                            i == 5
                                ? high
                                : new int[] {5, 15, 30, 60, 180}[i]
                                    * (key.equals("reselectHalf") ? 2 : 1);
                        b.setProgress(val);
                        prefs.edit().putInt(key, val).apply();
                      })
                  .show());
    }
  }

  @Override
  public void onCreate(Bundle state) {
    dark =
        (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
            == Configuration.UI_MODE_NIGHT_YES;
    setTheme(
        dark
            ? android.R.style.Theme_Material_NoActionBar
            : android.R.style.Theme_Material_Light_NoActionBar);
    super.onCreate(state);
    palette();
    prefs = getSharedPreferences("leaf", MODE_PRIVATE);
    migrateGestures(prefs);
    Window window = getWindow();
    window.setStatusBarColor(bg);
    window.setNavigationBarColor(bg);
    if (Build.VERSION.SDK_INT >= 30) {
      window.setDecorFitsSystemWindows(false);
      int bars =
          WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
              | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
      WindowInsetsController controller = window.getDecorView().getWindowInsetsController();
      if (controller != null) controller.setSystemBarsAppearance(dark ? 0 : bars, bars);
    } else if (!dark) {
      window
          .getDecorView()
          .setSystemUiVisibility(
              View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    }
    scroll = new ScrollView(this);
    scroll.setId(R.id.settings_scroll);
    scroll.setBackgroundColor(bg);
    LinearLayout content = box(true);
    content.setBackgroundColor(bg);
    nav = box(false);
    nav.setBackgroundColor(surface);
    content.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
    if (!(this instanceof PhraseEditor)) content.addView(nav, -1, -2);
    if (Build.VERSION.SDK_INT >= 30)
      content.setOnApplyWindowInsetsListener(
          (v, insets) -> {
            android.graphics.Insets edges =
                insets.getInsets(
                    WindowInsets.Type.systemBars()
                        | WindowInsets.Type.ime()
                        | WindowInsets.Type.displayCutout());
            boolean raised = edges.bottom > v.getPaddingBottom();
            v.setPadding(edges.left, edges.top, edges.right, edges.bottom);
            if (raised && insets.isVisible(WindowInsets.Type.ime()))
              v.post(
                  () -> {
                    View target = scroll.findFocus();
                    if (!(target instanceof EditText)) return;
                    int[] top = new int[2], field = new int[2];
                    scroll.getLocationInWindow(top);
                    target.getLocationInWindow(field);
                    int hidden =
                        field[1]
                            + target.getHeight()
                            + dp(12)
                            - (top[1] + scroll.getHeight() - scroll.getPaddingBottom());
                    if (hidden > 0)
                      scroll.scrollBy(
                          0,
                          Math.min(
                              hidden, Math.max(0, field[1] - top[1] - scroll.getPaddingTop())));
                  });
            return insets;
          });
    setContentView(content);
    if (this instanceof PhraseEditor) {
      page = box(true);
      page.setPadding(dp(16), dp(16), dp(16), dp(24));
      scroll.addView(page, -1, -2);
      phrases(true);
      return;
    }
    go(state == null ? 0 : state.getInt("tab", 0));
  }

  private static final int IMPORT = 61, BACKUP = 62, RESTORE = 63;
  private LinearLayout sources, personalInfo;
  private TextView report;
  private boolean importing;

  private void dictionaries() {
    section("外部词库", R.drawable.ic_view_module);
    LinearLayout add = row("导入词库", "TXT、Rime .dict.yaml、搜狗 .scel · 可多选");
    add.setBackground(ripple(surface, 0));
    add.addView(icon(R.drawable.ic_keyboard_arrow_right, primary), dp(24), dp(24));
    add.setOnClickListener(v -> chooseDocument(IMPORT));
    sources = box(true);
    group.addView(sources, -1, -2);
    report = text("", 13, muted);
    report.setTextIsSelectable(true);
    report.setText("每个文件最多 32 MiB。纯汉字可自动注音，多音字建议写明拼音。");
    place(group, report, -2, 18, 10);
    group.setPadding(0, 0, 0, dp(14));
    section("个人词库", R.drawable.ic_leaf_check);
    personalInfo = box(true);
    group.addView(personalInfo, -1, -2);
    toggle("newWords", "自动学习新词", "分次选完同一串拼音后记住组合。相邻词和英文新词需重复两次。仅保存在本机。", true);
    LinearLayout actions = box(false);
    TextView backup = button("备份词库"), restore = button("恢复备份");
    restore.setTextColor(onTonal);
    restore.setBackground(ripple(tonal, 24));
    backup.setOnClickListener(
        v ->
            prompt()
                .setTitle("导出本地备份")
                .setMessage("包含全部导入词库和启用状态、学习词、常用语、置顶和中英文调频记录。文件未加密，请保存到可信位置。不会备份剪贴板、输入统计和其他设置。")
                .setPositiveButton("选择位置", (d, w) -> chooseDocument(BACKUP))
                .setNegativeButton("取消", null)
                .show());
    restore.setOnClickListener(v -> chooseDocument(RESTORE));
    flexible(actions, backup);
    actions.addView(new View(this), dp(10), 1);
    flexible(actions, restore);
    place(group, actions, -2, 16, 6);
    group.setPadding(0, 0, 0, dp(16));
  }

  private void refreshSources() {
    if (sources == null || isDestroyed() || isFinishing()) return;
    WordStore store = WordStore.get(this);
    WordStore.io.execute(
        () -> {
          try {
            java.util.List<WordStore.Library> all = store.libraries();
            runOnUiThread(
                () -> {
                  if (isDestroyed() || isFinishing()) return;
                  sources.removeAllViews();
                  personalInfo.removeAllViews();
                  for (WordStore.Library lib : all) {
                    boolean personal = lib.id == 0;
                    LinearLayout item = box(false);
                    item.setPadding(dp(16), dp(10), dp(8), dp(10));
                    LinearLayout info = box(true);
                    TextView name = text(personal ? "已学习的新词" : lib.name, 15, ink);
                    name.setMaxLines(2);
                    name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
                    info.addView(name);
                    info.addView(
                        text(
                            lib.count + " 条" + (personal ? "" : lib.enabled ? " · 已启用" : " · 已停用"),
                            13,
                            muted));
                    flexible(item, info);
                    if (personal) {
                      info.setBackground(ripple(surface, 12));
                      info.addView(text("搜索、编辑或删除 ›", 13, primary));
                      info.setOnClickListener(
                          v -> new LearnedEditor(this, this::refreshSources).open());
                    }
                    if (!personal) {
                      Toggle toggle = new Toggle();
                      toggle.setChecked(lib.enabled);
                      toggle.setContentDescription(lib.name + " 启用");
                      toggle.setOnClickListener(
                          v -> {
                            toggle.setChecked(lib.enabled);
                            runTask(
                                "更新中…",
                                () -> {
                                  store.enable(lib.id, !lib.enabled);
                                  return lib.enabled ? "已停用" : "已启用";
                                });
                          });
                      item.addView(toggle, dp(54), dp(44));
                    }
                    TextView remove = label(personal ? "清空" : "删除", 14, primary);
                    remove.setGravity(Gravity.CENTER);
                    remove.setBackground(ripple(surface, 20));
                    remove.setOnClickListener(
                        v ->
                            prompt()
                                .setTitle(personal ? "清空学习词？" : "删除这个词库？")
                                .setMessage(
                                    personal ? "保留导入词库、常用语和调频记录。" : lib.name + "\n只删除应用内副本，保留原文件。")
                                .setPositiveButton(
                                    personal ? "清空" : "删除",
                                    (d, w) ->
                                        runTask(
                                            "处理中…",
                                            () -> {
                                              store.remove(lib.id);
                                              return personal ? "已清空学习词" : "已删除词库";
                                            }))
                                .setNegativeButton("取消", null)
                                .show());
                    item.addView(remove, dp(54), dp(48));
                    (personal ? personalInfo : sources).addView(item, -1, -2);
                  }
                });
          } catch (RuntimeException error) {
            runOnUiThread(() -> report.setText("读取词库失败，请检查可用空间"));
          }
        });
  }

  private void chooseDocument(int request) {
    if (importing) return;
    Intent intent =
        new Intent(request == BACKUP ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT);
    intent.addCategory(Intent.CATEGORY_OPENABLE);
    intent.setType(request == BACKUP ? "application/octet-stream" : "*/*");
    if (request == IMPORT) intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
    if (request == BACKUP)
      intent.putExtra(Intent.EXTRA_TITLE, "Leve-" + java.time.LocalDate.now() + ".leve");
    try {
      startActivityForResult(intent, request);
    } catch (ActivityNotFoundException ex) {
      report.setText("未找到系统文件选择器");
    }
  }

  private String fileName(android.net.Uri uri) {
    try (android.database.Cursor c =
        getContentResolver()
            .query(
                uri,
                new String[] {android.provider.OpenableColumns.DISPLAY_NAME},
                null,
                null,
                null)) {
      if (c != null && c.moveToFirst() && !c.isNull(0)) {
        String name = c.getString(0).replaceAll("\\p{Cntrl}", " ").trim();
        if (!name.isEmpty())
          return name.length() <= 220 ? name : name.substring(name.length() - 220);
      }
    } catch (RuntimeException ignored) {
    }
    return "导入词库";
  }

  private String importOne(android.net.Uri uri, String name) throws java.io.IOException {
    java.io.File local = java.io.File.createTempFile("lex-", ".data", getCacheDir());
    try {
      try (java.io.InputStream in = getContentResolver().openInputStream(uri);
          java.io.OutputStream out = new java.io.FileOutputStream(local)) {
        if (in == null) throw new java.io.IOException("无法读取文件");
        int total = 0, n;
        byte[] buf = new byte[32768];
        while ((n = in.read(buf)) != -1) {
          total += n;
          if (total > DictionaryReader.MAX_FILE) throw new java.io.IOException("文件超过 32 MiB");
          out.write(buf, 0, n);
        }
      }
      return WordStore.get(this).importFile(local, name);
    } finally {
      local.delete();
    }
  }

  private void runTask(String status, java.util.concurrent.Callable<String> work) {
    if (importing) {
      Toast.makeText(this, "词库操作进行中", Toast.LENGTH_SHORT).show();
      return;
    }
    importing = true;
    report.setText(status);
    Suggestions.sync();
    WordStore.io.execute(
        () -> {
          String message;
          try {
            message = work.call();
          } catch (Exception e) {
            message = "操作失败，请检查文件格式、权限和剩余空间";
          }
          final String result = message;
          runOnUiThread(
              () -> {
                importing = false;
                if (isFinishing() || isDestroyed()) return;
                report.setText(result);
                refreshSources();
                refreshPhrases();
                Toast.makeText(
                        this, result.length() > 70 ? "处理完成，请查看词库页结果" : result, Toast.LENGTH_LONG)
                    .show();
              });
        });
  }

  @Override
  protected void onActivityResult(int request, int result, Intent data) {
    super.onActivityResult(request, result, data);
    if (result != RESULT_OK || data == null || request < IMPORT || request > RESTORE) return;
    if (sources == null) go(1);
    WordStore store = WordStore.get(this);
    android.net.Uri uri = data.getData();
    if (request == IMPORT) {
      ArrayList<android.net.Uri> files = new ArrayList<>();
      if (data.getClipData() != null) {
        ClipData clip = data.getClipData();
        if (clip.getItemCount() > 50) {
          report.setText("每次最多选择 50 个文件");
          return;
        }
        for (int i = 0; i < clip.getItemCount(); i++) files.add(clip.getItemAt(i).getUri());
      } else if (uri != null) files.add(uri);
      runTask(
          "正在导入 " + files.size() + " 个文件…",
          () -> {
            StringBuilder summary = new StringBuilder();
            for (android.net.Uri file : files) {
              if (file == null || !"content".equals(file.getScheme())) continue;
              String name = fileName(file);
              summary.append(name).append(" · ");
              try {
                summary.append(importOne(file, name));
              } catch (java.io.IOException e) {
                summary.append("未导入，").append(e.getMessage() == null ? "文件格式错误" : e.getMessage());
              } catch (RuntimeException e) {
                summary.append("未导入，请检查文件及可用空间");
              }
              summary.append('\n');
            }
            return summary.toString().trim();
          });
    } else if (uri != null && "content".equals(uri.getScheme())) {
      if (request == BACKUP)
        runTask(
            "正在备份…",
            () -> {
              try (java.io.OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                if (out == null) throw new java.io.IOException();
                store.backup(out);
              }
              return "词库备份已保存";
            });
      else
        prompt()
            .setTitle("用备份替换现有词库？")
            .setMessage("当前导入词库、学习词、常用语、置顶与调频记录将被替换，建议先备份。其他设置保持不变。")
            .setNegativeButton("取消", null)
            .setPositiveButton(
                "替换并恢复",
                (d, w) ->
                    runTask(
                        "正在校验和恢复…",
                        () -> {
                          try (java.io.InputStream in = getContentResolver().openInputStream(uri)) {
                            if (in == null) throw new java.io.IOException();
                            return store.restore(in);
                          }
                        }))
            .show();
    }
  }

  private void learning() {
    section("候选词", R.drawable.ic_short_text);
    toggle("englishSuggestions", "英文单词补全", "保留直接上屏，点候选补齐单词", true);
    toggle("learning", "动态调频", "在本机记录选词偏好，九键、全拼和英文分别排序。关闭后暂停学习与重排。", true);
    LinearLayout reset = row("清除调频记录", "保留置顶、常用语和空闲栏统计");
    reset.addView(icon(R.drawable.ic_keyboard_arrow_right, muted), dp(22), dp(22));
    reset.setOnClickListener(
        v ->
            prompt()
                .setMessage("清除全部中英文选词偏好？")
                .setNegativeButton("取消", null)
                .setPositiveButton(
                    "清除",
                    (d, i) -> {
                      Suggestions.sync();
                      android.content.SharedPreferences storage = getSharedPreferences("rank", 0);
                      PersonalRank kept = new PersonalRank();
                      kept.load(storage.getString("entries", ""));
                      kept.clearScores();
                      storage.edit().putString("entries", kept.save()).apply();
                      prefs.edit().putLong("clearLearning", System.nanoTime()).apply();
                      Toast.makeText(this, "调频记录已清除", Toast.LENGTH_SHORT).show();
                    })
                .show());
  }

  private TextView inkChoice;
  private final android.content.SharedPreferences.OnSharedPreferenceChangeListener inkChange =
      (p, k) -> {
        if ("inkMode".equals(k) && inkChoice != null)
          inkChoice.setText(Handwriting.MODES[Handwriting.currentMode(p)]);
      };

  private void home() {
    inputCard();
    updateInputStatus();
    EditText test = field("尝试在此处输入内容", R.id.keyboard_test);
    test.setInputType(
        android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
    test.setHorizontallyScrolling(false);
    test.setMinLines(1);
    test.setMaxLines(6);
    test.setVerticalScrollBarEnabled(true);
    test.setBackground(round(surface, 18));
    place(page, test, -2, 0, 10);
    gestures();
    toggle("reselect", "删词后提供重选", "仅限中文模式，时长最右一档为持续显示", true);
    tune("reselectHalf", "重选显示时长", "秒", 2, 361, 13);
    section("手写识别", R.drawable.ic_pen);
    LinearLayout picker = row("识别模式", "轻量按笔画匹配，智能看整体字形，混合同时参考两者。手写板右侧可保留笔迹切换。");
    TextView chosen = button(Handwriting.MODES[Handwriting.currentMode(prefs)]);
    inkChoice = chosen;
    prefs.registerOnSharedPreferenceChangeListener(inkChange);
    picker.addView(chosen);
    View.OnClickListener selectMode =
        v ->
            prompt()
                .setTitle("手写识别模式")
                .setSingleChoiceItems(
                    new String[] {"轻量 · 笔画匹配", "智能 · 离线 PaddleOCR", "混合 · 字形与笔画"},
                    Handwriting.currentMode(prefs),
                    (d, i) -> {
                      if (!PaddleInk.AVAILABLE && i != 0) {
                        d.dismiss();
                        prompt().setTitle("需要全量版").setMessage(Handwriting.UPGRADE)
                            .setPositiveButton("知道了", null).show();
                        return;
                      }
                      prefs.edit().putInt("inkMode", i).apply();
                      chosen.setText(Handwriting.MODES[i]);
                      d.dismiss();
                    })
                .setNegativeButton("取消", null)
                .show();
    picker.setOnClickListener(selectMode);
    chosen.setOnClickListener(selectMode);
    section("键盘与工具栏", R.drawable.ic_keyboard);
    toggle("nineLeft", "横屏九键放左侧", "横竖屏分别记忆输入方式。横屏九键可点「换位」交换数字区与拼音区。", false);
    toggle("pairs", "自动配对符号", "输入左括号或中文左引号时补齐右半边", true);
    toggle("arrows", "显示左右光标键", "替换工具栏上的剪贴板和表情入口", false);
    toggle("codes", "显示九键编码", "在拼音旁显示按下的数字", false);
    section("拼音与候选", R.drawable.ic_translate);
    toggle("initials", "声母预测与简拼", "输入 l 预测「了」，输入 nh 预测「你好」，九键连按 4 可输入连续的「哈」", true);
    toggle("correct", "全拼纠错", "候选词下方的细线表示纠错或模糊音", true);
    link("模糊音", "前后鼻音、平翘舌音与易混声母", 4);
    section("剪贴板", R.drawable.ic_content_paste);
    LinearLayout history = toggle("history", "临时保存剪贴板历史", "仅保存在内存中", true);
    LinearLayout tip = toggle("clipTip", "快捷粘贴提示", "剪切或复制后显示在拼音栏", true);
    Runnable sync =
        () -> {
          boolean enabled = prefs.getBoolean("history", true);
          tip.setEnabled(enabled);
          tip.setAlpha(enabled ? 1f : .45f);
        };
    sync.run();
    history.setOnClickListener(
        v -> {
          Toggle t = (Toggle) history.getChildAt(1);
          t.toggle();
          prefs.edit().putBoolean("history", t.isChecked()).apply();
          sync.run();
        });
    tune("historyCount", "剪贴板历史上限", "条", 1, 100, 20);
    tune("tipSecs", "粘贴提示时长", "秒", 3, 181, 45);
  }

  static void migrateGestures(android.content.SharedPreferences p) {
    if (p.getBoolean("gestures14", false)) return;
    android.content.SharedPreferences.Editor e = p.edit();
    for (String prefix : new String[] {"delete.", "pre.", "clear."}) {
      e.putInt(prefix + "distance", p.getInt("distance", 44));
      e.putInt(prefix + "swipeDelay", p.getInt("swipeDelay", 65));
      e.putInt(prefix + "swipeSlope", p.getInt("swipeSlope", 18));
      e.putInt(prefix + "stepDp", p.getInt("stepDp", 15));
    }
    for (String key : new String[] {"emojiHold", "enterHold", "candidateHold"})
      e.putInt(key, p.getInt("holdMs", 420));
    e.putBoolean("gestures14", true).apply();
  }

  private void horizontal(String prefix, String title, String action, String step) {
    section(title, R.drawable.ic_swap_vert);
    tune(
        prefix + "distance",
        prefix.isEmpty() ? "滑动触发距离" : "触发距离",
        "dp",
        20,
        90,
        44,
        action + "。调大可减少误触。");
    tune(prefix + "swipeDelay", "最短滑动时间", "ms", 20, 200, 65, "从按下开始计时。调小后快速短划也容易触发。");
    tune(prefix + "swipeSlope", "方向要求", "", 11, 35, 18, "横向距离至少是纵向的几倍。越大越需要水平滑动。");
    if (step != null)
      tune(
          prefix + "stepDp",
          prefix.equals("delete.") ? "删除与恢复步长" : "连续移动步长",
          "dp",
          6,
          40,
          15,
          step + (prefix.equals("delete.") ? "。删得太快就调大。" : "。调小后同样距离能移动更多字。"));
  }

  private void sensitivity() {
    horizontal("", "移动正文光标", "在字母、数字分组或符号键上横滑多远才开始移动", "触发后每滑多远移动一字");
    horizontal("delete.", "退格左滑删除正文", "从退格键向左滑多远才删除第一个字", "每滑多远再删一字，右拉恢复也用这个值");
    tune("delete.edgeWidth", "边缘连续删除与恢复触发宽度", "dp", 16, 64, 36,
        "左右两侧各自的触发范围。滑到边缘停住仍不能连续删除或恢复时，可调大。");
    horizontal("pre.", "移动未上屏拼音光标", "开启拼音光标后，横滑多远开始移动", "每滑多远移动一个字母或九键编码");
    horizontal("clear.", "退格左滑清空拼音", "正在拼音输入时，从退格键左滑一次清空整串", null);
    section("上滑输入副字符", R.drawable.ic_swap_vert);
    tune("upMs", "上滑最短时间", "ms", 30, 260, 105, "快速连打时容易误出数字，可以调大。");
    tune("upDp", "上滑触发距离", "dp", 16, 90, 44, "九键上滑输数字，全键上滑输键帽上的符号或数字。");
    tune("upSlope", "上滑方向要求", "", 14, 35, 19, "纵向距离至少是横向的几倍。调大可减少斜滑误触。");
    section("长按时间", R.drawable.ic_swap_vert);
    tune("holdMs", "字符选择条", "ms", 250, 850, 420, "按住字母键或九键多久后展开备选字符。");
    tune("emojiHold", "表情肤色", "ms", 250, 850, 420, "按住支持变体的表情多久后选择肤色。");
    tune("enterHold", "发送键换行", "ms", 250, 850, 420, "单击会发送时，按住多久后改为插入换行。");
    tune("candidateHold", "候选词菜单", "ms", 250, 850, 420, "按住候选多久后显示置顶、调频等操作。");
  }

  private void about() {
    idleEditor();
    TextView licenses = button("开源许可与致谢");
    licenses.setOnClickListener(v -> LicenseViewer.show(this));
    place(page, licenses, -2, 0, 24);
    TextView version = text("青叶输入法   ·   Leve " + BuildConfig.VERSION_NAME + (PaddleInk.AVAILABLE ? " Full" : " Lite"), 13, muted);
    version.setGravity(Gravity.CENTER);
    place(page, version, -2, 0, 26);
  }
}
