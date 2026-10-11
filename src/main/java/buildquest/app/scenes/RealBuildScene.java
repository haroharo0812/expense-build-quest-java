package buildquest.app.scenes;

import buildquest.app.engine.Game;
import buildquest.app.engine.PixelCanvas;
import buildquest.app.engine.PixelCanvas.FontSize;
import buildquest.app.engine.Scene;
import buildquest.app.engine.Sfx.Sound;
import buildquest.app.engine.Ui;
import buildquest.core.classfile.ClassFile;
import buildquest.core.classfile.Disassembler;
import buildquest.core.classfile.OpcodeNotes;
import buildquest.core.content.StageCatalog;
import buildquest.core.facts.ProjectScanner;
import buildquest.core.facts.RealBuild;

import java.awt.event.KeyEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;

import static buildquest.core.pixel.Palette.*;

/**
 * 題材を、この PC の Maven で本当にコンパイルしてみせる。
 * 作業は %TEMP%\BuildQuestJava\work で行い、題材のフォルダには書き込まない。
 * できた PasswordHasher.class を逆アセンブルし、命令ごとに JVMS の公式の説明を重ねる。
 */
public final class RealBuildScene extends Scene {
    public enum State { READY, RUNNING, SUCCEEDED, FAILED, UNAVAILABLE }

    private volatile State state;
    private final Path root;
    private final ConcurrentLinkedQueue<String> incoming = new ConcurrentLinkedQueue<>();
    private final List<String> log = new ArrayList<>();
    private final List<Process> processes = new CopyOnWriteArrayList<>();
    private volatile RealBuild.Result result;
    private final List<String> bytecode = new ArrayList<>();
    private boolean showBytecode;
    private int cursor;
    private double started;

    public RealBuildScene(Game game) {
        super(game);
        Path r = game.facts.live ? Path.of(game.facts.sourceRoot) : ProjectScanner.locate(ProjectScanner.appLocation());
        root = r != null && ProjectScanner.isRoot(r) ? r : null;
        state = root == null ? State.UNAVAILABLE : State.READY;
    }

    public State state() {
        return state;
    }

    public List<String> log() {
        return log;
    }

    public List<String> bytecode() {
        return bytecode;
    }

    public boolean showingBytecode() {
        return showBytecode;
    }

    /** mvn compile を裏で始める (Enter と同じ)。 */
    public void start() {
        if (state == State.RUNNING || state == State.UNAVAILABLE) return;
        log.clear();
        bytecode.clear();
        showBytecode = false;
        cursor = 0;
        state = State.RUNNING;
        started = time;
        game.sfx.play(Sound.CONFIRM);
        var t = new Thread(() -> {
            var r = RealBuild.build(root, incoming::add, processes);
            result = r;
            state = r.ok() ? State.SUCCEEDED : State.FAILED;
        }, "real-build");
        t.setDaemon(true);
        t.start();
    }

    /** できた class ファイルを読む (テスト・自動撮影でも使う)。 */
    public void loadBytecode(Path classFile) {
        bytecode.clear();
        try {
            var cf = ClassFile.parse(Files.readAllBytes(classFile));
            bytecode.add("== verify  (class ファイル版 " + cf.major + "." + cf.minor + " / 定数 " + cf.constantCount() + " 枠)");
            bytecode.addAll(Disassembler.lines(cf, "verify"));
            bytecode.add("== derive");
            bytecode.addAll(Disassembler.lines(cf, "derive"));
            bytecode.add("== create");
            bytecode.addAll(Disassembler.lines(cf, "create"));
        } catch (Exception ex) {
            bytecode.add("読めませんでした: " + ex.getMessage());
        }
        cursor = Math.min(1, bytecode.size() - 1);
    }

    private boolean loaded;

    @Override
    public void update(double dt) {
        super.update(dt);
        String line;
        while ((line = incoming.poll()) != null) log.add(line);
        if (state == State.SUCCEEDED && !loaded && result != null) {
            loaded = true;
            if (result.classFile() != null) loadBytecode(result.classFile());
            game.sfx.play(Sound.CLEAR);
        } else if (state == State.FAILED && !loaded && result != null) {
            loaded = true;
            game.sfx.play(Sound.WRONG);
        }
        if (state == State.RUNNING) loaded = false;
    }

