// SPDX-License-Identifier: GPL-3.0-only
package local.leaf;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.*;

/** Compile the bounded template once. Rendering never executes event assignments. */
final class IdleTemplate {
  static final int LIMIT = 2048;
  static final String[] EXAMPLES = {
    "{time('HH:mm:ss')}  {if(lt(hour,12),'早上好',if(lt(hour,18),'下午好','晚上好'))}",
    "点我抽签 · {pick('宜出门','宜读书','宜吃甜点','宜睡个好觉')}",
    "今日 {today} · 本周 {week} · 累计 {total}",
    "@type food = min(99,add(food,chars))\n"
        + "@tap food = max(0,sub(food,1))\n"
        + "{if(lt(food,5),'(｡•́︿•̀｡)',cycle(4,'(=^･ω･^=)','(=˘ω˘=)'))}  饱腹 {food}",
    "@tap n = add(n,1)\n已打卡 {n} 次 · {time('M月d日')}",
    "@left {time('HH:mm:ss')}\n@right 累计 {compact(total,1)} 字"
  };
  static final Set<String> BUILTIN =
      new HashSet<>(
          Arrays.asList(
              "epoch", "hour", "minute", "second", "weekday", "today", "week", "total", "chars"));
  static final Pattern RULE =
      Pattern.compile("@(type|tap|show)\\s+([a-z][a-z0-9_]{0,23})\\s*=\\s*(.+)");

  static class Frame {
    ZonedDateTime now;
    long seed;
    Map<String, Long> values = new HashMap<>();

    Frame(ZonedDateTime now, long seed) {
      this.now = now;
      this.seed = seed;
    }

    long get(String name) {
      switch (name) {
        case "epoch":
          return now.toEpochSecond();
        case "hour":
          return now.getHour();
        case "minute":
          return now.getMinute();
        case "second":
          return now.getSecond();
        case "weekday":
          return now.getDayOfWeek().getValue();
        default:
          return values.getOrDefault(name, 0L);
      }
    }
  }

  interface Expr {
    String eval(Frame f);
  }

  final List<Expr> parts = new ArrayList<>();
  final Map<String, List<java.util.function.Consumer<Frame>>> rules = new HashMap<>();
  final Set<String> variables = new HashSet<>(), refs = new LinkedHashSet<>();
  boolean ticking, interactive;
  int nodes;
  final Map<String, List<Expr>> zones = new HashMap<>();
  private static final Pattern ZONE = Pattern.compile("@(left|center|right)(?:\\s+(.*))?");

  String[] layout(Frame f) {
    return new String[] {
      render(f, zones.getOrDefault("left", Collections.emptyList())),
      render(f, zones.getOrDefault("center", Collections.emptyList())),
      render(f, zones.getOrDefault("right", Collections.emptyList()))
    };
  }

  static String compact(long value, long decimals) {
    java.math.BigDecimal n = java.math.BigDecimal.valueOf(value);
    int k = 0;
    while (n.abs().compareTo(java.math.BigDecimal.valueOf(1000)) >= 0) {
      n = n.movePointLeft(3);
      k++;
    }
    if (k == 0) return n.toPlainString();
    return n.setScale(precision(decimals), java.math.RoundingMode.DOWN).toPlainString()
        + " kmbtqe".charAt(k);
  }

  private static int precision(long n) {
    return (int) Math.max(0, Math.min(6, n));
  }

  IdleTemplate(String source) {
    if (source.length() > LIMIT) throw new IllegalArgumentException("模板最多 2048 字符");
    for (String line : source.split("\\r?\\n")) {
      Matcher zone = ZONE.matcher(line);
      List<Expr> parts = this.parts;
      if (zone.matches()) {
        parts = zones.computeIfAbsent(zone.group(1), k -> new ArrayList<>());
        line = zone.group(2) == null ? "" : zone.group(2);
      } else if (line.startsWith("@") && !line.startsWith("@@")) {
        Matcher m = RULE.matcher(line);
        if (!m.matches()) throw new IllegalArgumentException("规则应写成 @tap n = add(n,1)");
        String name = m.group(2);
        if (BUILTIN.contains(name)) throw new IllegalArgumentException("不能修改内置变量 " + name);
        variables.add(name);
        if (variables.size() > 16) throw new IllegalArgumentException("最多 16 个自定义变量");
        Parser p = new Parser(m.group(3));
        Expr expr = p.expr(0);
        p.space();
        if (p.i != p.s.length()) throw p.bad("规则末尾有多余内容");
        rules
            .computeIfAbsent(m.group(1), k -> new ArrayList<>())
            .add(f -> f.values.put(name, num(expr.eval(f))));
        if (m.group(1).equals("tap")) interactive = true;
        continue;
      }
      if (line.startsWith("@@")) line = line.substring(1);
      Parser p = new Parser(line);
      StringBuilder literal = new StringBuilder();
      while (p.i < line.length()) {
        char c = line.charAt(p.i++);
        if (c != '{' && c != '}') {
          literal.append(c);
          continue;
        }
        if (p.take(c)) {
          literal.append(c);
          continue;
        }
        if (c == '}') throw p.bad("多余的 }");
        if (literal.length() > 0) {
          String text = literal.toString();
          parts.add(f -> text);
          literal.setLength(0);
        }
        parts.add(p.expr(0));
        p.space();
        if (!p.take('}')) throw p.bad("需要 }");
      }
      if (literal.length() > 0) parts.add(f -> literal.toString());
    }
    if (!zones.isEmpty() && !parts.isEmpty())
      throw new IllegalArgumentException("分区模板的每行文字请以 @left、@center 或 @right 开头");
    Set<String> missing = new LinkedHashSet<>(refs);
    missing.removeAll(variables);
    missing.removeAll(BUILTIN);
    if (!missing.isEmpty()) throw new IllegalArgumentException("未知变量 " + missing.iterator().next());
  }

