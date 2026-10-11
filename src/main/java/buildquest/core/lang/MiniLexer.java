package buildquest.core.lang;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 字句解析の様子を見せるための小さな Java レキサー。
 * 1 行分を、キーワード / 識別子 / 数値 / 文字列 / 記号 / コメント / 空白 に切る。
 * (本物の javac はユニコードエスケープやテキストブロックも扱うが、ここでは解説に要る範囲だけ。)
 */
public final class MiniLexer {
    private MiniLexer() { }

    public enum Kind { KEYWORD, IDENTIFIER, NUMBER, STRING, PUNCTUATION, COMMENT, WHITESPACE }

    public record Token(Kind kind, String text, int start) { }

    /** JLS 3.9 のキーワード (予約語) と、文脈で意味を持つ var / record / yield など。 */
    public static final Set<String> KEYWORDS = Set.of(
            "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class", "const",
            "continue", "default", "do", "double", "else", "enum", "extends", "final", "finally", "float",
            "for", "goto", "if", "implements", "import", "instanceof", "int", "interface", "long", "native",
            "new", "package", "private", "protected", "public", "return", "short", "static", "strictfp", "super",
            "switch", "synchronized", "this", "throw", "throws", "transient", "try", "void", "volatile", "while",
            "true", "false", "null", "var", "record", "yield", "sealed", "permits", "non-sealed");

    private static final String[] MULTI = {">>>=", "<<=", ">>=", ">>>", "->", "::", "==", "!=", "<=", ">=", "&&", "||",
        "++", "--", "+=", "-=", "*=", "/=", "&=", "|=", "^=", "%="};

    public static List<Token> tokenize(String line) {
        var tokens = new ArrayList<Token>();
        int i = 0;
        while (i < line.length()) {
            char c = line.charAt(i);
            int start = i;
            if (Character.isWhitespace(c)) {
                while (i < line.length() && Character.isWhitespace(line.charAt(i))) i++;
                tokens.add(new Token(Kind.WHITESPACE, line.substring(start, i), start));
            } else if (c == '/' && i + 1 < line.length() && line.charAt(i + 1) == '/') {
                tokens.add(new Token(Kind.COMMENT, line.substring(i), start));
                i = line.length();
            } else if (c == '/' && i + 1 < line.length() && line.charAt(i + 1) == '*') {
                int end = line.indexOf("*/", i + 2);
                i = end < 0 ? line.length() : end + 2;
                tokens.add(new Token(Kind.COMMENT, line.substring(start, i), start));
            } else if (c == '*' && line.strip().startsWith("*") && tokens.stream().allMatch(t -> t.kind() == Kind.WHITESPACE)) {
                // Javadoc の続きの行 (" * …")
                tokens.add(new Token(Kind.COMMENT, line.substring(i), start));
                i = line.length();
            } else if (c == '"' || c == '\'') {
                i++;
                while (i < line.length() && line.charAt(i) != c) {
                    if (line.charAt(i) == '\\') i++;
                    i++;
                }
                i = Math.min(i + 1, line.length());
                tokens.add(new Token(Kind.STRING, line.substring(start, i), start));
            } else if (Character.isDigit(c)) {
                while (i < line.length() && (Character.isLetterOrDigit(line.charAt(i)) || line.charAt(i) == '_' || line.charAt(i) == '.')) i++;
                tokens.add(new Token(Kind.NUMBER, line.substring(start, i), start));
            } else if (Character.isJavaIdentifierStart(c)) {
                i++;
                while (i < line.length() && Character.isJavaIdentifierPart(line.charAt(i))) i++;
                var word = line.substring(start, i);
                tokens.add(new Token(KEYWORDS.contains(word) ? Kind.KEYWORD : Kind.IDENTIFIER, word, start));
            } else {
                String multi = null;
                for (var p : MULTI)
                    if (line.startsWith(p, i)) {
                        multi = p;
                        break;
                    }
                i += multi != null ? multi.length() : 1;
                tokens.add(new Token(Kind.PUNCTUATION, line.substring(start, i), start));
            }
        }
        return tokens;
    }

    /** 空白を除いたトークン。 */
    public static List<Token> significant(String line) {
        return tokenize(line).stream().filter(t -> t.kind() != Kind.WHITESPACE).toList();
    }

    public static String kindName(Kind k) {
        return switch (k) {
            case KEYWORD -> "キーワード";
            case IDENTIFIER -> "識別子";
            case NUMBER -> "数値";
            case STRING -> "文字列";
            case PUNCTUATION -> "記号";
            case COMMENT -> "コメント";
            case WHITESPACE -> "空白";
        };
    }
}
