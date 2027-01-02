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

final class ToolPanels {
  private final Leaf ime;

  ToolPanels(Leaf ime) {
    this.ime = ime;
  }

  LinearLayout extra;

  TextView action(String title, Runnable run) {
    TextView b = ime.surfaceUi.label(title, 16, ime.ink);
    b.setBackground(ime.surfaceUi.shape(ime.tint, 16));
    b.setOnClickListener(v -> run.run());
    return b;
  }

  void cell(LinearLayout row, TextView b) {
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
    p.setMargins(ime.dp(2), ime.dp(2), ime.dp(2), ime.dp(2));
    row.addView(b, p);
  }

  void entry(LinearLayout col, String title, Runnable run) {
    TextView b = action(title, run);
    b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
    b.setPadding(ime.dp(14), 0, ime.dp(10), 0);
    b.setEllipsize(android.text.TextUtils.TruncateAt.END);
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, ime.dp(43));
    p.setMargins(ime.dp(3), ime.dp(2), ime.dp(3), ime.dp(2));
    col.addView(b, p);
  }

  void closeExtra() {
    if (extra != null) {
      ime.gestures.closePalette();
      ime.board.removeView(extra);
      extra = null;
      ime.keys.setVisibility(View.VISIBLE);
      ime.surfaceUi.showCanvas(true);
    }
  }

  LinearLayout page(String title) {
    closeExtra();
    ime.candidates.collapse();
    extra = ime.surfaceUi.line();
    extra.setOrientation(LinearLayout.VERTICAL);
    LinearLayout header = ime.surfaceUi.line();
    headerBar = header;
    extra.addView(header, -1, ime.dp(40));
    header.addView(action("返回", this::closeExtra), ime.dp(64), -1);
    header.addView(
        ime.surfaceUi.label(title, 16, ime.accent), new LinearLayout.LayoutParams(0, -1, 1));
    header.addView(action("⌫", () -> ime.composing.tap("⌫")), ime.dp(64), -1);
    LinearLayout body = ime.surfaceUi.line();
    extra.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
    ime.keys.setVisibility(View.GONE);
    ime.surfaceUi.showCanvas(false);
    ime.board.addView(extra, -1, ime.layoutUi.rowHeight() * 4);
    return body;
  }

  LinearLayout column(LinearLayout parent, int width) {
    ScrollView view = new ScrollView(ime);
    LinearLayout list = ime.surfaceUi.line();
    list.setOrientation(LinearLayout.VERTICAL);
    view.addView(list, -1, -2);
    parent.addView(view, new LinearLayout.LayoutParams(width, -1, width == 0 ? 1 : 0));
    return list;
  }

  void pages(boolean emoji) {
    LinearLayout body = page(emoji ? "表情" : "更多符号");
    LinearLayout tabs = column(body, ime.dp(76)), grid = column(body, 0);
    String[] names = emoji ? Pages.emojiNames : Pages.names,
        values = emoji ? Pages.emoji : Pages.values;
    for (int i = 0; i < names.length; i++) {
      final int index = i;
      entry(
          tabs,
          names[i],
          () -> {
            for (int k = 0; k < tabs.getChildCount(); k++) {
              TextView tab = (TextView) tabs.getChildAt(k);
              tab.setBackground(ime.surfaceUi.shape(k == index ? ime.accent : ime.tint, 15));
              tab.setTextColor(k == index ? ime.surface : ime.ink);
            }
            grid.removeAllViews();
            ((View) grid.getParent()).scrollTo(0, 0);
            int cols =
                values[index].contains("http")
                    ? 3
                    : Math.min(
                        9,
                        Math.max(4, (ime.board.getWidth() - ime.dp(82)) / ime.dp(emoji ? 46 : 40)));
            LinearLayout r = null;
            int n = 0;
            for (String value : Pages.items(values[index])) {
              if (n++ % cols == 0) {
                r = ime.surfaceUi.line();
                r.setGravity(Gravity.START);
                r.setWeightSum(cols);
                grid.addView(r, -1, ime.dp(46));
              }
              TextView b = action(value, () -> ime.symbol(value));
              if (!emoji) ime.gestures.symbolTouch(b);
              else if (Symbols.skin(value)) ime.gestures.skinTouch(b, value);
              b.setBackground(ime.surfaceUi.shape(ime.key, 12));
              b.setAutoSizeTextTypeUniformWithConfiguration(10, emoji ? 25 : 21, 1, 2);
              cell(r, b);
            }
          });
    }
    tabs.getChildAt(0).performClick();
  }

  void settings(boolean phrases) {
    ime.startActivity(
        new android.content.Intent(ime, Setup.class)
            .putExtra("phrases", phrases)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
  }

  LinearLayout headerBar;

  void headerButton(String title, Runnable fn) {
    TextView button = (TextView) headerBar.getChildAt(2);
    button.setText(title);
    button.setOnClickListener(v -> fn.run());
    button.setBackground(ime.surfaceUi.shape(ime.accent, 20));
    button.setTextColor(ime.surface);
  }

  void menu(String title, String[] texts, Runnable... actions) {
    LinearLayout box = page(title);
    box.setOrientation(LinearLayout.VERTICAL);
    boolean config = title.equals("快捷设置");
    int[] icons =
        config
            ? new int[] {
              R.drawable.ic_swap_vert,
              R.drawable.ic_translate,
              R.drawable.ic_chat_bubble_outline,
              R.drawable.ic_code,
              R.drawable.ic_content_paste,
              R.drawable.ic_emoji_emotions,
              R.drawable.ic_format_quote,
              R.drawable.ic_settings
            }
            : new int[] {
              R.drawable.ic_dialpad,
              R.drawable.ic_keyboard,
              R.drawable.ic_text_fields,
              R.drawable.ic_view_module,
              R.drawable.ic_format_quote,
              R.drawable.ic_emoji_emotions,
              R.drawable.ic_functions,
              R.drawable.ic_pen
            };
    headerBar.getChildAt(2).setVisibility(View.INVISIBLE);
    boolean compact = ime.layoutUi.rowHeight() < ime.dp(47);
    box.setPadding(ime.dp(5), 0, ime.dp(5), ime.dp(3));
    for (int i = 0; i < 2; i++) {
      LinearLayout row = ime.surfaceUi.line();
      box.addView(row, new LinearLayout.LayoutParams(-1, 0, 1));
      for (int j = 0; j < 4; j++) {
        int k = i * 4 + j;
        boolean selected =
            config
                ? k == 6 && !asciiPunct()
                : k
                    == (ime.layoutUi.numbers
                        ? 3
                        : ime.symbols
                            ? 4
                            : ime.english ? 2 : ime.hand.active() ? 7 : ime.layoutUi.nine ? 0 : 1);
        LinearLayout tile = ime.surfaceUi.line();
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setBackground(
            new RippleDrawable(
                android.content.res.ColorStateList.valueOf(ime.tint),
                ime.surfaceUi.shape(selected ? ime.tint : ime.key, 18),
                null));
        ImageView image = new ImageView(ime);
        image.setImageResource(icons[k]);
        image.setColorFilter(ime.accent);
        int size = ime.dp(compact ? 18 : 24);
        tile.addView(image, size, size);
        TextView caption = ime.surfaceUi.label(texts[k], 13, selected ? ime.accent : ime.ink);
        caption.setAutoSizeTextTypeUniformWithConfiguration(10, 13, 1, 2);
        tile.addView(caption, -1, ime.dp(compact ? 17 : 23));
        tile.setOnClickListener(v -> actions[k].run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -1, 1);
        params.setMargins(ime.dp(4), ime.dp(compact ? 2 : 5), ime.dp(4), ime.dp(compact ? 2 : 5));
        row.addView(tile, params);
      }
    }
  }

  boolean asciiPunct() {
    return ime.preference("asciiPunct", ime.english);
  }

  void quick() {
    menu(
        "快捷设置",
        new String[] {
          "键盘高度",
          ime.preference("traditional", false) ? "繁體中文" : "简体中文",
          "常用语",
          "Unicode",
          "剪贴板",
          "表情",
          asciiPunct() ? "英文标点" : "中文标点",
          "软件设置"
        },
        this::heightPage,
        () -> flip("traditional", false),
        this::phrases,
        () -> lookup(true),
        ime.clipStore::clips,
        () -> pages(true),
        () -> {
          ime.prefs().edit().putBoolean("asciiPunct", !asciiPunct()).apply();
          ime.layoutUi.layout();
          ime.composing.refresh();
          quick();
        },
        () -> settings(false));
  }

  void flip(String id, boolean fallback) {
    ime.prefs().edit().putBoolean(id, !ime.preference(id, fallback)).apply();
    quick();
  }

  void chooseLayout(boolean nineKeys, boolean latin) {
    chooseLayout(nineKeys, latin, false);
  }

  void chooseLayout(boolean nineKeys, boolean latin, boolean hand) {
    ime.hand.reset();
    ime.hand.selected = hand;
    ime.layoutUi.nine = nineKeys;
    ime.english = latin;
    ime.layoutUi.rememberMode();
    ime.symbols = ime.layoutUi.numbers = false;
    ime.gestures.shift.reset();
    ime.layoutUi.layout();
    ime.composing.refresh();
  }

  void layouts() {
    menu(
        "键盘布局",
        new String[] {"中文九键", "中文全键", "英文", "数字", "符号", "表情", "更多符号", "手写"},
        () -> chooseLayout(true, false),
        () -> chooseLayout(false, false),
        () -> chooseLayout(ime.layoutUi.nine, true),
        () -> ime.layoutUi.mode("123"),
        () -> ime.layoutUi.mode("符"),
        () -> pages(true),
        () -> pages(false),
        () -> chooseLayout(ime.layoutUi.nine, false, true));
  }

  void lookup(boolean code) {
    LinearLayout box = page(code ? "Unicode 码位" : "符号与表情搜索");
    box.setOrientation(LinearLayout.VERTICAL);
    TextView title = (TextView) headerBar.getChildAt(1);
    title.setAutoSizeTextTypeUniformWithConfiguration(11, 16, 1, 2);
    StringBuilder q = new StringBuilder();
    HorizontalScrollView results = new HorizontalScrollView(ime);
    LinearLayout items = ime.surfaceUi.line();
    results.addView(items);
    box.addView(results, new LinearLayout.LayoutParams(-1, 0, 1.2f));
    Runnable update =
        () -> {
          items.removeAllViews();
          results.scrollTo(0, 0);
          String text = q.toString();
          title.setText(code ? "U+" + text : text.isEmpty() ? "输入拼音或英文" : text);
          if (code) {
            String glyph = Symbols.unicode(text);
            if (!glyph.isEmpty())
              items.addView(
                  action(
                      glyph + "   插入",
                      () -> {
                        ime.composing.commit(glyph);
                        closeExtra();
                      }),
                  ime.dp(144),
                  -1);
            else
              items.addView(ime.surfaceUi.label("输入十六进制码位，例如 1F600", 14, ime.ink), ime.dp(260), -1);
          } else {
            Symbols data = ime.names;
            List<String> found = data == null ? Collections.emptyList() : data.search(text);
            if (found.isEmpty())
              items.addView(
                  ime.surfaceUi.label(
                      data == null
                          ? "索引加载中"
                          : text.isEmpty() ? "试试 aixin、jiantou 或 smile" : "没有匹配的结果",
                      14,
                      ime.ink),
                  ime.dp(256),
                  -1);
            for (String g : found) {
              TextView t =
                  action(
                      g,
                      () -> {
                        ime.symbol(g);
                        closeExtra();
                      });
              if (Symbols.skin(g)) ime.gestures.skinTouch(t, g);
              t.setTextSize(21);
              t.setPadding(ime.dp(12), 0, ime.dp(12), 0);
              t.setMinWidth(ime.dp(52));
              items.addView(t, -2, -1);
            }
          }
        };
    headerButton(
        "⌫",
        () -> {
          if (q.length() > 0) q.setLength(q.length() - 1);
          update.run();
        });
    for (String letters :
        (code
            ? new String[] {"012345", "6789A", "BCDEF"}
            : new String[] {"qwertyuiop", "asdfghjkl", "zxcvbnm"})) {
      LinearLayout r = ime.surfaceUi.line();
      box.addView(r, new LinearLayout.LayoutParams(-1, 0, 1));
      for (char c : letters.toCharArray()) {
        TextView b =
            action(
                "" + c,
                () -> {
                  if (q.length() < (code ? 6 : 32)) q.append(c);
                  update.run();
                });
        b.setBackground(ime.surfaceUi.shape(ime.key, 10));
        cell(r, b);
      }
    }
    update.run();
  }

  void phraseEditor(int index) {
    ime.startActivity(
        new android.content.Intent(ime, PhraseEditor.class)
            .putExtra("phraseIndex", index)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
  }

  void phrases() {
    LinearLayout list = column(page("常用语"), 0);
    headerButton("新增", () -> phraseEditor(-1));
    ArrayList<String> all = Actions.phrases(ime.prefs().getString("phrases", ""));
    if (all.isEmpty()) entry(list, "添加第一条常用语", () -> phraseEditor(-1));
    for (int j = 0; j < all.size(); j++) {
      int index = j;
      String text = Shortcuts.text(all.get(j));
      LinearLayout r = ime.surfaceUi.line();
      list.addView(r, -1, ime.dp(52));
      r.setPadding(ime.dp(5), ime.dp(4), ime.dp(5), ime.dp(4));
      TextView value =
          action(
              text,
              () -> {
                ime.composing.commit(text);
                closeExtra();
              });
      value.setEllipsize(android.text.TextUtils.TruncateAt.END);
      value.setBackground(ime.surfaceUi.shape(ime.key, 12));
      r.addView(value, new LinearLayout.LayoutParams(0, -1, 1));
      LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(ime.dp(55), -1);
      gap.setMargins(ime.dp(8), 0, ime.dp(8), 0);
      r.addView(action("编辑", () -> phraseEditor(index)), gap);
      TextView remove = action("删除", () -> {});
      r.addView(remove, ime.dp(55), -1);
      remove.setOnClickListener(
          v -> {
            if (!remove.getText().toString().equals("确认")) {
              remove.setText("确认");
              return;
            }
            all.remove(index);
            ime.prefs().edit().putString("phrases", String.join("\n", all)).apply();
            phrases();
          });
    }
  }

  void heightPage() {
    LinearLayout body = page("键盘高度");
    body.setOrientation(LinearLayout.VERTICAL);
    SeekBar portrait = heightSlider(body, false);
    SeekBar landscape = heightSlider(body, true);
    headerBar.removeViewAt(headerBar.getChildCount() - 1);
    headerBar.addView(action("应用", () -> {
      ime.prefs().edit()
          .putInt("portraitHeight", portrait.getProgress())
          .putInt("landscapeHeight", landscape.getProgress())
          .apply();
      ime.layoutUi.layout();
      ime.composing.refresh();
    }), ime.dp(64), -1);
  }

  private SeekBar heightSlider(LinearLayout body, boolean landscape) {
    LinearLayout line = ime.surfaceUi.line();
    body.addView(line, new LinearLayout.LayoutParams(-1, 0, 1));
    String name = landscape ? "横屏" : "竖屏";
    TextView label = ime.surfaceUi.label(name, 16,
        landscape == ime.layoutUi.landscape() ? ime.accent : ime.ink);
    line.addView(label, ime.dp(58), -1);
    SeekBar slider = new MaterialSlider(ime, ime.accent, ime.tint);
    slider.setContentDescription(name + "键盘高度");
    slider.setMin(80);
    slider.setMax(130);
    slider.setProgress(ime.layoutUi.heightPercent(landscape));
    line.addView(slider, new LinearLayout.LayoutParams(0, -1, 1));
    TextView info = ime.surfaceUi.label(slider.getProgress() + "%", 15, ime.ink);
    line.addView(info, ime.dp(64), -1);
    slider.setOnSeekBarChangeListener(
        new SeekBar.OnSeekBarChangeListener() {
          public void onProgressChanged(SeekBar s, int n, boolean user) {
            info.setText(n + "%");
          }

          public void onStartTrackingTouch(SeekBar s) {}

          public void onStopTrackingTouch(SeekBar s) {}
        });
    return slider;
  }
}
