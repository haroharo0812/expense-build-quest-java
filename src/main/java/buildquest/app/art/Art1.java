package buildquest.app.art;

import buildquest.app.art.StageArt.Ctx;
import buildquest.app.art.StageArt.Painter;
import buildquest.app.engine.PixelCanvas;
import buildquest.app.engine.PixelCanvas.FontSize;
import buildquest.core.facts.ProjectFacts;
import buildquest.core.lang.JavaSourceStats;

import java.util.ArrayList;
import java.util.Map;

import static buildquest.app.art.StageArt.*;
import static buildquest.core.pixel.Palette.*;

/** ステージ 1: ソースコードの誕生。 */
final class Art1 {
    private Art1() { }

    static void register(Map<String, Painter> m) {
        m.put("s1_town", Art1::town);
        m.put("s1_generate", Art1::generate);
        m.put("s1_editor", Art1::editor);
        m.put("s1_tree", Art1::tree);
        m.put("s1_package", Art1::pkg);
        m.put("s1_layers", Art1::layers);
        m.put("s1_pom", Art1::pom);
        m.put("s1_features", Art1::features);
    }

    /** 町の背景 (空・雲・木・家)。 */
    static void townBg(PixelCanvas c, double t) {
        c.fill(0, TOP, PixelCanvas.W, 70, Sky);
        c.dither(0, TOP + 56, PixelCanvas.W, 14, White, 1);
        for (int i = 0; i < 3; i++) {
            int cx = (int) ((t * 6 + i * 150) % 440) - 40;
            c.sprite("cloud", cx, TOP + 6 + i * 9, 2);
        }
        c.fill(0, TOP + 70, PixelCanvas.W, AREA_H - 70, Forest);
        c.dither(0, TOP + 70, PixelCanvas.W, 6, Green, 2);
        c.fill(0, 124, PixelCanvas.W, 6, Peach);
        c.dither(0, 124, PixelCanvas.W, 6, Orange, 1);
        for (int x : new int[] {8, 40, 330, 356}) c.sprite("tree", x, 74, 2);
        c.sprite("house", 76, 76, 2);
        c.sprite("house", 280, 76, 2, true, null);
    }

    static void town(PixelCanvas c, double t, Ctx x) {
        townBg(c, t);
        c.sprite("pc", 168, 60, 3);
        c.labelCenter("ワークフロー型基幹システム (Java版)", 192, 46, Yellow, Black);
        int blink = (int) (t * 2) % 3;
        c.fill(174 + blink * 12, 69, 6, 3, Green);
        int hx = lerp(-24, 130, ease(p(t, 0, 2.5)));
        hero(c, hx, 96, t, t < 2.5, false);
        hakase(c, 228, 92, t, true);
        if (t > 2.6) bubble(c, 248, 58, "ようこそ!", 238, 92, FontSize.SMALL);
        c.label("Java 25 + Swing", 6, 18, Black, Orange);
    }

    static void generate(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 16);
        hero(c, 18, 100, t, false, false);
        if (t > 0.2) bubble(c, 4, 30, "C# 版と同じ\n画面・計算を\nJava で", 30, 98, FontSize.SMALL);
        int off = (int) (t * 12);
        c.arrow(80, 66, 136, 80, Yellow, 3, -off);
        if (t > 0.6) packet(c, 80, 66, 136, 80, loop(t, 1.0), Yellow, 3);
        c.sprite("book", 90, 40, 1);
        c.text("PORTING.md", 82, 30, Silver, FontSize.SMALL);

        robot(c, 140, 62, t, AI_REMAP, 3);
        c.labelCenter("AI", 158, 50, Black, Lavender);
        gear(c, 124, 112, t, 2, "56");
        gear(c, 176, 116, t + 0.3, 1, "5d");

