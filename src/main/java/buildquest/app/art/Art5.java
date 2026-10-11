package buildquest.app.art;

import buildquest.app.art.StageArt.Ctx;
import buildquest.app.art.StageArt.Painter;
import buildquest.app.engine.PixelCanvas;
import buildquest.app.engine.PixelCanvas.FontSize;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static buildquest.app.art.StageArt.*;
import static buildquest.core.pixel.Palette.*;

/** ステージ 5: プログラムの目覚め (起動係・クラスローダー・リンク・初期化・JIT・EDT)。 */
public final class Art5 {
    private Art5() { }

    /** Program.main (expense-accounting-java の kikan.app.Program を短くしたもの)。 */
    public static final List<String> MAIN_SOURCE = List.of(
            "public static void main(String[] args) {",
            "    Thread.setDefaultUncaughtExceptionHandler(…); // 例外の受け皿",
            "    SwingUtilities.invokeLater(() -> {   // ここから先は EDT",
            "        settings = AppSettings.load();   // appsettings.json",
            "        var session = new Session(settings);",
            "        var error = session.db.testConnection(); // SELECT 1",
            "        while (error != null) { /* 接続設定画面 */ }",
            "        new ShellContext(session).start();",
            "    });",
            "}");

    static void register(Map<String, Painter> m) {
        m.put("s5_launcher", Art5::launcher);
        m.put("s5_classload", Art5::classload);
        m.put("s5_link", Art5::link);
        m.put("s5_clinit", Art5::clinit);
        m.put("s5_jit", Art5::jit);
        m.put("s5_live", Art5::live);
        m.put("s5_main", Art5::main);
        m.put("s5_ping", Art5::ping);
        m.put("s5_edt", Art5::edt);
        m.put("s5_shell", Art5::shell);
    }

