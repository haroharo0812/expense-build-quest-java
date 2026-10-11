package buildquest.app.art;

import buildquest.app.art.StageArt.Ctx;
import buildquest.app.art.StageArt.Painter;
import buildquest.app.engine.PixelCanvas;
import buildquest.app.engine.PixelCanvas.FontSize;
import buildquest.core.classfile.ClassFile;
import buildquest.core.facts.ProjectFacts;
import buildquest.core.lang.MiniLexer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static buildquest.app.art.StageArt.*;
import static buildquest.core.pixel.Palette.*;

/** ステージ 3: 翻訳工場 (javac によるコンパイルと、できた class ファイル)。 */
public final class Art3 {
    private Art3() { }

    /** PasswordHasher.java の 25 行目 (本物の 1 行)。 */
    public static final String LEX_LINE = "public static final int Iterations = 100_000;";

    /** 控え: verify のソース (題材が無いとき)。 */
    public static final List<String> VERIFY_FALLBACK = List.of(
            "public static boolean verify(String password, byte[] expectedHash, byte[] salt) {",
            "    if (expectedHash == null || salt == null) return false;",
            "    var actual = derive(password, salt);",
            "    return MessageDigest.isEqual(actual, expectedHash);",
            "}");

    static void register(Map<String, Painter> m) {
        m.put("s3_lexer", Art3::lexer);
        m.put("s3_tree", Art3::tree);
        m.put("s3_semantic", Art3::semantic);
        m.put("s3_error", Art3::error);
        m.put("s3_bytecode", Art3::bytecode);
        m.put("s3_inline", Art3::inline);
        m.put("s3_indy", Art3::indy);
        m.put("s3_lambda", Art3::lambda);
        m.put("s3_output", Art3::output);
    }

    static List<String> src(Ctx x, String key, List<String> fallback) {
        var l = x.facts().bc(key);
        return l.isEmpty() ? fallback : l;
    }