        String[] files = {"ExpenseService.java", "ApprovalRouteBuilder.java", "PasswordHasher.java", "TaxCalculator.java",
            "ExpenseJournalService.java", "ZenginWriter.java", "LoginForm.java", "MainForm.java"};
        c.arrow(186, 84, 214, 84, White, 2, -off);
        for (int i = 0; i < files.length; i++) {
            double pp = ease(p(t, 1.0 + i * 0.35, 0.35));
            if (pp <= 0) continue;
            int fx = lerp(186, 222, pp);
            int fy = lerp(84, 20 + i * 13, pp);
            fileIcon(c, fx, fy, pp >= 1 ? files[i] : "", White);
        }
        if (t > 4.0) c.label("…ほか " + ProjectFacts.n0(x.facts().totalFiles() - files.length) + " ファイル", 236, 128, Yellow, Black);
    }

    static void editor(PixelCanvas c, double t, Ctx x) {
        bg(c, Slate);
        var lines = new ArrayList<String>();
        for (var l : x.facts().sampleSource) lines.add(l.length() > 70 ? l.substring(0, 70) : l);
        c.appWindow(6, 17, 372, 128, "PasswordHasher.java - kikan.core.services (エディター)", Sky, Black);
        int visible = (int) (t * 90);
        int total = countChars(lines, lines.size());
        int cur = 0, acc = 0;
        while (cur < lines.size() && acc + lines.get(cur).length() + 1 <= visible) {
            acc += lines.get(cur).length() + 1;
            cur++;
        }
        final int maxLines = 11;
        int first = Math.max(0, Math.min(cur, lines.size() - 1) - (maxLines - 1));
        int skip = countChars(lines, first);
        var pos = code(c, lines, 12, 32, maxLines, first, Math.max(0, visible - skip), 22, -1, 360);
        if ((visible < total ? blink(t, 3) : blink(t, 1)) && pos[1] < 134) c.fill(pos[0], pos[1], 5, 9, White);
        c.label(Math.min(cur + 1, lines.size()) + " 行目", 330, 134, Black, Silver);
    }

    static void tree(PixelCanvas c, double t, Ctx x) {
        bg(c, Navy);
        var f = x.facts();
        var rows = new ArrayList<Object[]>();   // {indent, text, color}
        rows.add(new Object[] {0, "src\\main\\java\\kikan", Orange});
        for (var p : f.packages) {
            var parts = p.name().split("\\.");
            rows.add(new Object[] {parts.length - 1, parts[parts.length - 1] + (parts.length == 2 ? " (直下)" : ""), p.layer().equals("app") ? Sky : Green});
        }
        for (int i = 0; i < rows.size() && i < 11; i++) {
            if (t < i * 0.15) break;
            int ind = (int) rows.get(i)[0];
            var text = (String) rows.get(i)[1];
            int col = (int) rows.get(i)[2];
            int y = TOP + 3 + i * 11;
            int xx = 6 + ind * 9;
            if (ind > 0) c.fill(xx - 5, y + 4, 4, 1, Slate);
            if (col == Orange) c.fill(xx, y + 1, 8, 6, Orange);
            else c.fill(xx + 1, y + 1, 6, 7, col);
            c.text(text, xx + 11, y, col == Orange ? Orange : White, FontSize.SMALL);
        }

        int max = 1;
        for (var p : f.packages) max = Math.max(max, p.files());
        c.text("ファイル数 (.java)", 150, TOP + 3, Silver, FontSize.SMALL);
        for (int i = 0; i < f.packages.size() && i < 11; i++) {
            var p = f.packages.get(i);
            int y = TOP + 15 + i * 10;
            double grow = ease(p(t, 0.8 + i * 0.12, 0.8));
            int w = (int) (130 * p.files() / (double) max * grow);
            c.text(PixelCanvas.ellipsis(p.shortName(), 80, FontSize.SMALL), 150, y, White, FontSize.SMALL);
            c.fill(234, y + 1, Math.max(1, w), 7, p.layer().equals("app") ? Sky : Green);
            if (grow >= 1) c.text(Integer.toString(p.files()), 236 + w + 2, y, Yellow, FontSize.SMALL);
        }
        if (t > 2.5)
            c.label("合計 " + ProjectFacts.n0(f.totalFiles()) + " ファイル / " + ProjectFacts.n0(f.totalLines()) + " 行", 160, 134, Black, Yellow);
    }

    static void pkg(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 16);
        var line = "package kikan.core.services;";
        int lx = 192 - PixelCanvas.measure(line) / 2;
        c.fill(lx - 6, 20, PixelCanvas.measure(line) + 12, 18, Black);
        c.text(line, lx, 23, White);
        c.text("package", lx, 23, Sky);

        String[] parts = {"kikan", "core", "services"};
        int px = lx + PixelCanvas.measure("package ");
        int[] starts = new int[3];
        for (int i = 0; i < 3; i++) {
            starts[i] = px;
            px += PixelCanvas.measure(parts[i] + ".");
        }
        // フォルダの階段
        for (int i = 0; i < 3; i++) {
            double pp = ease(p(t, 0.4 + i * 0.6, 0.5));
            if (pp <= 0) continue;
            int fx = 40 + i * 30;
            int fy = 58 + i * 20;
            c.arrow(starts[i] + PixelCanvas.measure(parts[i]) / 2, 40, lerp(starts[i], fx + 6, pp), lerp(40, fy - 2, pp), Yellow);
            c.fill(fx, fy, 12, 9, Orange);
            c.fill(fx, fy - 2, 5, 2, Orange);
            c.text(parts[i], fx + 16, fy, Orange);
        }
        if (t > 2.4) {
            fileIcon(c, 130, 118, "PasswordHasher.java", Yellow);
            var sv = x.facts().find("kikan.core.services");
            c.text("src\\main\\java\\kikan\\core\\services\\", 18, 130, Silver, FontSize.SMALL);
            if (sv != null) c.label("services には " + sv.files() + " ファイル", 238, 100, Black, Green);
        }
        if (t > 3.0) c.label("名前の . = フォルダの区切り", 236, 60, Black, Yellow);
    }

    static void layers(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 12);
        var f = x.facts();
        int appFiles = 0, coreFiles = 0;
        for (var p : f.packages) {
            if (p.layer().equals("app")) appFiles += p.files();
            else if (p.layer().equals("core")) coreFiles += p.files();
        }
        Object[][] layers = {
            {"kikan.app", "画面 (Swing) " + appFiles + " ファイル", "pc", 20, Sky},
            {"kikan.core", "業務ロジック " + coreFiles + " ファイル", "gear", 62, Green},
            {"SQL Server", "データ (JDBC で接続)", "db", 104, Orange},
        };
        final int bx = 16;
        for (var l : layers) {
            int y = (int) l[3];
            block(c, bx, y, 176, 30, "", (int) l[4], White);
            c.text((String) l[0], bx + 30, y + 5, Black, FontSize.SMALL);
            c.text((String) l[1], bx + 30, y + 16, Navy, FontSize.SMALL);
            c.sprite((String) l[2], bx + 6, y + 6, 1, false, l[2].equals("gear") ? "53" : null);
        }
        c.arrow(bx + 88, 50, bx + 88, 61, White);
        c.arrow(bx + 88, 92, bx + 88, 103, White);
        c.text("mssql-jdbc + HikariCP", bx + 96, 94, Silver, FontSize.SMALL);

        double k = loop(t, 4.0);
        String label;
        int ly;
        if (k < 1) {
            packet(c, bx + 94, 50, bx + 94, 62, k, Yellow, 4);
            label = "expenseService.submit(…)";
            ly = 50;
        } else if (k < 2) {
            packet(c, bx + 94, 92, bx + 94, 104, k - 1, Yellow, 4);
            label = "INSERT … VALUES (?, ? …)";
            ly = 92;
        } else if (k < 3) {
            packet(c, bx + 82, 104, bx + 82, 92, k - 2, Green, 4);
            label = "1 行 書きました";
            ly = 92;
        } else {
            packet(c, bx + 82, 62, bx + 82, 50, k - 3, Green, 4);
            label = "提出しました";
            ly = 50;
        }
        c.arrow(bx + 178, ly + 6, bx + 200, ly + 6, k < 2 ? Yellow : Green);
        c.label(label, bx + 204, ly + 1, Black, k < 2 ? Yellow : Green);
    }

    static void pom(PixelCanvas c, double t, Ctx x) {
        bg(c, Slate);
        var f = x.facts();
        c.appWindow(6, 17, 372, 128, "pom.xml (" + f.artifactId + ")", Orange, Black);
        var rows = new ArrayList<Object[]>();
        rows.add(new Object[] {"<groupId>" + f.groupId + "</groupId>", White});
        rows.add(new Object[] {"<artifactId>" + f.artifactId + "</artifactId>  <version>" + f.version + "</version>", White});
        rows.add(new Object[] {"<packaging>jar</packaging>                ← 何を作るか", Yellow});
        rows.add(new Object[] {"<maven.compiler.release>" + f.release + "</maven.compiler.release>  ← Java の版", Yellow});
        rows.add(new Object[] {"<dependencies>                            ← 何に頼るか", Yellow});
        for (var d : f.dependencies) {
            if (rows.size() >= 11) break;
            rows.add(new Object[] {"  " + d.artifactId() + " " + d.version() + (d.scope().isEmpty() ? "" : " (" + d.scope() + ")"),
                d.scope().equals("test") ? Silver : Green});
        }
        for (int i = 0; i < rows.size(); i++) {
            if (t < i * 0.3) break;
            c.text(PixelCanvas.ellipsis((String) rows.get(i)[0], 360, FontSize.SMALL), 12, 32 + i * 10, (int) rows.get(i)[1], FontSize.SMALL);
        }
        if (t > rows.size() * 0.3 + 0.3)
            c.label("プラグイン " + f.plugins.size() + " 個 (" + String.join(", ", f.plugins.stream().map(s -> s.replace("maven-", "").replace("-plugin", "").split(" ")[0]).toList()) + ")",
                    12, 131, Black, Silver);
    }

    static void features(PixelCanvas c, double t, Ctx x) {
        grid(c, Navy, Black, 16);
        var f = x.facts();
        var od = x.official();
        c.text("題材のソースで数えた書き方", 8, 18, Yellow, FontSize.SMALL);
        c.text("入れた提案 (緑の印=公式で確認)", 216, 18, Lavender, FontSize.SMALL);
        int max = 1;
        for (var k : JavaSourceStats.FEATURES.keySet()) max = Math.max(max, f.feature(k));
        int row = 0;
        for (var e : JavaSourceStats.FEATURES.entrySet()) {
            int y = 32 + row * 14;
            double grow = ease(p(t, 0.3 + row * 0.25, 0.6));
            if (grow <= 0) break;
            int n = f.feature(e.getKey());
            c.text(PixelCanvas.ellipsis(e.getValue(), 116, FontSize.SMALL), 8, y, White, FontSize.SMALL);
            int w = (int) (56 * Math.sqrt(n / (double) max) * grow);
            c.fill(126, y + 1, Math.max(1, w), 7, Green);
            c.text(ProjectFacts.n0(n), 128 + w + 2, y, Yellow, FontSize.SMALL);
            String jep;
            int col = Lavender;
            if (e.getKey().equals("lambda")) {
                jep = "JSR 335 (Java SE 8)";
                col = Silver;
            } else {
                var fj = od == null ? null : od.featureJep(e.getKey());
                if (fj == null) {
                    jep = "(公式資料が未取得)";
                    col = Slate;
                } else jep = "JEP " + fj.jep() + " JDK " + fj.release() + " " + fj.title();
                if (fj != null && fj.confirmed()) check(c, 368, y, Green);
            }
            if (grow >= 1) c.text(PixelCanvas.ellipsis(jep, 150, FontSize.SMALL), 216, y, col, FontSize.SMALL);
            row++;
        }
    }
}
