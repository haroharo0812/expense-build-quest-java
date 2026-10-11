package buildquest.core.lang;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * ソースの中の「新しめの書き方」を数える。
 * コメントと文字列 (テキストブロックを含む) の中身は先に空白へ置き換えてから数えるので、
 * 説明文の中の "record" や "->" は数えない。
 */
public final class JavaSourceStats {
    private JavaSourceStats() { }

    /** 数える書き方 (キー → 日本語の名前)。並びは画面に出す順。 */
    public static final Map<String, String> FEATURES = new LinkedHashMap<>();

    static {
        FEATURES.put("lambda", "ラムダ式 (x -> …)");
        FEATURES.put("var", "var (型の推論)");
        FEATURES.put("switchArrow", "switch の矢印 (case … ->)");
        FEATURES.put("textBlock", "テキストブロック (\"\"\")");
        FEATURES.put("instanceofPattern", "instanceof のパターン");
        FEATURES.put("record", "record (データの型)");
        FEATURES.put("switchPattern", "switch のパターン (case 型 変数 ->)");
    }

    private static final Pattern RECORD = Pattern.compile("\\brecord\\s+[A-Z]\\w*\\s*[(<]");
    private static final Pattern VAR = Pattern.compile("\\bvar\\s+[A-Za-z_]\\w*\\s*[=:]");
    private static final Pattern CASE_ARROW = Pattern.compile("\\bcase\\b[^:;{}]*?->");
    private static final Pattern DEFAULT_ARROW = Pattern.compile("\\bdefault\\s*->");
    private static final Pattern INSTANCEOF_PATTERN = Pattern.compile("\\binstanceof\\s+(?:final\\s+)?[A-Z][\\w.]*(?:<[^>]*>)?\\s+[a-z_]\\w*");
    private static final Pattern SWITCH_PATTERN = Pattern.compile("\\bcase\\s+[A-Z][\\w.]*(?:<[^>]*>)?\\s+[a-z_]\\w*\\s*(?:when\\b[^-]*)?->");
    private static final Pattern ARROW = Pattern.compile("->");

    /** 1 ファイル分を数えて total に足す。 */
    public static void count(String source, Map<String, Integer> total) {
        var stripped = new StringBuilder(source.length());
        int textBlocks = strip(source, stripped);
        var code = stripped.toString();
        int caseArrows = countOf(CASE_ARROW, code) + countOf(DEFAULT_ARROW, code);
        add(total, "record", countOf(RECORD, code));
        add(total, "var", countOf(VAR, code));
        add(total, "switchArrow", caseArrows);
        add(total, "textBlock", textBlocks);
        add(total, "instanceofPattern", countOf(INSTANCEOF_PATTERN, code));
        add(total, "switchPattern", countOf(SWITCH_PATTERN, code));
        add(total, "lambda", Math.max(0, countOf(ARROW, code) - caseArrows));
    }

    private static void add(Map<String, Integer> m, String key, int n) {
        m.merge(key, n, Integer::sum);
    }

    private static int countOf(Pattern p, String s) {
        int n = 0;
        var m = p.matcher(s);
        while (m.find()) n++;
        return n;
    }

    /** コメント・文字列・文字リテラルを空白にする。戻り値はテキストブロックの数。 */
    static int strip(String s, StringBuilder out) {
        int i = 0, blocks = 0, n = s.length();
        while (i < n) {
            char c = s.charAt(i);
            if (c == '/' && i + 1 < n && s.charAt(i + 1) == '/') {
                while (i < n && s.charAt(i) != '\n') {
                    out.append(' ');
                    i++;
                }
            } else if (c == '/' && i + 1 < n && s.charAt(i + 1) == '*') {
                int end = s.indexOf("*/", i + 2);
                end = end < 0 ? n : end + 2;
                blank(s, i, end, out);
                i = end;
            } else if (s.startsWith("\"\"\"", i)) {
                int end = s.indexOf("\"\"\"", i + 3);
                while (end > 0 && s.charAt(end - 1) == '\\') end = s.indexOf("\"\"\"", end + 1);
                end = end < 0 ? n : end + 3;
                blocks++;
                out.append('"');
                blank(s, i + 1, end - 1, out);
                out.append('"');
                i = end;
            } else if (c == '"' || c == '\'') {
                int j = i + 1;
                while (j < n && s.charAt(j) != c && s.charAt(j) != '\n') {
                    if (s.charAt(j) == '\\') j++;
                    j++;
                }
                j = Math.min(j + 1, n);
                out.append(c);
                blank(s, i + 1, j - 1, out);
                out.append(c);
                i = j;
            } else {
                out.append(c);
                i++;
            }
        }
        return blocks;
    }

    private static void blank(String s, int from, int to, StringBuilder out) {
        for (int k = from; k < to && k < s.length(); k++) out.append(s.charAt(k) == '\n' ? '\n' : ' ');
    }
}
