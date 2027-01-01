// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import java.util.*;

final class Pages {
  static String range(int start, int end) {
    StringBuilder out = new StringBuilder();
    for (int i = start; i <= end; i++) if (Character.isDefined(i)) out.appendCodePoint(i);
    return out.toString();
  }

  static final String[] names =
      "常用 中文 英文 网络 数学 角标 序号 音标 平假 片假 箭头 特殊 拼音 注音 竖标 部首 俄文 希腊 拉丁 制表 土音 藏文".split(" ");
  static final String[] values = {
    "，。？！、：；…～“”‘’（）《》【】—·@#%&+-*/=￥$℃°❤️♪",
    "，。？！、：；…～“”‘’（）《》【】—·「」『』〈〉〔〕〖〗﹏￥％＃＆＊＋－／＠＾＿｜～",
    range(33, 47) + range(58, 64) + range(91, 96) + range(123, 126),
    "@ # / : . _ - ~ & ? = % + * www. https:// http:// .com .cn .org .net .edu .gov .io @qq.com"
        + " @gmail.com",
    "+−×÷=≠≈≡±∓≧≦≥≤<>√∛∜∞∑∏∫∮∂∆∇⊥∥∠∴∵∈∉∩∪⊆⊇∅∀∃∝π°′″‰‱½¼¾",
    "⁰¹²³⁴⁵⁶⁷⁸⁹⁺⁻⁼⁽⁾ⁿⁱ₀₁₂₃₄₅₆₇₈₉₊₋₌₍₎ₐₑₒₓₕₖₗₘₙₚₛₜ",
    range(0x2460, 0x249b) + range(0x2160, 0x217f) + range(0x3220, 0x3229),
    "iː ɪ e æ ɑː ɒ ɔː ʊ uː ʌ ɜː ə eɪ aɪ ɔɪ əʊ aʊ ɪə eə ʊə p b t d k ɡ f v θ ð s z ʃ ʒ h tʃ dʒ tr dr"
        + " ts dz m n ŋ l r j w ˈ ˌ ː",
    range(0x3041, 0x3096) + "ゝゞゟ",
    range(0x30a1, 0x30ff),
    range(0x2190, 0x21ff),
    "★☆♡♥♦♢♠♣♧♪♫♬☀☁☂☃☎☑☒✓✔✗✘✦✿❀◆◇○●◎□■△▲▽▼※§©®™℉℃€£¢¥₩₽",
    "āáǎàēéěèīíǐìōóǒòūúǔùǖǘǚǜüêńňǹḿĀÁǍÀĒÉĚÈĪÍǏÌŌÓǑÒŪÚǓÙǕǗǙǛÜ",
    range(0x3105, 0x312f) + "ˉˊˇˋ˙",
    range(0xfe10, 0xfe19) + range(0xfe30, 0xfe48),
    "氵扌艹亻忄讠纟钅饣宀冖辶阝犭礻衤刂灬冫丷囗" + range(0x2f00, 0x2fd5),
    "Ёё" + range(0x410, 0x44f),
    range(0x391, 0x3a9) + range(0x3b1, 0x3c9),
    range(0xc0, 0xff) + range(0x100, 0x17f),
    range(0x2500, 0x257f),
    range(0x1401, 0x167f),
    range(0xf00, 0xfbc)
  };
  static final String[] emojiNames = {"笑脸", "手势", "爱心", "动物", "美食", "活动", "出行", "物品"};
  static final String[] emoji = {
    "😀😃😄😁😆😅😂🤣🥲😊😇🙂🙃😉😌😍🥰😘😗😙😋😛😜🤪🤨🧐🤓😎🤩🥳😏😒😞😔😟😕🙁😣😖😫😩🥺😢😭😤😠😡🤯😳🥵🥶😱😰😥🤗🤔🤭🤫🤥😶😐😑😬🙄😯😴🤤🤒🤮🤧😷😈👻💀🤖💩",
    "👋🤚🖐✋🖖👌🤌🤏✌🤞🤟🤘🤙👈👉👆👇👍👎✊👊🤛🤜👏🙌👐🤲🤝🙏💪👀",
    "❤️ 🧡 💛 💚 💙 💜 🖤 🤍 🤎 💔 ❣️ 💕 💞 💓 💗 💖 💘 💝 💟 💋 💌 🌹 🌷 💐 ✨ 🔥 💯",
    "🐶🐱🐭🐹🐰🦊🐻🐼🐨🐯🦁🐮🐷🐸🐵🙈🙉🙊🐔🐧🐦🐤🦆🦉🦋🐛🐝🐢🐍🐙🐬🐳🦈🐘🦒🐎🌲🌳🌴🌵🌱🌸🌼🍀",
    "🍏🍎🍐🍊🍋🍌🍉🍇🍓🍒🥭🍑🍍🥝🍅🥑🥕🌽🥖🍳🍔🍟🍕🍜🍣🍱🍚🍙🍤🍰🎂🍦🍫🍬☕🍵🍺🍻🍷",
    "⚽🏀🏈⚾🎾🏐🎱🏓🏸🥊🎯🎮🎲🎸🎹🎤🎧🎨🎭🏆🥇🎉🎊🎁🎈",
    "🚗🚕🚌🚓🚑🚒🚚🚲🚄🚆🚇🚁🚀🛸🚢🚦🏠🏢🏥🏫🌍🌏🌙⭐🌈",
    "⌚📱💻📷🎥📞📺⏰💡🔋💰💎🔧🔑🔒🔔📣📚📖📝💬📌🧸✅❌"
  };

  static List<String> items(String s) {
    if (s.contains(" ")) return Arrays.asList(s.split(" "));
    List<String> list = new ArrayList<>();
    s.codePoints()
        .forEach(
            cp -> {
              if (cp == 0xfe0f && !list.isEmpty())
                list.set(list.size() - 1, list.get(list.size() - 1) + "️");
              else list.add(new String(Character.toChars(cp)));
            });
    return list;
  }
}