    /** 自動撮影用: ログと結果を外から入れる。 */
    public void injectForShots(List<String> lines, State s, Path classFile, long millis) {
        result = new RealBuild.Result(s == State.SUCCEEDED ? 0 : 1, false, classFile, millis);
        log.clear();
        log.addAll(lines);
        state = s;
        if (classFile != null) loadBytecode(classFile);
        loaded = true;
    }

    public void toggleBytecode() {
        if (!bytecode.isEmpty()) showBytecode = !showBytecode;
    }

    public void moveCursor(int d) {
        if (bytecode.isEmpty()) return;
        int c = cursor;
        do {
            c = Math.max(0, Math.min(bytecode.size() - 1, c + d));
            if (c == 0 || c == bytecode.size() - 1) break;
        } while (bytecode.get(c).startsWith("=="));
        cursor = c;
    }

    @Override
    public void draw(PixelCanvas c) {
        c.clear(Navy);
        var status = switch (state) {
            case RUNNING -> String.format("ビルド中 %.1f 秒", time - started);
            case SUCCEEDED -> String.format("成功 %.1f 秒", result == null ? 0 : result.millis() / 1000.0);
            case FAILED -> "失敗";
            case UNAVAILABLE -> "題材フォルダなし";
            case READY -> "待機中";
        };
        Ui.hud(c, "本物のビルドを見る", status, state == State.FAILED ? Red : Green);

        if (showBytecode && !bytecode.isEmpty()) drawBytecode(c);
        else {
            c.appWindow(6, 18, 290, 128, "ターミナル (%TEMP%\\BuildQuestJava\\work)", Slate, Black);
            int first = Math.max(0, log.size() - 11);
            for (int i = first; i < log.size(); i++) {
                var ln = log.get(i);
                int col = ln.contains("ERROR") ? Red : ln.contains("WARN") ? Orange : ln.contains("BUILD SUCCESS") ? Yellow
                        : ln.contains("Compiling") || ln.contains("Nothing to compile") ? Green : ln.startsWith(">") ? White : Silver;
                var tmp = System.getProperty("java.io.tmpdir");
                var tmpSlash = "/" + tmp.replace('\\', '/');
                var shown = ln.replace(tmp, "%TEMP%\\").replace(tmpSlash, "%TEMP%/").replace("[INFO] ", "");
                c.text(PixelCanvas.ellipsis(shown, 280, FontSize.SMALL), 11, 33 + (i - first) * 10, col, FontSize.SMALL);
            }
            if (state == State.RUNNING && (int) (time * 3) % 2 == 0)
                c.fill(11, 33 + Math.min(10, log.size() - first) * 10, 5, 9, Silver);
            boolean working = state == State.RUNNING;
            c.sprite("robot", 314, 56 + (working ? (int) (Math.sin(time * 12) * 2) : 0), 3, false, null);
            c.labelCenter("Maven", 332, 44, Black, Silver);
            if (working) {
                c.sprite("gear", 306, 108, 2, (int) (time * 8) % 2 == 0, null);
                c.sprite("gear", 340, 112, 1, (int) (time * 8) % 2 == 1, "59");
            }
            if (state == State.SUCCEEDED) c.sprite("star", 340, 40, 2);
        }

        var msg = switch (state) {
            case UNAVAILABLE -> "題材の expense-accounting-java が見つからんので、本物のビルドはできん。環境変数 BUILDQUEST_JAVA_SOURCE でフォルダを教えてくれ。";
            case READY -> "Enter で、この PC の Maven が題材を本当にコンパイルする。写しを一時フォルダで使うので、題材のフォルダは汚さんぞ。";
            case RUNNING -> "Maven がライフサイクルを進め、javac が .java を .class に翻訳しておる。ステージ 2〜3 で見た流れそのものじゃ。";
            case SUCCEEDED -> showBytecode
                    ? "↑↓ で命令を選ぶと、下に JVMS の公式の説明が出る。Tab で戻る。"
                    : "ビルド成功! Tab で、できたての .class のバイトコードを見られる。Enter でもう一度 (2 回目は Nothing to compile のはず)。";
            case FAILED -> "ビルドに失敗した。ターミナルのエラーを確かめてくれ (JDK 25 と Maven が要る)。Enter でもう一度。";
        };
        Ui.dialog(c, StageCatalog.HAKASE, msg, 999, time, false, White);
    }

