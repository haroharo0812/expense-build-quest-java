package buildquest.app.art;

import buildquest.app.art.StageArt.Ctx;
import buildquest.app.art.StageArt.Painter;
import buildquest.app.engine.PixelCanvas;
import buildquest.app.engine.PixelCanvas.FontSize;
import buildquest.core.facts.ProjectFacts;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

import static buildquest.app.art.StageArt.*;
import static buildquest.core.pixel.Palette.*;

/** ステージ 4: 出荷とインストール (JAR・jpackage・配置・データベース)。 */
final class Art4 {
    private Art4() { }

    static void register(Map<String, Painter> m) {
        m.put("s4_jar", Art4::jar);
        m.put("s4_jpackage", Art4::jpackage);
        m.put("s4_modules", Art4::modules);
        m.put("s4_dist", Art4::dist);
        m.put("s4_db", Art4::db);
        m.put("s4_shortcut", Art4::shortcut);
    }

    static void jar(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 16);
        var f = x.facts();
        // .class が瓶に吸い込まれる
        for (int i = 0; i < 8; i++) {
            double pp = p(loop(t, 3.0), i * 0.25, 0.8);
            if (pp <= 0 || pp >= 1) continue;
            int fx = lerp(20 + (i % 4) * 22, 150, ease(pp));
            int fy = lerp(30 + (i / 4) * 22, 74, ease(pp));
            c.fill(fx, fy, 8, 10, Sky);
            c.rect(fx, fy, 8, 10, Black);
        }
        c.text(".class " + ProjectFacts.n0(f.classFiles) + " 個", 14, 84, White, FontSize.SMALL);
        c.text("+ アイコン類", 14, 96, Silver, FontSize.SMALL);
        c.sprite("jar", 140, 50, 4);
        c.labelCenter(f.jarName.isEmpty() ? "workflow-kikan.jar" : f.jarName, 160, 98, Black, Yellow);
        c.textCenter("中身 " + ProjectFacts.n0(f.jarEntries) + " 件 (ZIP 形式)", 160, 112, White, FontSize.SMALL);

