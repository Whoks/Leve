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

public class Leaf extends InputMethodService {
  final Handwriting hand = new Handwriting(this);
  final WordLearning learning = new WordLearning(this);
  final Suggestions suggestions = new Suggestions(this);
  final IdleBar idle = new IdleBar(this);
  final ToolPanels toolsPanel = new ToolPanels(this);
  final ClipboardHistory clipStore = new ClipboardHistory(this);
  final KeyboardSurface surfaceUi = new KeyboardSurface(this);
  final KeyLayout layoutUi = new KeyLayout(this);
  PopupWindow wordMenu;
  final CandidateBar candidates = new CandidateBar(this);
  final KeyGestures gestures = new KeyGestures(this);
  final DeletionSession deletion = new DeletionSession(this);
  final Composition composing = new Composition(this);

  @Override
  public boolean onEvaluateFullscreenMode() {
    // Keep the editor visible in landscape and behind the expanded handwriting pad.
    return false;
  }

  @Override
  public void onComputeInsets(Insets out) {
    super.onComputeInsets(out);
    surfaceUi.canvasInsets(out);
  }

  @Override
  public View onCreateInputView() {
    return surfaceUi.onCreateInputView();
  }

  final Traditional converter = new Traditional();
  volatile boolean converterReady;

  android.content.SharedPreferences prefs() {
    return getSharedPreferences("leaf", 0);
  }

  String output(String text) {
    return converterReady && preference("traditional", false) ? converter.apply(text) : text;
  }

  volatile Symbols names;

