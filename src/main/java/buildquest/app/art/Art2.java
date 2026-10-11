package buildquest.app.art;

import buildquest.app.art.StageArt.Ctx;
import buildquest.app.art.StageArt.Painter;
import buildquest.app.engine.PixelCanvas;
import buildquest.app.engine.PixelCanvas.FontSize;
import buildquest.core.facts.ProjectFacts;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static buildquest.app.art.StageArt.*;
import static buildquest.core.pixel.Palette.*;

/** ステージ 2: 材料あつめ (Maven のライフサイクルと依存の取り寄せ)。 */
final class Art2 {
    private Art2() { }

    static void register(Map<String, Painter> m) {
        m.put("s2_terminal", Art2::terminal);
        m.put("s2_lifecycle", Art2::lifecycle);
        m.put("s2_central", Art2::central);
        m.put("s2_transitive", Art2::transitive);
        m.put("s2_incremental", Art2::incremental);
    }

    record Line(String text, int color) { }

    /** 端末の窓に、1 行ずつ出力が流れる様子。 */
    static void terminalWindow(PixelCanvas c, int x0, int y0, int w, int h, String title, List<Line> lines, double t,
                               double perLine, double typeFirst) {
        c.appWindow(x0, y0, w, h, title, Slate, Black);
        int maxLines = (h - 16) / 10;
        var shown = new ArrayList<Line>();
        for (int i = 0; i < lines.size(); i++) {
            if (i == 0) {
                int n = (int) (lines.get(0).text().length() * p(t, 0, typeFirst));
                shown.add(new Line(lines.get(0).text().substring(0, n), lines.get(0).color()));
                if (n < lines.get(0).text().length()) break;
                continue;
            }
            if (t < typeFirst + i * perLine) break;
            shown.add(lines.get(i));
        }
        int first = Math.max(0, shown.size() - maxLines);
        for (int i = first; i < shown.size(); i++)
            c.text(PixelCanvas.ellipsis(shown.get(i).text(), w - 10, FontSize.SMALL), x0 + 5, y0 + 15 + (i - first) * 10,
                    shown.get(i).color(), FontSize.SMALL);
        if (blink(t, 2)) {
            int ly = y0 + 15 + Math.min(shown.size() - first, maxLines - 1) * 10;
            c.fill(x0 + 5, ly, 5, 9, Silver);
        }
    }

    static String pluginVersion(ProjectFacts f, String artifact, String def) {
        for (var p : f.plugins)
            if (p.startsWith(artifact + " ")) return p.substring(artifact.length() + 1);
        return def;
    }

    /** mvn package の出力 (形は本物の Maven と同じ。行は抜粋)。 */
    static List<Line> buildLog(ProjectFacts f) {
        var l = new ArrayList<Line>();
        l.add(new Line("> mvn -B package", White));
        l.add(new Line("[INFO] Building " + f.artifactId + " " + f.version, Silver));
        l.add(new Line("[INFO] --- dependency:" + pluginVersion(f, "maven-dependency-plugin", "?") + ":copy (copy-native)", Silver));
        l.add(new Line("[INFO] --- compiler:" + pluginVersion(f, "maven-compiler-plugin", "?") + ":compile (default-compile)", Silver));
        l.add(new Line("[INFO] Compiling " + ProjectFacts.n0(f.totalFiles()) + " source files with javac [debug release "
                + f.release + "] to target\\classes", Green));
        l.add(new Line("[INFO] --- surefire:" + pluginVersion(f, "maven-surefire-plugin", "?") + ":test (default-test)", Silver));
        l.add(new Line("[INFO] --- dependency:" + pluginVersion(f, "maven-dependency-plugin", "?") + ":copy-dependencies (copy-libs)", Silver));
        l.add(new Line("[INFO] --- jar:" + pluginVersion(f, "maven-jar-plugin", "?") + ":jar (default-jar)", Silver));
        l.add(new Line("[INFO] Building jar: target\\" + (f.jarName.isEmpty() ? "workflow-kikan.jar" : f.jarName), Green));
        l.add(new Line("[INFO] BUILD SUCCESS", Yellow));
        return l;
    }

