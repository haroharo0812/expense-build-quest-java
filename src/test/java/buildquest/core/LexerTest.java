package buildquest.core;

import buildquest.app.art.Art3;
import buildquest.core.lang.JavaSourceStats;
import buildquest.core.lang.JavacProbe;
import buildquest.core.lang.MiniLexer;
import buildquest.core.lang.MiniLexer.Kind;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 小さな Java レキサー・書き方の数え方・javac の呼び出し。 */
class LexerTest {

    @Test
    void lexLineSplitsIntoExpectedTokens() {
        var toks = MiniLexer.significant(Art3.LEX_LINE);
        assertEquals(List.of("public", "static", "final", "int", "Iterations", "=", "100_000", ";"),
                toks.stream().map(MiniLexer.Token::text).toList());
        assertEquals(List.of(Kind.KEYWORD, Kind.KEYWORD, Kind.KEYWORD, Kind.KEYWORD, Kind.IDENTIFIER, Kind.PUNCTUATION,
                Kind.NUMBER, Kind.PUNCTUATION), toks.stream().map(MiniLexer.Token::kind).toList());
    }

    @Test
    void stringsCommentsAndArrows() {
        var toks = MiniLexer.significant("var s = \"a\\\"b\"; // メモ");
        assertEquals(Kind.KEYWORD, toks.get(0).kind());
        assertEquals("\"a\\\"b\"", toks.get(3).text());
        assertEquals(Kind.STRING, toks.get(3).kind());
        assertEquals(Kind.COMMENT, toks.get(5).kind());
        var lam = MiniLexer.significant("r -> r::get");
        assertEquals(List.of("r", "->", "r", "::", "get"), lam.stream().map(MiniLexer.Token::text).toList());
    }

    @Test
    void tokensKeepTheirStartPositions() {
        var line = "    return MessageDigest.isEqual(actual, expectedHash);";
        for (var t : MiniLexer.tokenize(line)) assertEquals(t.text(), line.substring(t.start(), t.start() + t.text().length()));
        assertEquals(line, String.join("", MiniLexer.tokenize(line).stream().map(MiniLexer.Token::text).toList()));
    }

    @Test
    void featureCountsIgnoreCommentsAndStrings() {
        var src = """
                // record Fake(int a) と var x = 1 -> コメントの中は数えない
                public record Pair(int a, int b) { }
                class A {
                    String s = "case X -> y";
                    String block = \"""
                        record Inside(int q) { }
                        \""";
                    void m(Object o) {
                        var n = 1;
                        Runnable r = () -> { };
                        if (o instanceof String str) { }
                        int k = switch (n) { case 1 -> 2; default -> 3; };
                        switch (o) { case Integer i -> { } default -> { } }
                    }
                }
                """;
        var m = new LinkedHashMap<String, Integer>();
        JavaSourceStats.count(src, m);
        assertEquals(1, m.get("record"));
        assertEquals(1, m.get("var"));
        assertEquals(1, m.get("textBlock"));
        assertEquals(1, m.get("instanceofPattern"));
        assertEquals(4, m.get("switchArrow"));
        assertEquals(1, m.get("switchPattern"));
        assertEquals(1, m.get("lambda"));
    }

    @Test
    void javacReportsTheTypeErrorInJapanese() {
        var r = JavacProbe.compileBroken();
        assertNotNull(r, "javac (jdk.compiler) が使えない");
        assertFalse(r.success());
        assertEquals("compiler.err.prob.found.req", r.code());
        assertTrue(r.message().contains("不適合な型"), r.message());
        assertEquals(3, r.line());
    }

    @Test
    void javacAcceptsCorrectSource() {
        var r = JavacProbe.compile("class Ok { int m() { return 1; } }");
        assertNotNull(r);
        assertTrue(r.success());
    }
}