  boolean symbol(String text) {
    String mate = preference("pairs", true) ? Symbols.mate(text) : "";
    InputConnection ic = getCurrentInputConnection();
    if (ic == null) return false;
    if (mate.isEmpty()) return composing.commit(text);
    if (ic.commitText(text + mate, 1)) {
      idle.committed((text + mate).codePointCount(0, text.length() + mate.length()));
      sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_LEFT);
      return true;
    }
    return false;
  }

  final android.content.SharedPreferences.OnSharedPreferenceChangeListener listener =
      (store, name) -> {
        if ("nineLeft".equals(name) && this.keys != null && layoutUi.split()) {
          layoutUi.layout();
          composing.refresh();
        }
        if ("inkMode".equals(name)) hand.modeChanged();
        if ("idleEnabled".equals(name) || "idleSource".equals(name) || "idleReset".equals(name))
          idle.reload("idleReset".equals(name));
        if ("idleAlign".equals(name) && emptyInput()) clipStore.displayClip();
        if ("clearLearning".equals(name)) suggestions.clear();
        if ("rankRestore".equals(name)) {
          suggestions.clear();
          suggestions.init();
        }
        if ("dictChanged".equals(name) || "newWords".equals(name)) {
          learning.reset();
          if (this.keys != null && !hand.writing() && toolsPanel.extra == null) {
            if (!suggestions.prefix.isEmpty()) suggestions.afterEdit();
            else if (!composing.edit.raw.isEmpty()) composing.refresh();
          }
        }
        if (("learning".equals(name)
                || "englishSuggestions".equals(name)
                || "clearLearning".equals(name))
            && this.keys != null
            && !hand.writing()) composing.refresh();
        if ("tipSecs".equals(name)) clipStore.reschedule();
        if ("reselectHalf".equals(name) || "reselect".equals(name)) deletion.reset(true);
        if ("clipTip".equals(name) || "history".equals(name)) clipStore.expire.run();
        if ("historyCount".equals(name)) clipStore.trim();
        if ("history".equals(name)) {
          clipStore.watch(isInputViewShown());
          toolsPanel.closeExtra();
        }
        if ("arrows".equals(name) && emptyInput()) composing.refresh();
      };

  boolean emptyInput() {
    return keys != null && composing.edit.raw.isEmpty();
  }

  boolean sendKey() {
    EditorInfo info = getCurrentInputEditorInfo();
    return info != null
        && (info.imeOptions & EditorInfo.IME_MASK_ACTION) == EditorInfo.IME_ACTION_SEND
        && (info.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) == 0;
  }

  final ExecutorService worker = Executors.newSingleThreadExecutor();
  final Handler main = new Handler(Looper.getMainLooper());
  Engine engine;
  Fuzzy fuzzy;
  volatile int generation;
  int multiEpoch, pendingSpace = -1;
  int ink, surface, key, tint, accent;
  boolean english, symbols, failed;
  LinearLayout board, strip, keys;
  HorizontalScrollView scroll;
  IdleText pre;

  int dp(float n) {
    return Math.round(n * getResources().getDisplayMetrics().density);
  }

  public void onCreate() {
    super.onCreate();
    Setup.migrateGestures(prefs());
    WordStore.get(this);
    suggestions.init();
    idle.reload(false);
    prefs().registerOnSharedPreferenceChangeListener(listener);
    worker.execute(
        () -> {
          try {
            fuzzy = new Fuzzy(getAssets().open("syllables"));
            engine = new Engine(getAssets().open("words"));
            converter.load(getAssets().open("STCharacters.txt"));
            converter.load(getAssets().open("STPhrases.txt"));
            converterReady = true;
            names = new Symbols(getAssets().open("names.tsv"));
            suggestions.english = new EnglishLexicon(getAssets().open("english.lex"));
          } catch (Exception e) {
            main.post(
                () -> {
                  failed = true;
                  if (pre != null) composing.refresh();
                });
          }
        });
  }

  public void onDestroy() {
    if (wordMenu != null) wordMenu.dismiss();
    suggestions.flush();
    idle.hidden();
    deletion.reset(false);
    main.removeCallbacks(clipStore.expire);
    prefs().unregisterOnSharedPreferenceChangeListener(listener);
    clipStore.watch(false);
    clipStore.history.clear();
    generation++;
    suggestions.reset();
    hand.reset();
    hand.destroy();
    worker.shutdownNow();
    super.onDestroy();
  }

  public void onStartInput(EditorInfo info, boolean restarting) {
    super.onStartInput(info, restarting);
    learning.reset();
    suggestions.reset();
    hand.reset();
    deletion.reset(false);
    gestures.session++;
    gestures.undo.clear();
    composing.locks.clear();
    gestures.closePalette();
    composing.edit.clear();
    gestures.shift.reset();
    int type = info.inputType & 15, variation = info.inputType & 4080;
    layoutUi.restoreMode();
    layoutUi.numbers = type == 2 || type == 3;
    symbols = false;
    english =
        english
            || layoutUi.numbers
            || variation == 128
            || variation == 144
            || variation == 224
            || variation == 32
            || variation == 16;
    if (keys != null) {
      layoutUi.layout();
      composing.refresh();
    }
  }

  @Override
  public void onStartInputView(EditorInfo info, boolean restarting) {
    super.onStartInputView(info, restarting);
    if (keys != null && composing.edit.raw.isEmpty() && !hand.writing()) composing.refresh();
  }

  public void onFinishInput() {
    generation++;
    deletion.reset(false);
    gestures.session++;
    gestures.undo.clear();
    composing.locks.clear();
    gestures.closePalette();
    composing.edit.clear();
    suggestions.reset();
    hand.reset();
    idle.pause();
    super.onFinishInput();
  }

  boolean preference(String name, boolean fallback) {
    return getSharedPreferences("leaf", 0).getBoolean(name, fallback);
  }

  @Override
  public void onUpdateSelection(
      int oldStart, int oldEnd, int start, int end, int candidatesStart, int candidatesEnd) {
    super.onUpdateSelection(oldStart, oldEnd, start, end, candidatesStart, candidatesEnd);
    if (!suggestions.prefix.isEmpty() && (oldStart != start || oldEnd != end))
      suggestions.afterEdit();
    if (oldStart != oldEnd && start == end) clipStore.afterSelection();
    if (deletion.displayed && (oldStart != start || oldEnd != end)) deletion.reset(true);
  }

  public void onWindowHidden() {
    clipStore.watch(false);
    suggestions.flush();
    idle.hidden();
    super.onWindowHidden();
  }

  public void onWindowShown() {
    super.onWindowShown();
    idle.shown();
    clipStore.watch(true);
    if (board != null) {
      board.requestApplyInsets();
      board.requestLayout();
      board.postInvalidateOnAnimation();
    }
  }

  public void onFinishInputView(boolean finishing) {
    learning.reset();
    suggestions.reset();
    hand.reset();
    deletion.reset(true);
    gestures.session++;
    gestures.undo.clear();
    gestures.closePalette();
    super.onFinishInputView(finishing);
  }

  void move(int delta) {
    learning.reset();
    if (!suggestions.prefix.isEmpty()) composing.refresh();
    deletion.reset(true);
    if (composing.edit.move(delta)) {
      candidates.showRaw();
      return;
    }
    for (int i = 0; i < Math.abs(delta); i++) sendDownUpKeyEvents(delta > 0 ? 22 : 21);
  }
}