        if (t > 1.0) {
            c.appWindow(206, 22, 172, 96, "META-INF\\MANIFEST.MF", Orange, Black);
            c.text("Manifest-Version: 1.0", 212, 37, Silver, FontSize.SMALL);
            c.text("Main-Class:", 212, 50, Yellow, FontSize.SMALL);
            c.text(f.mainClass(), 222, 61, White, FontSize.SMALL);
            c.text("Class-Path:", 212, 75, Yellow, FontSize.SMALL);
            c.text("lib/… の JAR " + f.jarClassPath + " 個", 222, 86, White, FontSize.SMALL);
            c.text("(maven-jar-plugin が書く)", 212, 102, Slate, FontSize.SMALL);
        }
        if (t > 2.0) c.label("入口 = public static void main を持つクラス", 112, 130, Black, Yellow);
    }

    static void jpackage(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 16);
        var f = x.facts();
        Object[][] inputs = {
            {"workflow-kikan.jar", "jar", Yellow},
            {"lib\\ (JAR " + f.libJars.size() + " 個)", "jar", Orange},
            {"統合認証の DLL・db\\", "file", Silver},
        };
        for (int i = 0; i < inputs.length; i++) {
            int y = 24 + i * 26;
            c.sprite((String) inputs[i][1], 8, y, 1);
            c.text((String) inputs[i][0], 24, y + 2, (int) inputs[i][2], FontSize.SMALL);
            if (t > 0.5 + i * 0.3) packet(c, 120, y + 6, 168, 64, p(loop(t, 1.6), 0, 1.4), (int) inputs[i][2], 3);
        }
        robot(c, 168, 46, t, JIT_REMAP, 2);
        c.labelCenter("jpackage", 180, 34, Black, Orange);
        gear(c, 172, 84, t, 1, "59");
        c.text("runtime も作る", 150, 96, Silver, FontSize.SMALL);
        c.text("(内部で jlink)", 150, 106, Silver, FontSize.SMALL);
        if (t > 1.6) {
            c.arrow(206, 64, 232, 64, Yellow);
            c.sprite("app", 238, 40, 3);
            c.text("WorkflowKikanJava.exe", 228, 80, Yellow, FontSize.SMALL);
            c.text("--type app-image", 236, 92, White, FontSize.SMALL);
        }
        c.text("jpackage --type app-image --name WorkflowKikanJava", 8, 120, Silver, FontSize.SMALL);
        c.text("  --main-jar workflow-kikan.jar --main-class " + f.mainClass(), 8, 131, Silver, FontSize.SMALL);
    }

    static void modules(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 16);
        var f = x.facts();
        // 左: --add-modules なし (このPCで実測)
        c.window(6, 18, 182, 90, Black, Red);
        c.text("--add-modules なし", 14, 24, Red, FontSize.SMALL);
        c.text("部品 " + ProjectFacts.JPACKAGE_DEFAULT_MODULES + " 個 (このPCで実測)", 14, 36, White, FontSize.SMALL);
        c.text("jdk.localedata  なし", 14, 50, Silver, FontSize.SMALL);
        cross(c, 116, 50, 6, Red);
        c.text("jdk.charsets    なし", 14, 62, Silver, FontSize.SMALL);
        cross(c, 116, 62, 6, Red);
        c.text("曜日 → (Sun)", 14, 78, Red);
        c.text("日本語の書式データが無い", 14, 94, Slate, FontSize.SMALL);

        // 右: build.ps1 のとおり
        c.window(196, 18, 182, 90, Black, Green);
        c.text("build.ps1 (--add-modules 明示)", 204, 24, Green, FontSize.SMALL);
        var mods = f.imageFound ? "部品 " + f.imageModules + " 個 (配置済みを読んだ)" : "部品を 1 つずつ指定";
        c.text(mods, 204, 36, White, FontSize.SMALL);
        c.text("jdk.localedata  あり", 204, 50, Silver, FontSize.SMALL);
        check(c, 306, 50, Green);
        c.text("jdk.charsets    あり", 204, 62, Silver, FontSize.SMALL);
        check(c, 306, 62, Green);
        var day = DateTimeFormatter.ofPattern("E", Locale.JAPAN).format(LocalDate.of(2026, 10, 11));
        c.text("曜日 → (" + day + ")", 204, 78, Green);
        c.text("このゲームの JVM で書式化した値", 204, 94, Slate, FontSize.SMALL);

        var od = x.official();
        var desc = od == null ? null : od.javaOptions.get("--add-modules");
        c.fill(0, 110, PixelCanvas.W, 36, Black);
        c.text("※ 全銀で使う windows-31j は java.base だけでも使えた (このPCで実測)。", 4, 111, Silver, FontSize.SMALL);
        c.text("   EUC-JP・ISO-2022-JP などは jdk.charsets が無いと使えない。", 4, 121, Silver, FontSize.SMALL);
        if (desc != null) {
            c.label("公式", 4, 132, Black, Lavender);
            c.text(PixelCanvas.ellipsis("java --add-modules: " + desc, 350, FontSize.SMALL), 30, 132, Lavender, FontSize.SMALL);
        }
    }

    static void dist(PixelCanvas c, double t, Ctx x) {
        bg(c, Slate);
        var f = x.facts();
        c.appWindow(6, 17, 210, 128, "target\\dist\\WorkflowKikanJava", Sky, White);
        Object[][] rows = {
            {0, "WorkflowKikanJava.exe", Sky, "起動係 (ランチャー)"},
            {0, "EdiRunner.exe", Sky, "EDI の常駐実行用"},
            {0, "app\\", Orange, ""},
            {1, "workflow-kikan.jar", Yellow, ""},
            {1, "lib\\ (" + f.libJars.size() + " 個の JAR)", Orange, ""},
            {1, "WorkflowKikanJava.cfg", Silver, "起動の設定"},
            {1, "db\\ ・ 統合認証の DLL", Silver, ""},
            {0, "runtime\\", Orange, "Java 本体 (jlink)"},
            {1, "bin\\ (jli.dll・server\\jvm.dll)", Silver, ""},
            {1, "lib\\ ・ conf\\ ・ release", Silver, ""},
        };
        for (int i = 0; i < rows.length; i++) {
            if (t < i * 0.2) break;
            int ind = (int) rows[i][0];
            int y = 32 + i * 11;
            int col = (int) rows[i][2];
            c.fill(12 + ind * 10, y + 1, 7, 7, col);
            c.text((String) rows[i][1], 22 + ind * 10, y, Navy, FontSize.SMALL);
        }
        if (t > 2.2) {
            c.arrow(218, 70, 236, 70, Yellow);
            c.window(238, 20, 140, 100, Navy, Yellow);
            c.text("配置先", 246, 26, Yellow, FontSize.SMALL);
            c.text("%LOCALAPPDATA%\\", 246, 40, White, FontSize.SMALL);
            c.text(" Programs\\", 246, 51, White, FontSize.SMALL);
            c.text("  WorkflowKikanJava", 246, 62, White, FontSize.SMALL);
            c.text("管理者権限は不要", 246, 78, Green, FontSize.SMALL);
            c.text("設定 appsettings.json", 246, 92, Silver, FontSize.SMALL);
            c.text("は配り直しても残す", 246, 103, Silver, FontSize.SMALL);
        }
        if (f.imageFound && t > 3) c.label("この PC に配置済みを確認", 240, 128, Black, Green);
    }

    static void db(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 16);
        var f = x.facts();
        c.sprite("db", 10, 40, 3);
        c.labelCenter("SQL Server", 31, 30, Black, Orange);
        c.text("db\\*.sql " + f.sqlFiles + " 本", 8, 96, White, FontSize.SMALL);
        c.text("(C# 版と共有)", 8, 108, Silver, FontSize.SMALL);
        int total = f.tables + f.views;
        int shown = Math.min(total, (int) (total * p(t, 0.2, 2.8)));
        final int cols = 31;
        for (int i = 0; i < shown; i++) {
            int cx = 96 + (i % cols) * 9;
            int cy = 124 - (i / cols) * 9;
            c.fill(cx, cy, 8, 8, i < f.tables ? Sky : Pink);
            c.rect(cx, cy, 8, 8, Black);
        }
        c.fill(96, 135, 8, 8, Sky);
        c.text("テーブル " + Math.min(shown, f.tables), 108, 135, White, FontSize.SMALL);
        c.fill(200, 135, 8, 8, Pink);
        c.text("ビュー " + Math.max(0, shown - f.tables), 212, 135, White, FontSize.SMALL);
        if (shown >= total) c.label("1 マス = CREATE 文 1 つ", 260, 22, Black, Yellow);
    }

    static void shortcut(PixelCanvas c, double t, Ctx x) {
        bg(c, Sky);
        c.dither(0, TOP, PixelCanvas.W, AREA_H, Navy, 1);
        c.fill(0, 134, PixelCanvas.W, 12, Black);
        c.fill(4, 136, 20, 8, Sky);
        c.text("デスクトップ", 300, 20, White, FontSize.SMALL);
        double pp = ease(p(t, 0.3, 1.0));
        int ix = lerp(300, 150, pp);
        int iy = lerp(-20, 50, pp);
        c.sprite("app", ix, iy, 3);
        if (pp >= 1) {
            c.textCenter("ワークフロー型基幹システム", 168, 90, White, FontSize.SMALL, true);
            c.textCenter("(Java版)", 168, 101, White, FontSize.SMALL, true);
            c.fill(160, 76, 8, 8, White);
            c.arrow(161, 83, 166, 78, Black);
        }
        if (t > 1.6) {
            c.window(250, 70, 126, 54, Navy, White);
            c.text("スタートメニュー", 258, 76, Yellow, FontSize.SMALL);
            c.text("にも同じものを", 258, 88, White, FontSize.SMALL);
            c.text("(build.ps1 が作る)", 258, 104, Silver, FontSize.SMALL);
        }
        if (t > 2.4) hero(c, 60, 92, t, false, false);
    }
}
