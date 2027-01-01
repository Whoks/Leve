// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import android.app.AlertDialog;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.List;

final class LearnedEditor {
  final Setup host;
  final WordStore db;
  final Runnable changed;
  AlertDialog dialog;
  EditText query;
  LinearLayout rows;
  ScrollView scroll;
  int offset, token;

  LearnedEditor(Setup s, Runnable r) {
    host = s;
    db = WordStore.get(s);
    changed = r;
  }

  int dp(int n) {
    return Math.round(n * host.getResources().getDisplayMetrics().density);
  }

  LinearLayout column() {
    LinearLayout v = new LinearLayout(host);
    v.setOrientation(LinearLayout.VERTICAL);
    return v;
  }

  EditText input(String hint, String initial) {
    EditText e = new EditText(host);
    e.setSingleLine();
    e.setHint(hint);
    e.setText(initial);
    e.setTextSize(16);
    e.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
    e.setFilters(new InputFilter[] {new InputFilter.LengthFilter(96)});
    return e;
  }

  void open() {
    LinearLayout body = column();
    body.setPadding(dp(18), dp(8), dp(18), 0);
    query = input("搜词、拼音或九键编码", "");
    body.addView(query);
    scroll = new ScrollView(host);
    rows = column();
    scroll.addView(rows);
    body.addView(
        scroll, -1, Math.min(dp(370), host.getResources().getDisplayMetrics().heightPixels / 2));
    dialog = host.prompt().setTitle("已学习的新词").setView(body).setNegativeButton("完成", null).create();
    dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    dialog.show();
    query.addTextChangedListener(
        new TextWatcher() {
          public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

          public void onTextChanged(CharSequence s, int a, int b, int c) {}

          public void afterTextChanged(Editable s) {
            offset = 0;
            load();
          }
        });
    load();
  }

  void load() {
    int ticket = ++token, page = offset;
    String term = query.getText().toString();
    query.postDelayed(
        () -> {
          if (ticket != token || !dialog.isShowing()) return;
          WordStore.io.execute(
              () -> {
                try {
                  List<WordStore.Learned> list = db.search(term, page);
                  host.runOnUiThread(
                      () -> {
                        if (ticket != token || !dialog.isShowing()) return;
                        if (list.isEmpty() && page > 0) {
                          offset -= 40;
                          load();
                          return;
                        }
                        rows.removeAllViews();
                        scroll.scrollTo(0, 0);
                        if (page > 0)
                          line(
                              "上一页",
                              () -> {
                                offset -= 40;
                                load();
                              });
                        if (list.isEmpty()) line("没有找到学习词", null);
                        for (WordStore.Learned w : list.subList(0, Math.min(40, list.size())))
                          line(w.word + "   ·   " + (w.py.isEmpty() ? "英文" : w.py), () -> edit(w));
                        if (list.size() > 40)
                          line(
                              "下一页",
                              () -> {
                                offset += 40;
                                load();
                              });
                      });
                } catch (RuntimeException e) {
                  host.runOnUiThread(() -> Toast.makeText(host, "读取失败", Toast.LENGTH_SHORT).show());
                }
              });
        },
        120);
  }

  void line(String s, Runnable click) {
    TextView v = new TextView(host);
    v.setText(s);
    v.setTextSize(16);
    v.setMinHeight(dp(52));
    v.setGravity(Gravity.CENTER_VERTICAL);
    v.setPadding(dp(6), dp(8), dp(6), dp(8));
    if (click != null) {
      v.setBackgroundResource(android.R.drawable.list_selector_background);
      v.setOnClickListener(a -> click.run());
    }
    rows.addView(v, -1, -2);
  }

  void edit(WordStore.Learned w) {
    LinearLayout body = column();
    body.setPadding(dp(20), dp(8), dp(20), 0);
    EditText word = input("词条", w.word), py = input("中文拼音用空格分隔，英文留空", w.py);
    body.addView(word);
    body.addView(py);
    AlertDialog d =
        host.prompt()
            .setTitle("编辑学习词")
            .setView(body)
            .setNegativeButton("取消", null)
            .setNeutralButton("删除", null)
            .setPositiveButton("保存", null)
            .show();
    d.getButton(-1)
        .setOnClickListener(v -> save(d, w, word.getText().toString(), py.getText().toString()));
    d.getButton(-3)
        .setOnClickListener(
            v ->
                host.prompt()
                    .setMessage("删除学习词「" + w.word + "」？")
                    .setNegativeButton("取消", null)
                    .setPositiveButton("删除", (a, b) -> save(d, w, null, null))
                    .show());
  }

  void save(AlertDialog d, WordStore.Learned w, String word, String py) {
    d.getButton(-1).setEnabled(false);
    d.getButton(-3).setEnabled(false);
    WordStore.io.execute(
        () -> {
          try {
            db.change(w, word, py);
            host.runOnUiThread(
                () -> {
                  if (host.isDestroyed()) return;
                  if (word == null || !w.word.equals(word.trim())) Suggestions.forget(host, w.word);
                  d.dismiss();
                  changed.run();
                  load();
                });
          } catch (Exception ex) {
            host.runOnUiThread(
                () -> {
                  d.getButton(-1).setEnabled(true);
                  d.getButton(-3).setEnabled(true);
                  Toast.makeText(
                          host,
                          ex instanceof java.io.IOException ? ex.getMessage() : "保存失败",
                          Toast.LENGTH_LONG)
                      .show();
                });
          }
        });
  }
}
