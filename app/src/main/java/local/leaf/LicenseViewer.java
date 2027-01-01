// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import android.app.*;
import android.widget.*;
import java.io.*;
import java.util.*;

final class LicenseViewer {
  static void show(Setup activity) {
    try {
      List<String> names = new ArrayList<>();
      names.add("THIRD_PARTY_NOTICES.txt");
      for (String file : activity.getAssets().list("")) {
        if (file.toLowerCase(Locale.ROOT).endsWith(".txt")
            && !file.startsWith("ST")
            && !names.contains(file)) names.add(file);
      }
      activity
          .prompt()
          .setTitle("Leve · 开源许可与致谢")
          .setItems(names.toArray(new String[0]), (d, index) -> read(activity, names.get(index)))
          .show();
    } catch (IOException ex) {
      error(activity);
    }
  }

  private static void read(Setup activity, String name) {
    try (BufferedReader in =
        new BufferedReader(new InputStreamReader(activity.getAssets().open(name), "UTF-8"))) {
      StringBuilder text = new StringBuilder();
      String line;
      while ((line = in.readLine()) != null) text.append(line).append('\n');
      TextView content = new TextView(activity);
      content.setText(text);
      content.setTextIsSelectable(true);
      int margin = Math.round(20 * activity.getResources().getDisplayMetrics().density);
      content.setPadding(margin, margin, margin, margin);
      ScrollView scroll = new ScrollView(activity);
      scroll.addView(content);
      activity.prompt().setTitle(name).setView(scroll).setPositiveButton("关闭", null).show();
    } catch (IOException ex) {
      error(activity);
    }
  }

  private static void error(Setup activity) {
    Toast.makeText(activity, "无法读取许可文件", Toast.LENGTH_SHORT).show();
  }
}
