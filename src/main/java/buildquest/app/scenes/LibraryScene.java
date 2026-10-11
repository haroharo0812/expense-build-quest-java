package buildquest.app.scenes;

import buildquest.app.art.StageArt;
import buildquest.app.engine.Game;
import buildquest.app.engine.PixelCanvas;
import buildquest.app.engine.PixelCanvas.FontSize;
import buildquest.app.engine.Scene;
import buildquest.app.engine.Sfx.Sound;
import buildquest.app.engine.Ui;
import buildquest.core.classfile.OpcodeNotes;
import buildquest.core.lang.JavaSourceStats;
import buildquest.core.official.OfficialData;
import buildquest.core.official.OfficialFetcher;
import buildquest.core.official.OfficialStore;

import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Supplier;

import static buildquest.core.pixel.Palette.*;

/**
 * 公式資料室。公式サイトから最新の仕様を取得し (Enter)、前回との差分・命令の公式説明・
 * class ファイルの版数表・JEP・依存の最新版・java コマンドのオプションを見せる。
 */
public final class LibraryScene extends Scene {
    public static final String[] PAGES = {"取得元", "差分", "命令", "版数表", "JEP", "依存", "java"};
    private final Supplier<Scene> back;
    private int page;
    private int cursor;
    private volatile boolean fetching;
    private final ConcurrentLinkedQueue<String> progress = new ConcurrentLinkedQueue<>();
    private String lastProgress = "";
    private List<String> diff = new ArrayList<>();
    private String diffTitle = "";
    private volatile OfficialData fetched;
    private volatile String fetchError;

    public LibraryScene(Game game, Supplier<Scene> back) {
        super(game);
        this.back = back;
        computeDiff(null);
    }

    public int page() {
        return page;
    }

    public void page(int p) {
        page = Math.max(0, Math.min(PAGES.length - 1, p));
        cursor = 0;
    }

    public List<String> diffLines() {
        return diff;
    }

    /** 差分を作る。before を渡さなければ、前回の取得 (無ければ同梱の控え) と比べる。 */
    private void computeDiff(OfficialData before) {
        var cur = game.official;
        if (before == null) {
            if (cur.origin.equals("bundled")) {
                diffTitle = "まだ取得していません (同梱の控え " + cur.fetchedAt + " を表示中)";
                diff = new ArrayList<>(List.of("Enter で公式サイトから取得すると、ここに前回との差が出ます。"));
                return;
            }
            var prev = OfficialStore.previous(game.officialDir);
            if (prev == null) {
                prev = OfficialStore.bundled();
                diffTitle = "同梱の控え (" + prev.fetchedAt + ") → 取得 (" + cur.fetchedAt + ")";
            } else diffTitle = "前回 (" + prev.fetchedAt + ") → 今回 (" + cur.fetchedAt + ")";
            diff = OfficialStore.diff(prev, cur);
        } else {
            diffTitle = (before.origin.equals("bundled") ? "同梱の控え (" : "前回 (") + before.fetchedAt + ") → 今回 (" + cur.fetchedAt + ")";
            diff = OfficialStore.diff(before, cur);
        }
    }

    /** 公式サイトから取得する (裏で動かす)。 */
    public void fetch() {
        if (fetching) return;
        fetching = true;
        fetchError = null;
        game.sfx.play(Sound.CONFIRM);
        var t = new Thread(() -> {
            try {
                var dir = game.officialDir;
                var f = new OfficialFetcher(dir == null ? null : dir.resolve("raw"), progress::add);
                var d = f.fetchAll(game.facts);
                if (d.okSources() == 0) fetchError = "どこからも取得できませんでした (ネットにつながっていますか？)";
                else {
                    if (dir != null) OfficialStore.save(dir, d);
                    fetched = d;
                }
            } catch (Exception ex) {
                fetchError = "取得に失敗: " + ex.getMessage();
            } finally {
                fetching = false;
            }
        }, "official-fetch");
        t.setDaemon(true);
        t.start();
    }

    @Override
    public void update(double dt) {
        super.update(dt);
        String s;
        while ((s = progress.poll()) != null) lastProgress = s;
        var f = fetched;
        if (f != null) {
            fetched = null;
            var before = game.official;
            game.official = f;
            computeDiff(before);
            page = 1;
            game.sfx.play(Sound.CLEAR);
        }
    }

    /** 題材の見本 (verify・derive・login など) に出てくる命令を先に、残りは番号順。 */
    public List<String> instructionOrder() {
        var used = new LinkedHashSet<String>();
        for (var key : List.of("verify", "derive", "concat", "lambda", "clinit", "main"))
            for (var l : game.facts.bc(key)) used.add(StageArt.mnemonicOf(l));
        var out = new ArrayList<String>();
        for (var m : used) if (game.official.instruction(m) != null) out.add(m);
        game.official.instructions.values().stream()
                .sorted((a, b) -> Integer.compare(a.opcode(), b.opcode()))
                .map(OfficialData.Instruction::mnemonic)
                .filter(m -> !out.contains(m))
                .forEach(out::add);
        return out;
    }

