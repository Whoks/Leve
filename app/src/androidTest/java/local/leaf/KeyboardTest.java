// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import static org.junit.Assert.*;

import android.app.Instrumentation;
import android.content.*;
import android.os.Build;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.*;
import org.junit.*;

/** Isolated emulator only. Exercises the actual IME window via Android's input dispatcher. */
public class KeyboardTest {
  final Instrumentation inst = InstrumentationRegistry.getInstrumentation();
  final Context context = inst.getTargetContext();
  final UiDevice device = UiDevice.getInstance(inst);
  Setup setup;
  EditText field;

  @Before
  public void launch() throws Exception {
    Assume.assumeTrue(
        Build.MODEL.contains("sdk")
            || Build.HARDWARE.startsWith("ranchu")
            || Build.FINGERPRINT.contains("generic"));
    String ime = new ComponentName(context, Leaf.class).flattenToShortString();
    device.executeShellCommand("ime enable " + ime);
    device.executeShellCommand("ime set " + ime);
    context
        .getSharedPreferences("leaf", 0)
        .edit()
        .putLong("clearLearning", System.nanoTime())
        .putBoolean("idleEnabled", true)
        .putString("idleSource", "@tap n = add(n,1)\nLeaf{total}-{n}")
        .putLong("idleReset", System.nanoTime())
        .putBoolean("history", false)
        .putBoolean("clipTip", true)
        .putBoolean("portraitModeNine", true)
        .putBoolean("portraitModeHand", false)
        .putBoolean("portraitModeLatin", false)
        .putBoolean("landscapeModeNine", false)
        .putBoolean("landscapeModeHand", false)
        .putBoolean("landscapeModeLatin", false)
        .putBoolean("nineLeft", false)
        .putBoolean("expandedInk", false)
        .remove("dismissedClip")
        .commit();
    context.getSharedPreferences("idleState", 0).edit().clear().commit();
    setup =
        (Setup)
            inst.startActivitySync(
                new Intent(context, Setup.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    inst.waitForIdleSync();
    device.waitForIdle(1200);
    field = setup.findViewById(R.id.keyboard_test);
  }

  @Test
  public void symbolCursor() {
    inst.runOnMainSync(
        () -> {
          field.setText("abcdefghij");
          field.setSelection(9);
        });
    open();
    find(By.desc("符")).click();
    android.graphics.Point p = find(By.desc("=")).getVisibleCenter();
    device.swipe(p.x, p.y, p.x - 200, p.y, 30);
    device.waitForIdle();
    inst.runOnMainSync(
        () -> {
          assertEquals("abcdefghij", field.getText().toString());
          assertTrue(field.getSelectionStart() < 9);
        });
    find(By.desc("更多")).click();
    inst.runOnMainSync(() -> field.setSelection(9));
    android.graphics.Point grid = find(By.text("：")).getVisibleCenter();
    device.swipe(grid.x, grid.y, grid.x - 200, grid.y, 30);
    device.waitForIdle();
    inst.runOnMainSync(
        () -> {
          assertEquals("abcdefghij", field.getText().toString());
          assertTrue(field.getSelectionStart() < 9);
        });
    find(By.text("返回")).click();
    find(By.desc("=")).click();
    device.waitForIdle();
    inst.runOnMainSync(() -> assertTrue(field.getText().toString().contains("=")));
  }

  @Test
  public void pinMenu() {
    open();
    find(By.desc("MNO")).click();
    find(By.desc("GHI")).click();
    find(By.text("米")).longClick();
    find(By.text("置顶候选词")).click();
    assertTrue(device.wait(Until.gone(By.text("置顶候选词")), 3000));
    // The strip is rebuilt asynchronously. Compare bounds only within a live generation.
    long deadline = android.os.SystemClock.uptimeMillis() + 5000;
    boolean promoted = false;
    do {
      try {
        device.waitForIdle(500);
        UiObject2 first = device.findObject(By.text("米")), second = device.findObject(By.text("你"));
        promoted =
            first != null
                && second != null
                && first.getVisibleCenter().x < second.getVisibleCenter().x;
      } catch (StaleObjectException replaced) {
        continue;
      }
    } while (!promoted && android.os.SystemClock.uptimeMillis() < deadline);
    assertTrue(promoted);
    find(By.text("米")).longClick();
    find(By.text("取消置顶")).click();
    assertTrue(device.wait(Until.gone(By.text("取消置顶")), 3000));
    device.waitForIdle();
    find(By.text("米")).longClick();
    find(By.text("重置此词调频")).click();
    inst.runOnMainSync(() -> assertEquals("", field.getText().toString()));
    find(By.desc("重输")).click();
  }

  @Test
  public void manageLearned() throws Exception {
    WordStore db = WordStore.get(context);
    WordStore.io
        .submit(
            () -> {
              db.learn("青叶猫", "qing ye mao", 2);
              WordStore.Learned w = db.learned("青叶猫", "qing ye mao");
              assertNotNull(w);
              db.change(w, "青叶狗", "qing ye gou");
              assertNull(db.learned("青叶猫", "qing ye mao"));
              assertEquals("青叶狗", db.search("qingyegou", 0).get(0).word);
              return true;
            })
        .get();
    find(By.text("词库")).click();
    find(By.text("已学习的新词")).click();
    find(By.textContains("青叶狗")).click();
    find(By.text("删除")).click();
    find(By.textContains("删除学习词"));
    find(By.res("android", "button1").text("删除")).click();
    device.waitForIdle();
    assertNull(db.learned("青叶狗", "qing ye gou"));
  }

  @Test
  public void idlePositionsAndMigration() {
    inst.runOnMainSync(
        () -> {
          IdleText view = new IdleText(setup, android.graphics.Color.BLACK);
          view.setGravity(IdleBar.gravity(2));
          view.showTemplate(
              new IdleTemplate("@left AAA\n@center BBB\n@right CCC"),
              new IdleTemplate.Frame(java.time.ZonedDateTime.now(), 1),
              false);
          view.measure(
              android.view.View.MeasureSpec.makeMeasureSpec(600, 1073741824),
              android.view.View.MeasureSpec.makeMeasureSpec(90, 1073741824));
          view.layout(0, 0, 600, 90);
          android.graphics.Bitmap bm =
              android.graphics.Bitmap.createBitmap(
                  600, 90, android.graphics.Bitmap.Config.ARGB_8888);
          view.draw(new android.graphics.Canvas(bm));
          boolean[] regions = new boolean[5];
          for (int x = 0; x < 600; x++)
            for (int y = 0; y < 90; y++) if (bm.getPixel(x, y) != 0) regions[x / 120] = true;
          assertArrayEquals(new boolean[] {true, false, true, false, true}, regions);
          SharedPreferences old = context.getSharedPreferences("migrationTest", 0);
          old.edit().clear().putInt("distance", 62).putInt("stepDp", 31).apply();
          Setup.migrateGestures(old);
          old.edit().putInt("stepDp", 10).apply();
          Setup.migrateGestures(old);
          assertEquals(31, old.getInt("delete.stepDp", 0));
          assertEquals(62, old.getInt("pre.distance", 0));
        });
  }

  private void touch(long start, int action, int x, int y) {
    android.view.MotionEvent e =
        android.view.MotionEvent.obtain(
            start, android.os.SystemClock.uptimeMillis(), action, x, y, 0);
    e.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
    inst.sendPointerSync(e);
    e.recycle();
  }

  @Test
  public void fastEdgeDwell() {
    SharedPreferences prefs = context.getSharedPreferences("leaf", 0);
    int old = prefs.getInt("delete.swipeDelay", 65);
    prefs.edit().putInt("delete.swipeDelay", 200).commit();
    try {
      String data = java.util.Collections.nCopies(12, "abcdefghij").toString();
      inst.runOnMainSync(() -> {
        field.setText(data);
        field.setSelection(data.length());
      });
      open();
      android.graphics.Point p = find(By.desc("⌫")).getVisibleCenter();
      int inset = Math.round(30 * context.getResources().getDisplayMetrics().density);
      long start = android.os.SystemClock.uptimeMillis();
      touch(start, 0, p.x, p.y);
      android.os.SystemClock.sleep(35);
      touch(start, 2, inset, p.y);
      android.os.SystemClock.sleep(1100);
      touch(start, 1, inset, p.y);
      device.waitForIdle();
      assertTrue(data.length() - field.length() >= 5);
    } finally {
      prefs.edit().putInt("delete.swipeDelay", old).commit();
    }
  }

  @Test
  public void edgeRepeat() {
    String data = java.util.Collections.nCopies(12, "abcdefghij").toString();
    inst.runOnMainSync(
        () -> {
          field.setText(data);
          field.setSelection(data.length());
        });
    open();
    android.graphics.Point p = find(By.desc("⌫")).getVisibleCenter();
    long start = android.os.SystemClock.uptimeMillis();
    touch(start, 0, p.x, p.y);
    android.os.SystemClock.sleep(150);
    touch(start, 2, 6, p.y);
    android.os.SystemClock.sleep(1100);
    int left = field.length();
    int right = device.getDisplayWidth() - 6;
    touch(start, 2, right, p.y);
    android.os.SystemClock.sleep(1550);
    touch(start, 1, right, p.y);
    device.waitForIdle();
    assertTrue(data.length() - left >= 5);
    assertEquals(data, field.getText().toString());
  }

  @Test
  public void dismissPaste() {
    inst.runOnMainSync(
        () ->
            context
                .getSharedPreferences("leaf", 0)
                .edit()
                .putBoolean("history", true)
                .remove("dismissedClip")
                .apply());
    open();
    android.content.ClipboardManager cb =
        context.getSystemService(android.content.ClipboardManager.class);
    cb.setPrimaryClip(ClipData.newPlainText("", "close-example"));
    find(By.res(context.getPackageName(), "preedit").text("close-example"));
    find(By.desc("关闭快捷粘贴")).click();
    assertTrue("dismiss button", device.wait(Until.gone(By.desc("关闭快捷粘贴")), 3000));
    assertTrue(context.getSharedPreferences("leaf", 0).contains("dismissedClip"));
    cb.setPrimaryClip(ClipData.newPlainText("", "close-example"));
    device.waitForIdle();
    android.os.SystemClock.sleep(450);
    assertFalse(device.hasObject(By.desc("关闭快捷粘贴")));
    cb.setPrimaryClip(ClipData.newPlainText("", "next-example"));
    find(By.res(context.getPackageName(), "preedit").text("next-example"));
    find(By.desc("关闭快捷粘贴")).click();
    inst.runOnMainSync(() -> assertEquals("", field.getText().toString()));
  }

  @Test
  public void wrapAndPhrases() {
    int oldHeight = field.getHeight();
    inst.runOnMainSync(
        () -> field.setText(String.join("", java.util.Collections.nCopies(24, "多行输入测试"))));
    inst.waitForIdleSync();
    inst.runOnMainSync(
        () -> {
          assertTrue(field.getLineCount() > 1);
          assertTrue(field.getHeight() > oldHeight);
          field.setText("");
        });
    find(By.text("词库")).click();
    for (int i = 0; i < 4 && !device.hasObject(By.text("常用语与快捷短语")); i++)
      device.swipe(350, 990, 350, 400, 24);
    assertFalse(device.hasObject(By.text("新增短语")));
    find(By.text("常用语与快捷短语")).click();
    find(By.text("新增短语"));
    find(By.desc("返回词库")).click();
    find(By.text("常用语与快捷短语"));
  }

  @After
  public void close() {
    if (setup != null) inst.runOnMainSync(setup::finish);
  }

  private UiObject2 find(BySelector selector) {
    UiObject2 view = device.wait(Until.findObject(selector), 5000);
    assertNotNull(selector.toString(), view);
    return view;
  }

  private void open() {
    inst.runOnMainSync(
        () -> {
          field.requestFocus();
          field.requestRectangleOnScreen(
              new android.graphics.Rect(0, 0, field.getWidth(), field.getHeight()), true);
          setup.getSystemService(InputMethodManager.class).showSoftInput(field, 0);
        });
    if (!device.wait(Until.hasObject(By.desc("空格")), 1600)) {
      find(By.res(context.getPackageName(), "keyboard_test")).click();
    }
    find(By.desc("空格"));
    device.waitForIdle(800);
    inst.runOnMainSync(
        () -> {
          int[] xy = new int[2];
          field.getLocationInWindow(xy);
          ScrollView viewport = setup.findViewById(R.id.settings_scroll);
          int[] v = new int[2];
          viewport.getLocationInWindow(v);
          assertTrue(
              "The test field must stay above the keyboard",
              xy[1] + field.getHeight()
                  <= v[1] + viewport.getHeight() - viewport.getPaddingBottom());
        });
  }

  @Test
  public void settingsValidation() {
    find(By.text("关于")).click();
    device.waitForIdle(600);
    inst.runOnMainSync(
        () -> {
          EditText source = setup.findViewById(R.id.idle_source);
          TextView preview = setup.findViewById(R.id.idle_preview);
          source.setText("{unknown}");
          assertFalse(setup.findViewById(R.id.idle_save).isEnabled());
          source.setText(IdleTemplate.EXAMPLES[4]);
          preview.performClick();
          assertTrue(preview.getText().toString().contains("1 次"));
          setup.findViewById(R.id.idle_save).performClick();
          assertEquals(
              IdleTemplate.EXAMPLES[4],
              setup.getSharedPreferences("leaf", 0).getString("idleSource", ""));
        });
  }

  @Test
  public void nineKeysAndTap() {
    open();
    find(By.res(context.getPackageName(), "preedit").text("Leaf0-0")).click();
    find(By.res(context.getPackageName(), "preedit").text("Leaf0-1"));
    for (String key : new String[] {"PQRS", "ABC", "MNO", "GHI"}) find(By.desc(key)).click();
    assertFalse(device.hasObject(By.res(context.getPackageName(), "preedit").text("Leaf0-1")));
    find(By.text("胖")).click();
    find(By.res(context.getPackageName(), "preedit").text("Leaf1-1"));
    inst.runOnMainSync(() -> assertEquals("胖", field.getText().toString()));
  }

  @Test
  public void deleteSelectionAndRestore() {
    inst.runOnMainSync(
        () -> {
          field.setText("闪电");
          field.selectAll();
        });
    open();
    find(By.desc("⌫")).click();
    find(By.text("删掉"));
    find(By.text("闪电")).click();
    inst.runOnMainSync(() -> assertEquals("闪电", field.getText().toString()));
  }

  @Test
  public void cutAndPaste() {
    inst.runOnMainSync(
        () -> {
          context.getSharedPreferences("leaf", 0).edit().putBoolean("history", true).apply();
          field.setText("剪切测试");
        });
    open();
    inst.runOnMainSync(
        () -> {
          field.selectAll();
          assertTrue(field.onTextContextMenuItem(android.R.id.cut));
        });
    find(By.res(context.getPackageName(), "preedit").text("剪切测试")).click();
    device.waitForIdle(500);
    inst.runOnMainSync(() -> assertEquals("剪切测试", field.getText().toString()));
  }

  @Test
  public void clockChangesAndPausesDuringInput() {
    inst.runOnMainSync(
        () ->
            context
                .getSharedPreferences("leaf", 0)
                .edit()
                .putString("idleSource", "clock{time('HH:mm:ss')}")
                .apply());
    open();
    BySelector clock = By.res(context.getPackageName(), "preedit").textStartsWith("clock");
    String initial = find(clock).getText();
    assertTrue(device.wait(Until.gone(By.res(context.getPackageName(), "preedit").text(initial)), 2500));
    find(clock);
    find(By.desc("ABC")).click();
    assertTrue(device.wait(Until.gone(clock), 2000));
    android.os.SystemClock.sleep(1200);
    assertFalse(device.hasObject(clock));
  }

  @Test
  public void passwordHasNoTemplate() {
    inst.runOnMainSync(
        () ->
            field.setInputType(
                android.text.InputType.TYPE_CLASS_TEXT
                    | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD));
    findPasswordKeyboard();
    assertFalse(device.hasObject(By.res(context.getPackageName(), "preedit").text("Leaf0-0")));
  }

  private void findPasswordKeyboard() {
    inst.runOnMainSync(
        () -> {
          field.requestFocus();
          field.requestRectangleOnScreen(
              new android.graphics.Rect(0, 0, field.getWidth(), field.getHeight()), true);
          setup.getSystemService(InputMethodManager.class).showSoftInput(field, 0);
        });
    find(By.desc("English"));
  }

  @Test
  public void englishCompletionLearns() {
    open();
    find(By.desc("中/英")).click();
    for (String c : new String[] {"h", "e", "l"}) find(By.desc(c)).click();
    UiObject2 first = find(By.text("hello")), second = find(By.text("help"));
    assertTrue(first.getVisibleCenter().x < second.getVisibleCenter().x);
    second.click();
    device.waitForIdle(500);
    inst.runOnMainSync(() -> assertEquals("help", field.getText().toString()));
    find(By.desc("English")).click();
    for (String c : new String[] {"h", "e", "l"}) find(By.desc(c)).click();
    first = find(By.text("help"));
    second = find(By.text("hello"));
    assertTrue(first.getVisibleCenter().x < second.getVisibleCenter().x);
    first.click();
    device.waitForIdle(500);
    inst.runOnMainSync(() -> assertEquals("help help", field.getText().toString()));
    find(By.desc("英/中")).click();
  }

  @Test
  public void repeatAndNumbers() {
    open();
    for (int i = 0; i < 6; i++) find(By.desc("GHI")).click();
    find(By.text("哈哈哈哈哈哈")).click();
    find(By.desc("键盘布局"));
    inst.runOnMainSync(() -> assertEquals("哈哈哈哈哈哈", field.getText().toString()));
    find(By.desc("123")).click();
    assertTrue(find(By.desc("0")).getVisibleCenter().y > find(By.desc("空格")).getVisibleCenter().y);
  }

  private void rotateToLandscape() throws Exception {
    device.setOrientationLeft();
    // Android can hide the IME when recreating the activity on rotation.
    if (!device.wait(Until.hasObject(By.desc("键盘布局")), 1600))
      find(By.res(context.getPackageName(), "keyboard_test")).click();
  }

  @Test
  public void independentHeights() throws Exception {
    SharedPreferences prefs = context.getSharedPreferences("leaf", 0);
    prefs.edit().putInt("height", 105).remove("portraitHeight").remove("landscapeHeight").commit();
    try {
      open();
      find(By.desc("快捷设置")).click();
      find(By.text("键盘高度")).click();
      find(By.desc("竖屏键盘高度"));
      assertEquals(2, device.findObjects(By.text("105%")).size());
      android.graphics.Rect r = find(By.desc("横屏键盘高度")).getVisibleBounds();
      device.swipe(r.centerX(), r.centerY(), r.left + 2, r.centerY(), 12);
      find(By.text("80%"));
      find(By.text("应用")).click();
      find(By.desc("GHI"));
      assertEquals(105, prefs.getInt("portraitHeight", 0));
      assertEquals(80, prefs.getInt("landscapeHeight", 0));
      rotateToLandscape();
      find(By.desc("Q"));
      float density = context.getResources().getDisplayMetrics().density;
      assertTrue(Math.abs(find(By.desc("Q")).getVisibleBounds().height() - 32 * density) <= 1);
      find(By.desc("快捷设置")).click();
      find(By.text("键盘高度")).click();
      find(By.text("105%"));
      find(By.text("80%"));
      find(By.text("应用")).click();
    } finally {
      prefs.edit().remove("portraitHeight").remove("landscapeHeight").remove("height").commit();
      device.setOrientationNatural();
      device.unfreezeRotation();
    }
  }

  @Test
  public void orientationLayouts() throws Exception {
    open();
    find(By.desc("GHI"));
    try {
      rotateToLandscape();
      find(By.desc("Q"));
      find(By.desc("键盘布局")).click();
      find(By.text("中文九键")).click();
      assertTrue(find(By.desc("GHI")).getVisibleCenter().x > find(By.desc("6")).getVisibleCenter().x);
      int letter = find(By.desc("GHI")).getVisibleBounds().width();
      int number = find(By.desc("4")).getVisibleBounds().width();
      assertTrue(Math.abs(letter - number) <= number / 12);
      int gap = find(By.desc("分词")).getVisibleBounds().left
          - find(By.desc("3")).getVisibleBounds().right;
      assertTrue(gap >= 18 * context.getResources().getDisplayMetrics().density);
      find(By.desc("123"));
      find(By.desc("换位")).click();
      device.waitForIdle();
      assertTrue(find(By.desc("MNO")).getVisibleCenter().x < find(By.desc("4")).getVisibleCenter().x);
      int gutter = find(By.desc("4")).getVisibleBounds().left
          - find(By.desc("重输")).getVisibleBounds().right;
      assertTrue(gutter >= 18 * context.getResources().getDisplayMetrics().density);
      find(By.desc("6")).click();
      find(By.res(context.getPackageName(), "keyboard_test").text("6"));
      device.setOrientationNatural();
      if (!device.wait(Until.hasObject(By.desc("键盘布局")), 1600))
        find(By.res(context.getPackageName(), "keyboard_test")).click();
      find(By.desc("123"));
      find(By.desc("GHI"));
      rotateToLandscape();
      find(By.desc("换位"));
      assertTrue(find(By.desc("MNO")).getVisibleCenter().x < find(By.desc("4")).getVisibleCenter().x);
    } finally {
      device.setOrientationNatural();
      device.unfreezeRotation();
    }
  }

  @Test
  public void expandedHandwriting() {
    open();
    find(By.desc("键盘布局")).click();
    find(By.text("手写")).click();
    int small = find(By.desc("手写区域")).getVisibleBounds().height();
    find(By.text("全屏")).click();
    find(By.text("小窗"));
    android.graphics.Rect pad = find(By.desc("手写区域")).getVisibleBounds();
    assertTrue(pad.height() > small && pad.top < device.getDisplayHeight() / 4);
    int x = pad.centerX(), y = pad.centerY(), u = Math.min(pad.height(), pad.width()) / 12;
    device.swipe(x - 4 * u, y - u, x + 4 * u, y - u, 14);
    device.swipe(x, y - 5 * u, x - 4 * u, y + 4 * u, 14);
    device.swipe(x, y - u, x + 4 * u, y + 4 * u, 14);
    find(By.text("大"));
    find(By.text("小窗")).click();
    find(By.text("全屏"));
    find(By.text("大")).click();
    inst.runOnMainSync(() -> assertEquals("大", field.getText().toString()));
  }

  @Test
  public void handwriting() {
    open();
    find(By.desc("键盘布局")).click();
    find(By.text("手写")).click();
    android.graphics.Rect pad = find(By.desc("手写区域")).getVisibleBounds();
    int x = pad.centerX(), y = pad.centerY(), u = pad.height() / 12;
    device.swipe(x - 4 * u, y - u, x + 4 * u, y - u, 14);
    device.swipe(x, y - 5 * u, x - 4 * u, y + 4 * u, 14);
    device.swipe(x, y - u, x + 4 * u, y + 4 * u, 14);
    find(By.res(context.getPackageName(), "preedit").textContains("dà"));
    find(By.text("大")).click();
    find(By.res(context.getPackageName(), "preedit").textContains("dài"));
    inst.runOnMainSync(() -> assertEquals("大", field.getText().toString()));
    find(By.desc("键盘布局")).click();
    find(By.text("中文九键")).click();
  }

  @Test
  public void navAndSlider() {
    find(By.text("手势灵敏度")).click();
    UiObject2 slider = find(By.desc("滑动触发距离"));
    android.graphics.Rect rect = slider.getVisibleBounds();
    device.swipe(rect.centerX(), rect.centerY(), rect.right - 5, rect.centerY(), 15);
    find(By.text("90 dp"));
    assertTrue(context.getSharedPreferences("leaf", 0).getInt("delete.distance", 0) != 90);
    find(By.desc("返回设置")).click();
    find(By.text("词库")).click();
    find(By.text("导入词库"));
    device.swipe(
        device.getDisplayWidth() / 2,
        device.getDisplayHeight() * 3 / 4,
        device.getDisplayWidth() / 2,
        device.getDisplayHeight() / 4,
        28);
    find(By.text("动态调频"));
    find(By.text("关于")).click();
    find(By.text("贴右")).click();
    device.waitForIdle(500);
    assertEquals(2, context.getSharedPreferences("leaf", 0).getInt("idleAlign", 0));
    find(By.text("贴左")).click();
  }

  @Test
  public void nineKeyRanking() {
    open();
    find(By.desc("MNO")).click();
    find(By.desc("GHI")).click();
    find(By.text("米")).click();
    device.waitForIdle(500);
    find(By.desc("MNO")).click();
    find(By.desc("GHI")).click();
    UiObject2 rice = find(By.text("米").clazz("android.widget.TextView"));
    assertTrue(rice.getVisibleCenter().x < find(By.text("你")).getVisibleCenter().x);
    find(By.res(context.getPackageName(), "preedit").textContains("mi"));
    find(By.desc("重输")).click();
  }

  private void writeDict(WordStore store, String name, String text) throws Exception {
    java.io.File f = java.io.File.createTempFile("dict", ".txt", context.getCacheDir());
    try {
      try (java.io.FileOutputStream out = new java.io.FileOutputStream(f)) {
        out.write(text.getBytes("UTF-8"));
      }
      store.importFile(f, name);
    } finally {
      f.delete();
    }
  }

  private java.util.List<Engine.Pick> words(WordStore db, String code) {
    java.util.List<Engine.Pick> out = new java.util.ArrayList<>();
    db.chinese(code, null, java.util.Collections.emptyList(), out);
    return out;
  }

  @Test
  public void databaseAndBackup() throws Exception {
    WordStore db = WordStore.get(context);
    WordStore.io
        .submit(
            () -> {
              java.io.ByteArrayOutputStream original = new java.io.ByteArrayOutputStream();
              db.backup(original);
              try {
                for (WordStore.Library lib : db.libraries()) db.remove(lib.id);
                writeDict(db, "甲.txt", "青叶\tqing ye\t3\n清夜\tqing ye\t5\nlevetestword\n");
                writeDict(db, "乙.dict.yaml", "---\nname: demo\n...\n青夜\tqing ye\t8\n");
                long first = db.libraries().get(1).id, second = db.libraries().get(2).id;
                assertEquals("青夜", words(db, "qingye").get(0).word);
                db.enable(second, false);
                assertEquals("清夜", words(db, "qingye").get(0).word);
                db.enable(first, false);
                assertTrue(words(db, "qingye").isEmpty());
                db.enable(first, true);
                java.util.List<Engine.Pick> english = new java.util.ArrayList<>();
                db.english("Leve", english);
                assertEquals("Levetestword", english.get(0).word);
                db.learn("青叶星", "qing ye xing", 1);
                assertFalse(words(db, "qingyexing").stream().anyMatch(p -> p.word.equals("青叶星")));
                db.learn("青叶星", "qing ye xing", 1);
                assertEquals("青叶星", words(db, "qingyexing").get(0).word);
                db.learn("leveauto", "", 1);
                db.learn("leveauto", "", 1);
                db.prefs().edit().putString("phrases", "dz\t示例").commit();
                SharedPreferences rank = context.getSharedPreferences("rank", 0);
                rank.edit().putString("entries", "3 9:64 米\n2 en:hel help\n0 !9:64 米\n").commit();
                java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                db.backup(out);
                byte[] data = out.toByteArray();
                db.remove(first);
                db.remove(0);
                assertTrue(words(db, "qingye").isEmpty());
                rank.edit().clear().commit();
                db.prefs().edit().remove("phrases").commit();
                try {
                  db.restore(
                      new java.io.ByteArrayInputStream(
                          java.util.Arrays.copyOf(data, data.length - 6)));
                  fail("damaged backup accepted");
                } catch (java.io.IOException expected) {
                }
                assertEquals(2, db.libraries().size());
                assertTrue(rank.getAll().isEmpty());
                db.restore(new java.io.ByteArrayInputStream(data));
                assertEquals(3, db.libraries().size());
                assertFalse(db.libraries().get(2).enabled);
                assertEquals("青叶星", words(db, "qingyexing").get(0).word);
                assertEquals("清夜", words(db, "qingye").get(0).word);
                assertEquals("dz\t示例", db.prefs().getString("phrases", ""));
                assertEquals("3 9:64 米\n2 en:hel help\n0 !9:64 米\n", rank.getString("entries", ""));
                english.clear();
                db.english("levea", english);
                assertEquals("leveauto", english.get(0).word);
                try {
                  writeDict(db, "bad.scel", "oops");
                  fail("invalid SCEL");
                } catch (java.io.IOException expected) {
                }
                assertEquals(3, db.libraries().size());
              } finally {
                db.restore(new java.io.ByteArrayInputStream(original.toByteArray()));
              }
              return true;
            })
        .get();
  }

  @Test
  public void composeLearnsNewWord() throws Exception {
    WordStore db = WordStore.get(context);
    WordStore.io
        .submit(
            () -> {
              db.remove(0);
              return true;
            })
        .get();
    try {
      open();
      for (String c : new String[] {"MNO", "GHI", "GHI", "ABC", "MNO"}) find(By.desc(c)).click();
      find(By.desc("展开候选")).click();
      find(By.text("米")).click();
      find(By.text("好")).click();
      device.waitForIdle(500);
      inst.runOnMainSync(() -> assertEquals("米好", field.getText().toString()));
      WordStore.io
          .submit(
              () -> {
                assertEquals("米好", words(db, "mihao").get(0).word);
                return true;
              })
          .get();
      for (String c : new String[] {"MNO", "GHI", "GHI", "ABC", "MNO"}) find(By.desc(c)).click();
      UiObject2 learned = find(By.text("米好").clazz("android.widget.TextView"));
      assertTrue(learned.getVisibleCenter().x < find(By.text("你好")).getVisibleCenter().x);
      learned.longClick();
      find(By.text("删除学习词")).click();
      device.waitForIdle();
      assertNull(db.learned("米好", "mi hao"));
      find(By.desc("重输")).click();
    } finally {
      WordStore.io
          .submit(
              () -> {
                db.remove(0);
                return true;
              })
          .get();
    }
  }
}