  void event(String event, Frame f) {
    for (java.util.function.Consumer<Frame> r : rules.getOrDefault(event, Collections.emptyList()))
      r.accept(f);
  }

  String render(Frame f) {
    if (!zones.isEmpty()) return String.join(" ", layout(f)).trim();
    return render(f, parts);
  }

  private String render(Frame f, List<Expr> parts) {
    StringBuilder b = new StringBuilder();
    for (Expr e : parts) {
      b.append(e.eval(f));
      if (b.length() >= 256) break;
    }
    return b.length() > 256
        ? b.substring(0, b.offsetByCodePoints(0, Math.min(255, b.codePointCount(0, b.length()))))
            + "…"
        : b.toString();
  }

  static long num(String s) {
    try {
      return Long.parseLong(s);
    } catch (NumberFormatException ignored) {
      return 0;
    }
  }

  private final class Parser {
    final String s;
    int i;

    Parser(String s) {
      this.s = s;
    }

    IllegalArgumentException bad(String why) {
      return new IllegalArgumentException("第 " + (i + 1) + " 列 · " + why);
    }

    boolean take(char c) {
      if (i < s.length() && s.charAt(i) == c) {
        i++;
        return true;
      }
      return false;
    }

    void space() {
      while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
    }

    String quoted() {
      space();
      if (i == s.length() || "'\"".indexOf(s.charAt(i)) < 0) throw bad("需要带引号的文字");
      char q = s.charAt(i++);
      StringBuilder b = new StringBuilder();
      while (i < s.length()) {
        if (take(q)) return b.toString();
        if (take('\\') && i == s.length()) break;
        b.append(s.charAt(i++));
      }
      throw bad("缺少结束引号");
    }

    Expr expr(int depth) {
      if (depth > 12 || ++nodes > 160) throw bad("表达式太复杂");
      space();
      if (i >= s.length()) throw bad("需要表达式");
      if ("'\"".indexOf(s.charAt(i)) >= 0) {
        String str = quoted();
        return f -> str;
      }
      int start = i;
      while (i < s.length() && (Character.isLetterOrDigit(s.charAt(i)) || s.charAt(i) == '_')) i++;
      if (i == start) throw bad("需要变量、数字或函数");
      String id = s.substring(start, i);
      space();
      if (!take('(')) {
        if (id.matches("[0-9]+")) return f -> id;
        refs.add(id);
        if (Arrays.asList("epoch", "hour", "minute", "second", "weekday").contains(id))
          ticking = true;
        return f -> Long.toString(f.get(id));
      }
      if (id.equals("time")) {
        String pattern = quoted();
        space();
        if (!take(')') || !pattern.matches("[yMdEHhams :./年月日时分秒-]{1,40}"))
          throw bad("请使用简单时间格式，例如 HH:mm:ss");
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern(pattern, Locale.CHINA);
        ticking = true;
        return f -> fmt.format(f.now);
      }
      List<Expr> a = new ArrayList<>();
      do {
        a.add(expr(depth + 1));
        space();
      } while (take(','));
      if (!take(')')) throw bad("需要 )");
      if (id.equals("compact") && a.size() <= 2)
        return f -> compact(num(a.get(0).eval(f)), a.size() == 2 ? num(a.get(1).eval(f)) : 0);
      if (id.equals("ratio") && a.size() == 3)
        return f -> {
          long divisor = num(a.get(1).eval(f));
          if (divisor == 0) return "—";
          return java.math.BigDecimal.valueOf(num(a.get(0).eval(f)))
              .divide(
                  java.math.BigDecimal.valueOf(divisor),
                  precision(num(a.get(2).eval(f))),
                  java.math.RoundingMode.HALF_UP)
              .toPlainString();
        };
      final int salt = nodes;
      if (id.equals("pick") || id.equals("cycle")) {
        if (id.equals("pick")) {
          interactive = true;
          return f -> a.get(new Random(f.seed + salt * 100003L).nextInt(a.size())).eval(f);
        }
        if (a.size() < 2) throw bad("cycle 需要周期和选项");
        ticking = true;
        return f ->
            a.get(
                    1
                        + (int)
                            Math.floorMod(
                                f.now.toEpochSecond() / Math.max(1L, num(a.get(0).eval(f))),
                                (long) a.size() - 1))
                .eval(f);
      }
      if (id.equals("if") && a.size() == 3)
        return f -> a.get(num(a.get(0).eval(f)) != 0 ? 1 : 2).eval(f);
      if (a.size() != 2
          || !Arrays.asList("add", "sub", "mul", "div", "mod", "lt", "gt", "eq", "min", "max")
              .contains(id)) throw bad("函数或参数数量有误 " + id);
      return f -> {
        long x = num(a.get(0).eval(f)), y = num(a.get(1).eval(f)), v;
        switch (id) {
          case "add":
            v = x + y;
            break;
          case "sub":
            v = x - y;
            break;
          case "mul":
            v = x * y;
            break;
          case "div":
            v = y == 0 ? 0 : x / y;
            break;
          case "mod":
            v = y == 0 ? 0 : x % y;
            break;
          case "lt":
            v = x < y ? 1 : 0;
            break;
          case "gt":
            v = x > y ? 1 : 0;
            break;
          case "eq":
            v = x == y ? 1 : 0;
            break;
          case "min":
            v = Math.min(x, y);
            break;
          default:
            v = Math.max(x, y);
        }
        return Long.toString(v);
      };
    }
  }
}