    static void launcher(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 16);
        c.sprite("app", 8, 22, 2);
        double k = loop(t, 5.0);
        cursor(c, 22, 34);
        if (k > 0.3 && k < 0.45 || k > 0.6 && k < 0.75) c.circle(22, 34, 7, Yellow, false);
        Object[][] chain = {
            {"WorkflowKikanJava.exe", "起動係 (ランチャー)", Sky},
            {"app\\….cfg", "classpath とオプション", Silver},
            {"runtime\\bin\\jli.dll", "起動の共通部分", Lavender},
            {"server\\jvm.dll", "JVM 本体 (HotSpot)", Green},
            {"Program.main", "入口のメソッド", Yellow},
        };
        for (int i = 0; i < chain.length; i++) {
            int bx = 44;
            int by = 20 + i * 21;
            boolean lit = t > 0.3 + i * 0.6;
            block(c, bx, by, 130, 15, (String) chain[i][0], lit ? (int) chain[i][2] : Slate, lit ? Black : Silver);
            if (lit) c.text((String) chain[i][1], bx + 136, by + 3, White, FontSize.SMALL);
            if (i < chain.length - 1) c.arrow(bx + 65, by + 15, bx + 65, by + 20, lit ? Yellow : Slate);
        }
        var cfg = x.facts().imageCfg;
        if (!cfg.isEmpty() && t > 2.8) {
            c.fill(0, 126, PixelCanvas.W, 14, Black);
            c.text(".cfg (配置済みの本物): " + PixelCanvas.ellipsis(String.join("  ", cfg.subList(1, Math.min(3, cfg.size()))), 260, FontSize.SMALL),
                    4, 128, Silver, FontSize.SMALL);
        }
    }

    /** このゲームの JVM で、そのクラスを読んだローダーの名前。 */
    static String loaderOf(String className) {
        try {
            var cls = Class.forName(className, false, Art5.class.getClassLoader());
            var l = cls.getClassLoader();
            return l == null ? "bootstrap (null)" : String.valueOf(l.getName());
        } catch (Throwable ex) {
            return "?";
        }
    }

    static void classload(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 16);
        robot(c, 8, 60, t, JVM_REMAP, 3);
        c.labelCenter("JVM", 26, 48, Black, Sky);
        Object[][] loaders = {
            {"起動用 (bootstrap)", "java.base の String など", "java.lang.String", Sky},
            {"プラットフォーム用", "java.sql などの部品", "java.sql.Connection", Lavender},
            {"アプリ用 (app)", "classpath の自作クラス", "buildquest.Main", Green},
        };
        for (int i = 0; i < loaders.length; i++) {
            int y = 22 + i * 36;
            boolean lit = t > 0.4 + i * 0.7;
            block(c, 70, y, 110, 16, (String) loaders[i][0], lit ? (int) loaders[i][3] : Slate, lit ? Black : Silver);
            c.text((String) loaders[i][1], 72, y + 19, lit ? White : Slate, FontSize.SMALL);
            if (lit) {
                c.arrow(182, y + 8, 196, y + 8, Yellow);
                var name = (String) loaders[i][2];
                c.text(name, 200, y + 2, White, FontSize.SMALL);
                c.text("→ " + loaderOf(name), 210, y + 13, Yellow, FontSize.SMALL);
            }
            if (i < 2) c.arrow(125, y + 30, 125, y + 36, Slate);
        }
        c.text("(このゲームの JVM で確認)", 250, 128, Silver, FontSize.SMALL);
        c.text("親に先に頼む (委譲)", 72, 128, Slate, FontSize.SMALL);
    }

    static void link(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 16);
        String[][] steps = {
            {"検証", "命令の並びと型が", "安全か確かめる", "例: aload の後に", "int の命令が来ない"},
            {"準備", "static 変数の場所を", "既定値で用意する", "LockDuration = null", "(まだ 15 分ではない)"},
            {"解決", "記号の名前を", "実物に結び付ける", "Duration.ofMinutes", "→ 本物のメソッドへ"},
        };
        for (int i = 0; i < steps.length; i++) {
            int bx = 8 + i * 125;
            boolean lit = t > 0.3 + i * 0.8;
            c.window(bx, 22, 118, 100, Black, lit ? Yellow : Slate);
            c.textCenter(steps[i][0], bx + 59, 28, lit ? Yellow : Slate);
            for (int k = 1; k < steps[i].length; k++)
                c.text(steps[i][k], bx + 8, 34 + k * 14 + (k >= 3 ? 8 : 0), lit ? (k >= 3 ? Sky : White) : Slate, FontSize.SMALL);
            if (i < 2) c.arrow(bx + 118, 72, bx + 125, 72, lit ? Yellow : Slate);
        }
        c.text("例は AuthService (int の定数 5 は、使う所に値が埋め込まれている)", 8, 127, Silver, FontSize.SMALL);
    }

    static void clinit(PixelCanvas c, double t, Ctx x) {
        bg(c, Navy);
        var f = x.facts();
        var srcLine = f.note("src.clinit").isEmpty() ? "private static final Duration LockDuration = Duration.ofMinutes(15);" : f.note("src.clinit");
        c.appWindow(6, 17, 372, 22, "AuthService.java (ソース)", Sky, Black);
        c.text(PixelCanvas.ellipsis(srcLine, 360, FontSize.SMALL), 12, 30, White, FontSize.SMALL);
        var lines = f.bc("clinit");
        int cur = lines.isEmpty() ? 0 : Math.min(lines.size() - 1, (int) (t / 0.8));
        Art3.bytecodeWindow(c, t, x, lines, "<clinit> のバイトコード (static {} として javac が作った)", 42, Math.max(1, Math.min(5, lines.size())), cur);
        if (t > lines.size() * 0.8) {
            check(c, 12, 104, Green);
            c.text("初めて AuthService を使う時に 1 度だけ実行 → LockDuration = 15 分", 24, 103, Green, FontSize.SMALL);
        }
        if (!lines.isEmpty()) officialNote(c, x.official(), mnemonicOf(lines.get(cur)), 120);
    }

    static void jit(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 16);
        Object[][] tiers = {
            {"インタプリター", "1 命令ずつ読む", Silver},
            {"C1 (段階 1〜3)", "手早く機械語に", Sky},
            {"C2 (段階 4)", "じっくり最適化", Orange},
        };
        for (int i = 0; i < tiers.length; i++) {
            int bx = 8 + i * 125;
            block(c, bx, 22, 112, 18, (String) tiers[i][0], (int) tiers[i][2], Black);
            c.text((String) tiers[i][1], bx + 4, 44, White, FontSize.SMALL);
            if (i < 2) c.arrow(bx + 112, 31, bx + 125, 31, Yellow);
        }
        // 呼ばれた回数が増えると、上の段へ (イメージ)
        String[] methods = {"PasswordHasher.pbkdf2Sha256", "Database.rewrite", "MainForm.<init>"};
        double[] speed = {600, 220, 3};
        for (int i = 0; i < methods.length; i++) {
            int y = 62 + i * 18;
            double calls = loop(t, 6) * speed[i] * 10;
            int tier = calls > 5000 ? 2 : calls > 400 ? 1 : 0;
            c.text(methods[i], 8, y, White, FontSize.SMALL);
            c.bar(160, y + 1, 120, 6, Math.min(1, calls / 6000), tier == 2 ? Orange : tier == 1 ? Sky : Silver, Slate);
            c.text(new String[] {"インタプリター", "C1", "C2"}[tier], 286, y, tier == 2 ? Orange : tier == 1 ? Sky : Silver, FontSize.SMALL);
        }
        c.label("イメージ (回数と段の境目は説明用)", 8, 116, Black, Yellow);
        var od = x.official();
        var desc = od == null ? null : od.javaOptions.get("-XX:-TieredCompilation");
        c.fill(0, 128, PixelCanvas.W, 18, Black);
        if (desc != null) {
            c.label("公式", 4, 131, Black, Lavender);
            c.text(PixelCanvas.ellipsis("java -XX:-TieredCompilation: " + desc, 350, FontSize.SMALL), 30, 131, Lavender, FontSize.SMALL);
        } else c.text("段階を分ける仕組み = 階層型コンパイル (Tiered Compilation)", 4, 131, Silver, FontSize.SMALL);
    }

    static void live(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 16);
        robot(c, 10, 54, t, JVM_REMAP, 3);
        var m = x.measured();
        c.window(64, 20, 314, 104, Black, Sky);
        c.text("このゲームの JVM (いま測った値)", 72, 26, Sky, FontSize.SMALL);
        var rows = new ArrayList<String[]>();
        rows.add(new String[] {"JVM", System.getProperty("java.vm.name", "?")});
        rows.add(new String[] {"版", Runtime.version().toString()});
        rows.add(new String[] {"読み込み済みのクラス", m.getOrDefault("loaded", "?") + " 個"});
        rows.add(new String[] {"JIT", m.getOrDefault("jit", "?")});
        rows.add(new String[] {"JIT の翻訳時間 (合計)", m.getOrDefault("jitms", "?") + " ミリ秒"});
        rows.add(new String[] {"使えるプロセッサー", Runtime.getRuntime().availableProcessors() + " 個"});
        for (int i = 0; i < rows.size(); i++) {
            if (t < i * 0.35) break;
            int y = 42 + i * 13;
            c.text(rows.get(i)[0], 72, y, Silver, FontSize.SMALL);
            c.text(PixelCanvas.ellipsis(rows.get(i)[1], 190, FontSize.SMALL), 182, y, Yellow, FontSize.SMALL);
        }
        if (t > 2.4) c.text("(ManagementFactory で JVM 自身に問い合わせた)", 72, 128, Silver, FontSize.SMALL);
    }

    static void main(PixelCanvas c, double t, Ctx x) {
        bg(c, Navy);
        int[] steps = {1, 2, 3, 5, 7};
        int cur = steps[Math.min(steps.length - 1, (int) (t / 0.9))];
        codePanel(c, 6, 17, 372, MAIN_SOURCE, cur, "Program.java (要約)");
        int y = 32 + cur * 10;
        c.fill(2, y, 4, 7, Yellow);
        c.pixel(6, y + 3, Yellow);
        var main = x.facts().bc("main");
        if (main.stream().anyMatch(s -> s.contains("invokeLater")))
            c.text("バイトコードでは invokeLater に lambda$main$… を渡す", 110, 122, Lavender, FontSize.SMALL);
    }

    static void ping(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 16);
        c.sprite("pc", 20, 50, 3);
        c.labelCenter("Java 版", 44, 38, Black, Sky);
        c.sprite("db", 300, 46, 3);
        c.labelCenter("SQL Server", 321, 34, Black, Orange);
        c.line(72, 70, 296, 70, Slate);
        c.line(72, 90, 296, 90, Slate);
        double k = loop(t, 4.0);
        if (k < 1.5) c.label("SELECT 1", lerp(74, 270, p(k, 0, 1.5)), 64, Black, Yellow);
        else if (k < 3.0) c.label("1", lerp(280, 74, p(k, 1.5, 1.5)), 84, Black, Green);
        if (k > 3.0) {
            check(c, 160, 104, Green);
            c.text("接続 OK → 次へ", 172, 104, Green);
        }
        c.text("Database.testConnection():", 8, 122, Silver, FontSize.SMALL);
        c.text("DriverManager.getConnection(jdbcUrl) → st.execute(\"SELECT 1\")", 8, 133, Silver, FontSize.SMALL);
    }

    static void edt(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 16);
        c.window(6, 22, 96, 112, Black, Sky);
        c.textCenter("OS から届く", 54, 28, Sky, FontSize.SMALL);
        String[] events = {"MOUSE_PRESSED", "KEY_PRESSED", "PAINT", "MOUSE_MOVED", "invokeLater"};
        for (int i = 0; i < events.length; i++) {
            int y = 42 + i * 17;
            block(c, 12, y, 84, 13, events[i], i == (int) (t / 0.7) % events.length ? Yellow : (i == 4 ? Lavender : Silver), Black);
        }
        // イベントの列 (EventQueue)
        c.text("EventQueue (待ち行列)", 112, 24, White, FontSize.SMALL);
        for (int i = 0; i < 6; i++) {
            double pos = (loop(t + i * 0.5, 3.0) / 3.0);
            int bx = lerp(110, 250, pos);
            c.fill(bx, 40, 10, 8, i % 2 == 0 ? Yellow : Lavender);
            c.rect(bx, 40, 10, 8, Black);
        }
        c.line(108, 50, 262, 50, Silver);
        robot(c, 266, 30, t, JVM_REMAP, 2);
        c.label("EDT", 274, 22, Black, Sky);
        c.text("スレッド名", 264, 62, Silver, FontSize.SMALL);
        c.text("AWT-EventQueue-0", 264, 73, Yellow, FontSize.SMALL);
        c.arrow(290, 84, 290, 100, Yellow);
        block(c, 214, 102, 162, 16, "loginResultHandler(…) など", Green, Black);
        c.text("1 本だけなので、重い処理を EDT でしない", 112, 128, Silver, FontSize.SMALL);
    }

    static void shell(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 16);
        Object[][] st = {{"ログイン画面", 30, 40, Sky}, {"メイン画面", 250, 40, Green}, {"アプリ終了", 140, 112, Red}};
        for (var s : st) block(c, (int) s[1], (int) s[2], 100, 22, (String) s[0], (int) s[3], Black, FontSize.NORMAL);
        c.arrow(130, 46, 248, 46, Yellow);
        c.label("ログイン成功", 150, 34, Black, Yellow);
        c.arrow(248, 58, 130, 58, White);
        c.label("ログアウト", 160, 62, Black, White);
        c.arrow(80, 62, 150, 110, Silver);
        c.arrow(300, 62, 230, 110, Silver);
        c.text("閉じる", 72, 86, Silver, FontSize.SMALL);
        c.text("閉じる", 284, 86, Silver, FontSize.SMALL);
        double k = loop(t, 6);
        int px, py;
        if (k < 1.5) { px = 80; py = 51; }
        else if (k < 2.5) { px = lerp(80, 300, p(k, 1.5, 1)); py = 46; }
        else if (k < 4) { px = 300; py = 51; }
        else if (k < 5) { px = lerp(300, 80, p(k, 4, 1)); py = 58; }
        else { px = 80; py = 51; }
        c.sprite("hero", px - 5, py - 30, 1);
        c.text("Program.ShellContext (→ Program$ShellContext.class)", 120, 133, Silver, FontSize.SMALL);
    }
}