    static void terminal(PixelCanvas c, double t, Ctx x) {
        bg(c, Navy);
        terminalWindow(c, 6, 17, 300, 128, "ターミナル (抜粋)", buildLog(x.facts()), t, 0.35, 1.0);
        robot(c, 318, 70, t, null, 2);
        c.labelCenter("Maven", 330, 58, Black, Silver);
        if ((int) (t * 4) % 2 == 0) gear(c, 348, 116, t, 1, null);
    }

    static void lifecycle(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 16);
        // 段と、pom.xml でその段にくっつけたプラグイン (実行 id)
        String[][] phases = {
            {"validate", "", ""},
            {"generate-\nresources", "dependency", "copy-native"},
            {"compile", "compiler", ""},
            {"test", "surefire", ""},
            {"prepare-\npackage", "dependency", "copy-libs"},
            {"package", "jar", ""},
        };
        int n = phases.length;
        int cur = Math.min(n - 1, (int) (loop(t, n * 0.7 + 1.5) / 0.7));
        for (int i = 0; i < n; i++) {
            int bx = 6 + i * 63;
            boolean lit = i <= cur;
            c.fill(bx, 40, 56, 26, lit ? Orange : Slate);
            c.rect(bx, 40, 56, 26, Black);
            var lines = phases[i][0].split("\n");
            for (int k = 0; k < lines.length; k++)
                c.textCenter(lines[k], bx + 28, 42 + k * 11 + (lines.length == 1 ? 5 : 0), lit ? Black : Silver, FontSize.SMALL);
            if (i < n - 1) c.arrow(bx + 56, 53, bx + 62, 53, lit ? Yellow : Slate);
            if (!phases[i][1].isEmpty()) {
                c.line(bx + 28, 66, bx + 28, 74, Silver);
                int h = phases[i][2].isEmpty() ? 14 : 24;
                c.fill(bx, 74, 56, h, lit ? Lavender : Black);
                c.rect(bx, 74, 56, h, Silver);
                c.textCenter(phases[i][1], bx + 28, 76, lit ? Black : Slate, FontSize.SMALL);
                if (!phases[i][2].isEmpty()) c.textCenter(phases[i][2], bx + 28, 86, lit ? Navy : Slate, FontSize.SMALL);
            }
        }
        int hx = 6 + cur * 63 + 18;
        c.sprite("hero", hx, 18, 1);
        c.text("copy-native: DLL を native へ / copy-libs: JAR を target\\lib へ", 8, 104, Silver, FontSize.SMALL);
        c.text("mvn package と頼むと、左から順に全部通る", 8, 118, White, FontSize.SMALL);
        c.text("(段は Maven の既定。プラグインは題材の pom.xml の設定)", 8, 129, Silver, FontSize.SMALL);
    }

    static void central(PixelCanvas c, double t, Ctx x) {
        bg(c, Sky);
        c.fill(0, 108, PixelCanvas.W, 38, Navy);
        c.dither(0, 102, PixelCanvas.W, 6, Navy, 2);
        c.sprite("cloud", 16, 24, 3);
        c.textCenter("Maven Central", 40, 40, Navy, FontSize.SMALL);
        c.text("緑の印 = この PC の .m2 にある", 216, 18, Navy, FontSize.SMALL);

        c.sprite("house", 288, 58, 3, false, "84");
        c.labelCenter(".m2\\repository", 309, 46, White, Brown);

        var deps = x.facts().directRuntime();
        for (int i = 0; i < deps.size(); i++) {
            double pp = p(t, 0.4 + i * 0.5, 1.2);
            if (pp <= 0) continue;
            int bx = lerp(70, 290 + (i % 3) * 12, pp);
            int by = lerp(50, 82 - (i / 3) * 8, pp) - (int) (Math.sin(pp * Math.PI) * 30);
            if (pp < 1) {
                c.sprite("jar", bx, by, 2);
                c.label(deps.get(i).artifactId(), bx - 10, by - 12, Black, Yellow);
            } else {
                var d = deps.get(i);
                int ry = 111 + (i % 3) * 10;
                int rx = 8 + (i / 3) * 186;
                if (x.facts().m2Found.contains(d.artifactId())) check(c, rx, ry, Green);
                c.text(PixelCanvas.ellipsis(d.artifactId() + " " + d.version(), 168, FontSize.SMALL), rx + 12, ry, Yellow, FontSize.SMALL);
            }
        }
        for (int i = 0; i < deps.size(); i++)
            if (p(t, 0.4 + i * 0.5, 1.2) >= 1) c.sprite("jar", 290 + (i % 3) * 12, 82 - (i / 3) * 8, 1);
    }

    static void transitive(PixelCanvas c, double t, Ctx x) {
        bg(c, Navy);
        var f = x.facts();
        block(c, 6, 18, 50, 16, "pom.xml", Orange, Black);
        c.text("取り寄せないもの: mssql-jdbc の optional " + f.optionalOfMssql + " 個 /", 62, 17, Silver, FontSize.SMALL);
        c.text("テスト用の junit-jupiter / provided の DLL", 62, 27, Silver, FontSize.SMALL);
        var direct = new ArrayList<String>();
        for (var e : f.depTree) if (e.parent().equals("pom")) direct.add(e.child());
        int y = 42;
        int step = 0;
        for (var d : direct) {
            if (p(t, 0.3 + step * 0.3, 0.3) <= 0) break;
            step++;
            c.line(30, 34, 30, y + 4, White);
            c.line(30, y + 4, 38, y + 4, White);
            c.sprite("jar", 40, y - 2, 1);
            c.text(d, 54, y, Yellow, FontSize.SMALL);
            int cx = 150;
            var kids = new ArrayList<String>();
            for (var e : f.depTree) if (e.parent().equals(d)) kids.add(e.child());
            for (var k : new ArrayList<>(kids))
                for (var e2 : f.depTree) if (e2.parent().equals(k)) kids.add(e2.child());
            for (var k : kids) {
                if (p(t, 0.3 + step * 0.3, 0.3) <= 0) break;
                step++;
                int w = PixelCanvas.measure(k, FontSize.SMALL) + 16;
                if (cx + w > 380) {
                    cx = 150;
                    y += 10;
                }
                c.arrow(cx, y + 4, cx + 9, y + 4, Orange);
                c.text(k, cx + 12, y, Silver, FontSize.SMALL);
                cx += w;
            }
            y += 12;
        }
        if (t > 0.3 + step * 0.3 + 0.3)
            c.label("target\\lib の JAR " + f.libJars.size() + " 個 = 直接 " + f.directRuntime().size() + " + 芋づる "
                    + (f.libJars.size() - f.directRuntime().size()), 120, 130, Black, Yellow);
    }

    static void incremental(PixelCanvas c, double t, Ctx x) {
        bg(c, Navy);
        var f = x.facts();
        c.text("1 回目 (変更あり)", 8, 18, Yellow, FontSize.SMALL);
        c.text("本物は「本物のビルドを見る」で", 226, 18, Lavender, FontSize.SMALL);
        c.appWindow(6, 30, 372, 42, "mvn compile", Slate, Black);
        if (t > 0.4) c.text("[INFO] Recompiling the module because of changed source code.", 12, 45, Orange, FontSize.SMALL);
        if (t > 0.9) c.text("[INFO] Compiling " + ProjectFacts.n0(f.totalFiles()) + " source files with javac [debug release " + f.release + "]", 12, 56, Green, FontSize.SMALL);
        c.text("2 回目 (何も変えずにもう一度)", 8, 78, Yellow, FontSize.SMALL);
        c.appWindow(6, 90, 372, 32, "mvn compile", Slate, Black);
        if (t > 1.8) c.text("[INFO] Nothing to compile - all classes are up to date.", 12, 105, Green, FontSize.SMALL);
        if (t > 2.4) {
            fileIcon(c, 10, 126, "ExpenseService.java", White);
            c.text("と .class の日時を比べて判断する", 130, 127, Silver, FontSize.SMALL);
        }
    }
}
