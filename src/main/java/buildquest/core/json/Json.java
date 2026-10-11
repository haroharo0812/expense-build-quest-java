package buildquest.core.json;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 小さな JSON の読み書き (外部ライブラリを使わないため自前で持つ)。
 *
 * 読むと Map (追加順を保つ LinkedHashMap) / List / String / Long / Double / Boolean / null になる。
 * 書くときも同じ型を受け付ける。保存データ・題材の控え・公式資料の控えで使う。
 */
public final class Json {
    private Json() { }

    /*================================================================ 読む */

    public static Object parse(String text) {
        var p = new Parser(text);
        p.ws();
        var v = p.value();
        p.ws();
        if (p.i < p.s.length()) throw p.error("末尾に余分な文字があります");
        return v;
    }

    private static final class Parser {
        final String s;
        int i;

        Parser(String s) {
            this.s = s.startsWith("﻿") ? s.substring(1) : s;
        }

        IllegalArgumentException error(String msg) {
            return new IllegalArgumentException("JSON を読めません (" + i + " 文字目): " + msg);
        }

        void ws() {
            while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
        }

        Object value() {
            if (i >= s.length()) throw error("値がありません");
            char c = s.charAt(i);
            return switch (c) {
                case '{' -> object();
                case '[' -> array();
                case '"' -> string();
                case 't' -> literal("true", Boolean.TRUE);
                case 'f' -> literal("false", Boolean.FALSE);
                case 'n' -> literal("null", null);
                default -> number();
            };
        }

        Object literal(String word, Object v) {
            if (!s.startsWith(word, i)) throw error(word + " のつもりの値が壊れています");
            i += word.length();
            return v;
        }

        Map<String, Object> object() {
            var map = new LinkedHashMap<String, Object>();
            i++;
            ws();
            if (i < s.length() && s.charAt(i) == '}') {
                i++;
                return map;
            }
            while (true) {
                ws();
                var key = string();
                ws();
                expect(':');
                ws();
                map.put(key, value());
                ws();
                if (i < s.length() && s.charAt(i) == ',') {
                    i++;
                    continue;
                }
                expect('}');
                return map;
            }
        }

        List<Object> array() {
            var list = new ArrayList<Object>();
            i++;
            ws();
            if (i < s.length() && s.charAt(i) == ']') {
                i++;
                return list;
            }
            while (true) {
                ws();
                list.add(value());
                ws();
                if (i < s.length() && s.charAt(i) == ',') {
                    i++;
                    continue;
                }
                expect(']');
                return list;
            }
        }

        void expect(char c) {
            if (i >= s.length() || s.charAt(i) != c) throw error("'" + c + "' がありません");
            i++;
        }

        String string() {
            expect('"');
            var sb = new StringBuilder();
            while (true) {
                if (i >= s.length()) throw error("文字列が閉じていません");
                char c = s.charAt(i++);
                if (c == '"') return sb.toString();
                if (c != '\\') {
                    sb.append(c);
                    continue;
                }
                char e = s.charAt(i++);
                switch (e) {
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    case '/' -> sb.append('/');
                    case 'b' -> sb.append('\b');
                    case 'f' -> sb.append('\f');
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case 'u' -> {
                        sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                        i += 4;
                    }
                    default -> throw error("知らないエスケープ \\" + e);
                }
            }
        }

        Object number() {
            int start = i;
            while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) i++;
            var t = s.substring(start, i);
            if (t.isEmpty()) throw error("値として読めない文字 '" + s.charAt(start) + "'");
            if (t.contains(".") || t.contains("e") || t.contains("E")) return Double.parseDouble(t);
            return Long.parseLong(t);
        }
    }

    /*================================================================ 書く */

    public static String write(Object value) {
        var sb = new StringBuilder();
        write(sb, value, 0);
        sb.append('\n');
        return sb.toString();
    }

    private static void write(StringBuilder sb, Object v, int indent) {
        if (v == null) sb.append("null");
        else if (v instanceof String str) quote(sb, str);
        else if (v instanceof Boolean b) sb.append(b);
        else if (v instanceof Integer || v instanceof Long || v instanceof Short) sb.append(v);
        else if (v instanceof Double d) sb.append(d.isNaN() || d.isInfinite() ? "0" : BigDecimal.valueOf(d).toPlainString());
        else if (v instanceof Float f) sb.append(BigDecimal.valueOf(f).toPlainString());
        else if (v instanceof BigDecimal bd) sb.append(bd.toPlainString());
        else if (v instanceof Map<?, ?> map) {
            if (map.isEmpty()) {
                sb.append("{}");
                return;
            }
            sb.append("{\n");
            int n = 0;
            for (var e : map.entrySet()) {
                pad(sb, indent + 1);
                quote(sb, String.valueOf(e.getKey()));
                sb.append(": ");
                write(sb, e.getValue(), indent + 1);
                if (++n < map.size()) sb.append(',');
                sb.append('\n');
            }
            pad(sb, indent);
            sb.append('}');
        } else if (v instanceof List<?> list) {
            if (list.isEmpty()) {
                sb.append("[]");
                return;
            }
            // 短い値だけの配列は 1 行に
            boolean flat = list.stream().allMatch(x -> x == null || x instanceof Number || x instanceof Boolean
                    || (x instanceof String str && str.length() < 40)) && list.size() <= 12;
            if (flat) {
                sb.append('[');
                for (int k = 0; k < list.size(); k++) {
                    if (k > 0) sb.append(", ");
                    write(sb, list.get(k), indent);
                }
                sb.append(']');
                return;
            }
            sb.append("[\n");
            for (int k = 0; k < list.size(); k++) {
                pad(sb, indent + 1);
                write(sb, list.get(k), indent + 1);
                if (k + 1 < list.size()) sb.append(',');
                sb.append('\n');
            }
            pad(sb, indent);
            sb.append(']');
        } else quote(sb, String.valueOf(v));
    }

    private static void pad(StringBuilder sb, int indent) {
        sb.append("  ".repeat(indent));
    }

    private static void quote(StringBuilder sb, String s) {
        sb.append('"');
        for (int k = 0; k < s.length(); k++) {
            char c = s.charAt(k);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        sb.append('"');
    }

    /*================================================================ 取り出しの補助 */

    @SuppressWarnings("unchecked")
    public static Map<String, Object> obj(Object v) {
        return v instanceof Map<?, ?> m ? (Map<String, Object>) m : new LinkedHashMap<>();
    }

    @SuppressWarnings("unchecked")
    public static List<Object> arr(Object v) {
        return v instanceof List<?> l ? (List<Object>) l : new ArrayList<>();
    }

    public static String str(Object v, String def) {
        return v == null ? def : String.valueOf(v);
    }

    public static int num(Object v, int def) {
        return v instanceof Number n ? n.intValue() : def;
    }

    public static double dbl(Object v, double def) {
        return v instanceof Number n ? n.doubleValue() : def;
    }

    public static boolean bool(Object v, boolean def) {
        return v instanceof Boolean b ? b : def;
    }

    public static List<String> strings(Object v) {
        var out = new ArrayList<String>();
        for (var x : arr(v)) out.add(String.valueOf(x));
        return out;
    }
}