    static void lexer(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 16);
        int lineW = PixelCanvas.measure(LEX_LINE);
        int lx = 192 - lineW / 2;
        c.fill(lx - 6, 20, lineW + 12, 20, Black);
        c.text(LEX_LINE, lx, 24, White);
        var toks = MiniLexer.significant(LEX_LINE);
        int cur = Math.min(toks.size() - 1, (int) (t / 0.45));
        var tk = toks.get(cur);
        int sx = lx + PixelCanvas.measure(LEX_LINE.substring(0, tk.start()));
        c.rect(sx - 2, 21, PixelCanvas.measure(tk.text()) + 4, 18, Yellow);
        c.fill(sx - 2, 41, PixelCanvas.measure(tk.text()) + 4, 2, Yellow);
        int bx = 12, by = 58;
        for (int i = 0; i <= cur; i++) {
            var tok = toks.get(i);
            int w = Math.max(PixelCanvas.measure(tok.text()), PixelCanvas.measure(MiniLexer.kindName(tok.kind()), FontSize.SMALL)) + 10;
            if (bx + w > 372) {
                bx = 12;
                by += 40;
            }
            int col = tokenColor(tok.kind());
            int drop = (int) ((1 - ease(p(t, i * 0.45, 0.3))) * 20);
            c.fill(bx, by - drop, w, 18, Black);
            c.rect(bx, by - drop, w, 18, col);
            c.textCenter(tok.text(), bx + w / 2, by + 3 - drop, col);
            c.textCenter(MiniLexer.kindName(tok.kind()), bx + w / 2, by + 21 - drop, col, FontSize.SMALL);
            bx += w + 6;
        }
        robot(c, 344, 108, t, JAVAC_REMAP, 1);
    }

    static void tree(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 16);
        // (表示, 種類, 親, x, 段) ── 種類は javac の構文木 (com.sun.source.tree.Tree.Kind) の名前
        Object[][] nodes = {
            {"Iterations", "VARIABLE (フィールド宣言)", -1, 192, 0},
            {"public static final", "MODIFIERS (修飾子)", 0, 70, 1},
            {"int", "PRIMITIVE_TYPE (型)", 0, 192, 1},
            {"=", "初期値", 0, 314, 1},
            {"100000", "INT_LITERAL (整数)", 3, 314, 2},
        };
        for (int i = 0; i < nodes.length; i++) {
            if (t < i * 0.4) break;
            var text = (String) nodes[i][0];
            var kind = (String) nodes[i][1];
            int parent = (int) nodes[i][2];
            int nx = (int) nodes[i][3];
            int lv = (int) nodes[i][4];
            int y = 22 + lv * 36;
            if (parent >= 0) {
                int pxx = (int) nodes[parent][3];
                int pl = (int) nodes[parent][4];
                c.line(pxx, 22 + pl * 36 + 24, nx, y - 1, Silver);
            }
            int col = lv == 0 ? Yellow : kind.startsWith("MODIFIERS") ? Sky : kind.startsWith("INT") ? Pink : White;
            int w = Math.max(PixelCanvas.measure(text), PixelCanvas.measure(kind, FontSize.SMALL)) + 8;
            c.fill(nx - w / 2, y, w, 25, Black);
            c.rect(nx - w / 2, y, w, 25, col);
            c.textCenter(text, nx, y + 2, col);
            c.textCenter(kind, nx, y + 14, Silver, FontSize.SMALL);
        }
        if (t > 2.2) c.label("100_000 の _ は読みやすさ用。値は 100000", 120, 130, Black, Yellow);
    }

    static void semantic(PixelCanvas c, double t, Ctx x) {
        bg(c, Navy);
        int cur = Math.min(4, (int) (t / 0.8));
        int[] lineOf = {0, 1, 2, 3, 3};
        var source = src(x, "src.verify", VERIFY_FALLBACK);
        codePanel(c, 6, 17, 372, source, lineOf[cur], "PasswordHasher.java");
        String[] checks = {
            "password : String / expectedHash, salt : byte[]",
            "expectedHash == null || salt == null  → boolean",
            "derive(String, byte[]) → byte[]   var actual は byte[] と推論",
            "MessageDigest.isEqual(byte[], byte[]) → boolean",
            "戻り値 boolean = 宣言した型 boolean",
        };
        int top = 17 + source.size() * 10 + 22;
        for (int i = 0; i <= cur; i++) {
            int y = top + i * 10;
            c.text(checks[i], 22, y, i == cur ? White : Silver, FontSize.SMALL);
            if (t > i * 0.8 + 0.5) check(c, 10, y + 1, Green);
        }
        int my = 32 + lineOf[cur] * 10;
        c.circle(360, my, 6, Yellow, false);
        c.line(364, my + 4, 370, my + 10, Yellow);
    }

    static void error(PixelCanvas c, double t, Ctx x) {
        bg(c, Navy);
        var bad = List.of("class Example {", "    void m() {", "        String s = 1;", "    }", "}");
        codePanel(c, 6, 17, 200, bad, -1, "Example.java (わざと間違える)");
        int ux = 12 + PixelCanvas.measure("        String s = ", FontSize.SMALL);
        for (int i = 0; i < 6; i++) c.pixel(ux + i, 61 + (i % 2), Red);

        var j = x.javac();
        boolean live = j != null && !j.message().isEmpty();
        var msg = live ? j.message().lines().findFirst().orElse("") : "不適合な型: intをStringに変換できません:";
        c.appWindow(6, 84, 372, 40, live ? "この PC の javac (javax.tools) が出したエラー" : "javac のエラー (控え)", Red, Black);
        if (t > 0.6) {
            cross(c, 12, 99, 5, Red);
            var ml = PixelCanvas.wrap("Example.java:" + (live ? j.line() : 3) + ": エラー: " + msg, 344, FontSize.SMALL);
            for (int i = 0; i < ml.size() && i < 2; i++) c.text(ml.get(i), 24, 98 + i * 10, White, FontSize.SMALL);
            if (live) c.text("(" + j.code() + ")", 230, 114, Slate, FontSize.SMALL);
        }
        if (t > 1.2) {
            block(c, 240, 24, 110, 30, "Example.class", Slate, Silver);
            cross(c, 286, 30, 18, Red);
            c.text("作られない", 270, 58, Red, FontSize.SMALL);
        }
        if (t > 1.8) c.text("エラーを直すまで、先へは進めない", 12, 128, Yellow, FontSize.SMALL);
    }

    /** バイトコードの窓。cursor の命令を光らせる。 */
    static void bytecodeWindow(PixelCanvas c, double t, Ctx x, List<String> lines, String title, int y0, int rows, int cursor) {
        c.appWindow(6, y0, 372, rows * 10 + 16, title, Lavender, Black);
        int first = Math.max(0, Math.min(cursor - rows / 2, lines.size() - rows));
        for (int i = 0; i < rows && first + i < lines.size(); i++) {
            int ln = first + i;
            int y = y0 + 14 + i * 10;
            if (ln == cursor) c.fill(8, y - 1, 368, 10, Plum);
            bytecodeLine(c, lines.get(ln), 12, y, 360, ln == cursor);
        }
    }

    /** 公式の説明の帯の位置 (この下は会話窓)。 */
    static final int NOTE_Y = 120;

    static void bytecode(PixelCanvas c, double t, Ctx x) {
        bg(c, Navy);
        var f = x.facts();
        var od = x.official();
        c.fill(6, 17, 372, 24, Black);
        c.rect(6, 17, 372, 24, Silver);
        String[] head = {"CA FE BA BE", "00 00", String.format("00 %02X", f.majorVersion), String.format("%04X", f.poolCount)};
        String[] cap = {"印 (magic)", "minor " + f.minorVersion, "major " + f.majorVersion, "定数 " + f.poolCount + " 枠"};
        int hx = 12;
        for (int i = 0; i < head.length; i++) {
            if (t < i * 0.4) break;
            int w = Math.max(PixelCanvas.measure(head[i], FontSize.SMALL), PixelCanvas.measure(cap[i], FontSize.SMALL)) + 8;
            c.fill(hx, 19, w, 10, i == 0 ? Orange : i == 2 ? Yellow : Slate);
            c.textCenter(head[i], hx + w / 2, 19, Black, FontSize.SMALL);
            c.textCenter(cap[i], hx + w / 2, 30, White, FontSize.SMALL);
            hx += w + 4;
        }
        if (t > 1.6) {
            var se = od == null ? "" : od.javaSeOfMajor(f.majorVersion);
            c.text(se.isEmpty() ? "→ Java " + ClassFile.javaVersionOf(f.majorVersion) : "→ Java SE " + se + " (表 1.2-A)", hx + 2, 24, Yellow, FontSize.SMALL);
        }
        var lines = f.bc("verify");
        int cursor = lines.isEmpty() ? 0 : (int) (loop(t, lines.size() * 0.8) / 0.8);
        bytecodeWindow(c, t, x, lines, f.bytecodeLive ? "verify のバイトコード (target\\classes の本物を逆アセンブル)" : "verify のバイトコード (控え)", 43, 6, cursor);
        if (!lines.isEmpty()) officialNote(c, od, mnemonicOf(lines.get(cursor)), NOTE_Y);
    }

    static void inline(PixelCanvas c, double t, Ctx x) {
        bg(c, Navy);
        var f = x.facts();
        var source = src(x, "src.derive", List.of("public static byte[] derive(String password, byte[] salt) {",
                "    return pbkdf2Sha256(utf8(password == null ? \"\" : password), salt, Iterations, KeySize);", "}"));
        var mid = source.size() > 1 ? List.of(source.get(1).strip()) : source;
        codePanel(c, 6, 17, 372, mid, 0, "PasswordHasher.derive (ソースの 2 行目)");
        var lines = f.bc("derive");
        int hot = -1;
        for (int i = 0; i < lines.size(); i++) if (lines.get(i).contains("ldc") && lines.get(i).contains("100000")) hot = i;
        int y0 = 48, rows = 5;
        bytecodeWindow(c, t, x, lines, "derive のバイトコード", y0, rows, hot < 0 ? 0 : hot);
        int first = Math.max(0, Math.min((hot < 0 ? 0 : hot) - rows / 2, lines.size() - rows));
        if (t > 0.8)
            for (int i = 0; i < rows && first + i < lines.size(); i++) {
                var l = lines.get(first + i);
                int y = y0 + 14 + i * 10;
                if (l.contains("ldc") && l.contains("100000")) c.label("← Iterations の値", 250, y, Black, Yellow);
                if (l.contains("bipush") && l.endsWith("32")) c.label("← KeySize の値", 250, y, Black, Yellow);
            }
        officialNote(c, x.official(), "ldc", NOTE_Y);
    }

    /** \u0001 (差し込み口) を ◆ にして見せる。 */
    static String showRecipe(String r) {
        return r.replace('\u0001', '◆').replace("\n", "\\n");
    }

    static void indy(PixelCanvas c, double t, Ctx x) {
        bg(c, Navy);
        var f = x.facts();
        var srcLine = f.note("src.concat").isEmpty()
                ? ": LoginResult.fail(\"連続して\" + MaxFailedAttempts + \"回失敗したため、アカウントを\" + LockDuration.toMinutes() + \"分間ロックしました。\");"
                : f.note("src.concat");
        c.appWindow(6, 17, 372, 34, "AuthService.login (ソース)", Sky, Black);
        var wl = PixelCanvas.wrap(srcLine, 360, FontSize.SMALL);
        for (int i = 0; i < wl.size() && i < 2; i++) c.text(wl.get(i), 12, 30 + i * 10, White, FontSize.SMALL);

        var lines = f.bc("concat");
        bytecodeWindow(c, t, x, lines, "バイトコード (抜粋)", 53, Math.max(1, Math.min(3, lines.size())), lines.size() - 1);
        if (t > 0.8) {
            c.fill(6, 98, 372, 21, Black);
            c.rect(6, 98, 372, 21, Orange);
            c.text("ブートストラップ: " + PixelCanvas.ellipsis(simpleHandle(f.note("concat.bsm")), 270, FontSize.SMALL), 10, 99, Orange, FontSize.SMALL);
            var recipe = showRecipe(f.note("concat.recipe").isEmpty() ? "連続して5回失敗したため、アカウントを\u0001分間ロックしました。" : f.note("concat.recipe"));
            c.text("レシピ: " + recipe, 10, 108, White, FontSize.SMALL);
            if (blink(t, 1.5)) {
                int px = 10 + PixelCanvas.measure("レシピ: 連続して", FontSize.SMALL);
                c.rect(px - 1, 107, 7, 11, Yellow);
            }
        }
        officialNote(c, x.official(), "invokedynamic", NOTE_Y);
    }

    /** "REF_invokeStatic java/lang/invoke/StringConcatFactory.makeConcatWithConstants:(…)" → StringConcatFactory.makeConcatWithConstants */
    static String simpleHandle(String h) {
        if (h.isEmpty()) return "StringConcatFactory.makeConcatWithConstants";
        var s = h.replaceFirst("^REF_\\w+ ", "");
        int colon = s.indexOf(':');
        if (colon > 0) s = s.substring(0, colon);
        int slash = s.lastIndexOf('/');
        return slash >= 0 ? s.substring(slash + 1) : s;
    }

    static void lambda(PixelCanvas c, double t, Ctx x) {
        bg(c, Navy);
        var f = x.facts();
        var srcLine = f.note("src.lambda").isEmpty() ? "var row = db.queryFirst(sql, r -> {" : f.note("src.lambda");
        c.appWindow(6, 17, 372, 22, "AuthService.login (ソース)", Sky, Black);
        c.text(srcLine, 12, 30, White, FontSize.SMALL);
        int at = srcLine.indexOf("r ->");
        if (at >= 0 && blink(t, 1.5)) {
            int ax = 12 + PixelCanvas.measure(srcLine.substring(0, at), FontSize.SMALL);
            c.rect(ax - 1, 29, PixelCanvas.measure("r -> {", FontSize.SMALL) + 2, 10, Yellow);
        }
        var lines = f.bc("lambda");
        bytecodeWindow(c, t, x, lines, "バイトコード", 41, 1, 0);
        if (t > 0.6) {
            c.fill(6, 69, 372, 22, Black);
            c.rect(6, 69, 372, 22, Orange);
            c.text("ブートストラップ: " + simpleHandle(f.note("lambda.bsm").isEmpty() ? "LambdaMetafactory.metafactory" : f.note("lambda.bsm")), 10, 70, Orange, FontSize.SMALL);
            c.text("本体: " + simpleHandle(f.note("lambda.impl").isEmpty() ? "AuthService.lambda$login$0" : f.note("lambda.impl")) + "(Row)", 10, 80, White, FontSize.SMALL);
        }
        if (t > 1.4) {
            var ms = f.bc("lambdaMethods");
            c.text("AuthService.class の隠しメソッド " + ms.size() + " 個 (javac が作った)", 10, 95, Yellow, FontSize.SMALL);
            var login = ms.stream().filter(s -> s.startsWith("lambda$login$")).findFirst().orElse(ms.isEmpty() ? "" : ms.get(0));
            c.text(PixelCanvas.ellipsis(login, 360, FontSize.SMALL), 16, 106, Silver, FontSize.SMALL);
        }
        officialNote(c, x.official(), "invokedynamic", NOTE_Y);
    }

    static void output(PixelCanvas c, double t, Ctx x) {
        bg(c, Slate);
        var f = x.facts();
        c.appWindow(6, 17, 186, 128, "target\\classes\\kikan\\app", Sky, White);
        var names = f.bc("appClasses");
        for (int i = 0; i < names.size() && i < 9; i++) {
            if (t < i * 0.12) break;
            var n = names.get(i);
            boolean inner = n.contains("$");
            c.fill(12, 33 + i * 10, 7, 7, inner ? Orange : Green);
            c.text(PixelCanvas.ellipsis(n, 160, FontSize.SMALL), 22, 32 + i * 10, inner ? Brown : Navy, FontSize.SMALL);
        }
        c.fill(12, 125, 7, 6, Green);
        c.text("普通", 22, 124, Navy, FontSize.SMALL);
        c.fill(56, 125, 7, 6, Orange);
        c.text("$ 付き (入れ子)", 66, 124, Navy, FontSize.SMALL);

        c.window(198, 17, 180, 128, Black, Yellow);
        c.text(".java " + ProjectFacts.n0(f.totalFiles()) + " → .class " + ProjectFacts.n0(f.classFiles), 206, 25, Yellow, FontSize.SMALL);
        c.text("javac が補ったもの (実数)", 206, 40, White, FontSize.SMALL);
        var cm = f.compilerMade;
        String[][] rows = {
            {"lambda$ 隠しメソッド", ProjectFacts.n0(cm.getOrDefault("lambdaMethods", 0))},
            {"文字列連結の indy", ProjectFacts.n0(cm.getOrDefault("concatBootstraps", 0))},
            {"ラムダの indy", ProjectFacts.n0(cm.getOrDefault("lambdaBootstraps", 0))},
            {"record の ObjectMethods", ProjectFacts.n0(cm.getOrDefault("objectMethodsBootstraps", 0))},
            {"<clinit> (static 初期化)", ProjectFacts.n0(cm.getOrDefault("clinit", 0))},
        };
        for (int i = 0; i < rows.length; i++) {
            if (t < 0.8 + i * 0.3) break;
            c.text(rows[i][0], 210, 54 + i * 12, Silver, FontSize.SMALL);
            c.text(rows[i][1], 370 - PixelCanvas.measure(rows[i][1], FontSize.SMALL), 54 + i * 12, Yellow, FontSize.SMALL);
        }
        if (t > 2.5) c.text("record のクラス  " + ProjectFacts.n0(cm.getOrDefault("records", 0)), 210, 116, Green, FontSize.SMALL);
        if (t > 2.8) c.text("テスト用 .class " + ProjectFacts.n0(f.testClassFiles) + " (別)", 210, 129, Slate, FontSize.SMALL);
    }
}