    public int usedCount() {
        var used = new LinkedHashSet<String>();
        for (var key : List.of("verify", "derive", "concat", "lambda", "clinit", "main"))
            for (var l : game.facts.bc(key)) used.add(StageArt.mnemonicOf(l));
        return (int) used.stream().filter(m -> game.official.instruction(m) != null).count();
    }

    @Override
    public void draw(PixelCanvas c) {
        c.clear(Navy);
        var od = game.official;
        var origin = switch (od.origin) {
            case "live" -> "いま取得";
            case "cache" -> "前回の取得";
            default -> "同梱の控え";
        };
        Ui.hud(c, "公式資料室", od.fetchedAt + " (" + origin + ")", Lavender);
        for (int i = 0; i < PAGES.length; i++) {
            int tx = 4 + i * 54;
            boolean sel = i == page;
            c.fill(tx, 16, 50, 12, sel ? Lavender : Black);
            c.textCenter(PAGES[i], tx + 25, 17, sel ? Black : Silver, FontSize.SMALL);
        }
        c.fill(0, 28, PixelCanvas.W, 1, Lavender);
        switch (page) {
            case 0 -> drawSources(c, od);
            case 1 -> drawDiff(c);
            case 2 -> drawInstructions(c, od);
            case 3 -> drawVersions(c, od);
            case 4 -> drawJeps(c, od);
            case 5 -> drawDeps(c, od);
            default -> drawJava(c, od);
        }
        c.fill(0, 204, PixelCanvas.W, 12, Black);
        if (fetching) c.text(PixelCanvas.ellipsis("取得中: " + lastProgress, 370, FontSize.SMALL), 4, 205, Yellow, FontSize.SMALL);
        else if (fetchError != null) c.text(PixelCanvas.ellipsis(fetchError, 370, FontSize.SMALL), 4, 205, Red, FontSize.SMALL);
        else c.text("←→ ページ  ↑↓ 選ぶ  Enter 公式サイトから取得  Esc もどる", 4, 205, Slate, FontSize.SMALL);
    }

    private void drawSources(PixelCanvas c, OfficialData od) {
        c.text("取得元と、読み取れた件数 (↑↓ で選ぶと URL)", 6, 32, Yellow, FontSize.SMALL);
        if (od.sources.isEmpty()) {
            c.text("公式資料がありません。Enter で取得してください。", 6, 60, Silver);
            return;
        }
        cursor = Math.max(0, Math.min(od.sources.size() - 1, cursor));
        for (int i = 0; i < od.sources.size() && i < 11; i++) {
            var s = od.sources.get(i);
            int y = 45 + i * 11;
            if (i == cursor) c.fill(4, y - 1, 376, 11, Plum);
            c.fill(8, y + 2, 6, 6, s.ok() ? Green : Red);
            c.text(PixelCanvas.ellipsis(s.name(), 196, FontSize.SMALL), 18, y, White, FontSize.SMALL);
            c.text(PixelCanvas.ellipsis(s.message(), 160, FontSize.SMALL), 218, y, s.ok() ? Yellow : Red, FontSize.SMALL);
        }
        var sel = od.sources.get(cursor);
        c.window(4, 163, 376, 40, Black, Lavender);
        var ul = PixelCanvas.wrap(sel.url(), 360, FontSize.SMALL);
        for (int i = 0; i < ul.size() && i < 1; i++) c.text(ul.get(i), 10, 167, Sky, FontSize.SMALL);
        c.text("保存先: %APPDATA%\\BuildQuestJava\\official (取ったページは raw に)", 10, 178, Silver, FontSize.SMALL);
        c.text("取得できない時は同梱の控え (" + OfficialStore.bundled().fetchedAt + " 取得) を使う", 10, 189, Slate, FontSize.SMALL);
    }

    private void drawDiff(PixelCanvas c) {
        c.text(PixelCanvas.ellipsis(diffTitle, 370, FontSize.SMALL), 6, 32, Yellow, FontSize.SMALL);
        int first = Math.max(0, Math.min(cursor, Math.max(0, diff.size() - 14)));
        for (int i = 0; i < 14 && first + i < diff.size(); i++)
            c.text(PixelCanvas.ellipsis("・" + diff.get(first + i), 370, FontSize.SMALL), 6, 46 + i * 11, White, FontSize.SMALL);
    }