    private void drawBytecode(PixelCanvas c) {
        c.appWindow(6, 18, 372, 76, "できたての PasswordHasher.class (自作の読み取り器で逆アセンブル)", Lavender, Black);
        int rows = 6;
        int first = Math.max(0, Math.min(cursor - rows / 2, bytecode.size() - rows));
        for (int i = 0; i < rows && first + i < bytecode.size(); i++) {
            int ln = first + i;
            int y = 32 + i * 10;
            var s = bytecode.get(ln);
            if (s.startsWith("==")) {
                c.text(PixelCanvas.ellipsis(s, 360, FontSize.SMALL), 12, y, Yellow, FontSize.SMALL);
                continue;
            }
            if (ln == cursor) c.fill(8, y - 1, 368, 10, Plum);
            c.text(PixelCanvas.ellipsis(s, 360, FontSize.SMALL), 12, y, ln == cursor ? White : Sky, FontSize.SMALL);
        }
        // 公式の説明
        c.fill(4, 108, 376, 34, Black);
        c.rect(4, 108, 376, 34, Lavender);
        var line = bytecode.get(cursor);
        int colon = line.indexOf(':');
        var rest = colon >= 0 ? line.substring(colon + 1).strip() : line;
        int sp = rest.indexOf(' ');
        var mn = sp > 0 ? rest.substring(0, sp) : rest;
        var od = game.official;
        var in = od == null ? null : od.instruction(mn);
        if (in != null) {
            c.text(PixelCanvas.ellipsis("JVMS se" + od.jvmsUsed + " §6.5 " + in.section() + "  (" + mn + " = " + in.opcode() + ")  " + in.operation(), 368, FontSize.SMALL),
                    8, 110, Lavender, FontSize.SMALL);
            var dl = PixelCanvas.wrap(in.description(), 368, FontSize.SMALL);
            for (int i = 0; i < dl.size() && i < 2; i++)
                c.text(i == 1 && dl.size() > 2 ? PixelCanvas.ellipsis(dl.get(i) + " …", 368, FontSize.SMALL) : dl.get(i), 8, 120 + i * 10, Silver, FontSize.SMALL);
        } else c.text(mn + " : 公式の説明がありません (公式資料室で取得)", 8, 110, Slate, FontSize.SMALL);
        var ja = OpcodeNotes.of(mn);
        if (!ja.isEmpty()) c.label("= " + ja, 10, 96, Black, Yellow);
    }

    @Override
    public void key(int code) {
        switch (code) {
            case KeyEvent.VK_ENTER, KeyEvent.VK_SPACE -> {
                if (state != State.RUNNING && !showBytecode) start();
            }
            case KeyEvent.VK_TAB -> toggleBytecode();
            case KeyEvent.VK_UP -> moveCursor(-1);
            case KeyEvent.VK_DOWN -> moveCursor(1);
            case KeyEvent.VK_ESCAPE -> {
                if (showBytecode) showBytecode = false;
                else game.go(new TitleScene(game));
            }
            default -> { }
        }
    }

    @Override
    public void click(int x, int y, int button) {
        if (state == State.SUCCEEDED && button == RIGHT) toggleBytecode();
        else if (!showBytecode) key(KeyEvent.VK_ENTER);
    }

    @Override
    public void leave() {
        for (var p : processes) {
            try {
                p.descendants().forEach(ProcessHandle::destroy);
                p.destroy();
            } catch (Exception ex) {
                // 終了済みなら何もしない
            }
        }
    }
}