    private void drawInstructions(PixelCanvas c, OfficialData od) {
        var order = instructionOrder();
        int used = usedCount();
        if (order.isEmpty()) {
            c.text("命令の説明がありません。Enter で取得してください。", 6, 50, Silver);
            return;
        }
        cursor = Math.max(0, Math.min(order.size() - 1, cursor));
        c.text("JVMS se" + od.jvmsUsed + " 第 6 章 の命令 " + od.instructions.size() + " 個 (★ = 題材のバイトコードに出てくる " + used + " 個)",
                6, 31, Yellow, FontSize.SMALL);
        int rows = 7;
        int first = Math.max(0, Math.min(cursor - rows / 2, order.size() - rows));
        for (int i = 0; i < rows && first + i < order.size(); i++) {
            int idx = first + i;
            var in = od.instruction(order.get(idx));
            int y = 43 + i * 10;
            if (idx == cursor) c.fill(4, y - 1, 376, 10, Plum);
            c.text(idx < used ? "★" : " ", 6, y, Yellow, FontSize.SMALL);
            c.text(in.mnemonic(), 18, y, Sky, FontSize.SMALL);
            c.text(String.format("%3d 0x%02x", in.opcode(), in.opcode()), 104, y, Slate, FontSize.SMALL);
            c.text(PixelCanvas.ellipsis(in.operation(), 228, FontSize.SMALL), 150, y, White, FontSize.SMALL);
        }
        var in = od.instruction(order.get(cursor));
        c.window(4, 114, 376, 90, Black, Lavender);
        c.text(PixelCanvas.ellipsis("§6.5 " + in.section() + "  " + od.jvmsUrl(in), 362, FontSize.SMALL), 10, 119, Lavender, FontSize.SMALL);
        var ja = OpcodeNotes.of(in.mnemonic());
        c.text(ja.isEmpty() ? "(日本語の一言はなし。下の原文を参照)" : "= " + ja, 10, 130, Yellow, FontSize.SMALL);
        var dl = PixelCanvas.wrap(in.description(), 362, FontSize.SMALL);
        for (int i = 0; i < dl.size() && i < 6; i++)
            c.text(i == 5 && dl.size() > 6 ? PixelCanvas.ellipsis(dl.get(i) + " …", 362, FontSize.SMALL) : dl.get(i), 10, 142 + i * 10, Silver, FontSize.SMALL);
    }

    private void drawVersions(PixelCanvas c, OfficialData od) {
        var major = game.facts.majorVersion;
        c.text("JVMS 表 1.2-A  Java SE と class ファイルの major (題材の .class は major " + major + ")", 6, 31, Yellow, FontSize.SMALL);
        c.text("いまの JVMS が読める major: " + od.majorMin + "〜" + od.majorMax, 6, 42, Silver, FontSize.SMALL);
        var rows = od.classVersions;
        if (rows.isEmpty()) {
            c.text("版数表がありません。Enter で取得してください。", 6, 60, Silver);
            return;
        }
        int perCol = 12;
        int start = Math.max(0, rows.size() - perCol * 2);
        for (int i = start; i < rows.size(); i++) {
            int k = i - start;
            int col = k / perCol;
            int y = 56 + (k % perCol) * 11;
            int x = 6 + col * 188;
            var r = rows.get(i);
            boolean hit = r.latest() == major;
            if (hit) c.fill(x - 2, y - 1, 184, 11, Plum);
            c.text(PixelCanvas.ellipsis("Java SE " + r.javaSe(), 64, FontSize.SMALL), x, y, hit ? Yellow : White, FontSize.SMALL);
            c.text(PixelCanvas.ellipsis(r.released(), 76, FontSize.SMALL), x + 64, y, Silver, FontSize.SMALL);
            c.text(r.earliest() + "〜" + r.latest(), x + 146, y, hit ? Yellow : Sky, FontSize.SMALL);
        }
        if (start > 0) c.text("(古い " + start + " 行は省略)", 6, 192, Slate, FontSize.SMALL);
    }

    private void drawJeps(PixelCanvas c, OfficialData od) {
        c.text("題材の書き方と、それを Java に入れた JEP", 6, 31, Yellow, FontSize.SMALL);
        int y = 43;
        for (var e : JavaSourceStats.FEATURES.entrySet()) {
            if (e.getKey().equals("lambda")) continue;
            var fj = od.featureJep(e.getKey());
            c.text(PixelCanvas.ellipsis(e.getValue(), 120, FontSize.SMALL), 6, y, White, FontSize.SMALL);
            c.text(game.facts.feature(e.getKey()) + " 個", 128, y, Yellow, FontSize.SMALL);
            if (fj != null) {
                c.text(PixelCanvas.ellipsis("JEP " + fj.jep() + " (JDK " + fj.release() + ") " + fj.title(), 196, FontSize.SMALL), 170, y,
                        fj.confirmed() ? Lavender : Slate, FontSize.SMALL);
            }
            y += 11;
        }
        int ga = od.latestGa(), dev = od.inDevelopment();
        c.text("最新の JDK: " + ga + " (GA)  開発中: " + dev + "   openjdk.org/projects/jdk/", 6, 116, Yellow, FontSize.SMALL);
        var list = od.jeps.getOrDefault(ga, List.of());
        int first = Math.max(0, Math.min(cursor, Math.max(0, list.size() - 7)));
        for (int i = 0; i < 7 && first + i < list.size(); i++) {
            var j = list.get(first + i);
            c.text(PixelCanvas.ellipsis("JEP " + j.number() + "  " + j.title(), 370, FontSize.SMALL), 10, 128 + i * 10, White, FontSize.SMALL);
        }
        if (list.isEmpty()) c.text("(JEP 一覧がありません)", 10, 130, Slate, FontSize.SMALL);
    }

    private void drawDeps(PixelCanvas c, OfficialData od) {
        c.text("Maven Central の最新版と、題材の pom.xml の版", 6, 31, Yellow, FontSize.SMALL);
        c.text("Maven 本体: 最新 " + od.mavenLatest + " / 安定版 " + od.mavenLatestStable + "  (この PC は 3.9 系)", 6, 43, Silver, FontSize.SMALL);
        c.fill(4, 56, 376, 11, Slate);
        c.text("artifactId", 8, 57, White, FontSize.SMALL);
        c.text("題材の版", 160, 57, White, FontSize.SMALL);
        c.text("最新 (同じ系統)", 250, 57, White, FontSize.SMALL);
        int y = 70;
        for (var d : od.deps) {
            boolean same = d.used().equals(d.latest());
            c.text(PixelCanvas.ellipsis(d.artifactId(), 150, FontSize.SMALL), 8, y, White, FontSize.SMALL);
            c.text(PixelCanvas.ellipsis(d.used(), 88, FontSize.SMALL), 160, y, Silver, FontSize.SMALL);
            c.text(PixelCanvas.ellipsis(d.latest().isEmpty() ? "?" : d.latest(), 110, FontSize.SMALL), 250, y, same ? Green : Orange, FontSize.SMALL);
            c.text(same ? "最新" : "新版あり", 344, y, same ? Green : Orange, FontSize.SMALL);
            y += 12;
        }
        c.text("緑 = 題材は最新版を使っている / 橙 = もっと新しい版がある", 6, 190, Silver, FontSize.SMALL);
    }

    private void drawJava(PixelCanvas c, OfficialData od) {
        c.text("java コマンドの説明 (Java SE " + od.javaManVersion + " の man ページ、原文の最初の段落)", 6, 31, Yellow, FontSize.SMALL);
        int y = 44;
        for (var e : od.javaOptions.entrySet()) {
            if (y > 190) break;
            c.text(e.getKey(), 6, y, Sky, FontSize.SMALL);
            var dl = PixelCanvas.wrap(e.getValue(), 366, FontSize.SMALL);
            for (int i = 0; i < dl.size() && i < 2; i++)
                c.text(i == 1 && dl.size() > 2 ? PixelCanvas.ellipsis(dl.get(i) + " …", 366, FontSize.SMALL) : dl.get(i), 12, y + 10 + i * 10, Silver, FontSize.SMALL);
            y += 10 + Math.min(2, dl.size()) * 10 + 4;
        }
    }

    @Override
    public void key(int code) {
        switch (code) {
            case KeyEvent.VK_LEFT -> {
                page((page + PAGES.length - 1) % PAGES.length);
                game.sfx.play(Sound.SELECT);
            }
            case KeyEvent.VK_RIGHT, KeyEvent.VK_TAB -> {
                page((page + 1) % PAGES.length);
                game.sfx.play(Sound.SELECT);
            }
            case KeyEvent.VK_UP -> cursor = Math.max(0, cursor - 1);
            case KeyEvent.VK_DOWN -> cursor++;
            case KeyEvent.VK_PAGE_DOWN -> cursor += 7;
            case KeyEvent.VK_PAGE_UP -> cursor = Math.max(0, cursor - 7);
            case KeyEvent.VK_ENTER, KeyEvent.VK_F5 -> fetch();
            case KeyEvent.VK_ESCAPE, KeyEvent.VK_BACK_SPACE -> game.go(back.get());
            default -> { }
        }
    }

    @Override
    public void click(int x, int y, int button) {
        if (button == RIGHT) {
            game.go(back.get());
            return;
        }
        if (y >= 16 && y < 28) page(Math.min(PAGES.length - 1, (x - 4) / 54));
    }

    public void cursor(int c) {
        cursor = c;
    }
}
