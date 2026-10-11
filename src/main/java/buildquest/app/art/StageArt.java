package buildquest.app.art;

import buildquest.app.engine.PixelCanvas;
import buildquest.app.engine.PixelCanvas.FontSize;
import buildquest.core.classfile.OpcodeNotes;
import buildquest.core.facts.ProjectFacts;
import buildquest.core.lang.JavacProbe;
import buildquest.core.lang.MiniLexer;
import buildquest.core.official.OfficialData;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static buildquest.core.pixel.Palette.*;

/**
 * ステージの各コマのアニメーション。scene 名ごとに 1 つの描画関数を持ち、
 * t (そのコマに入ってからの秒数) だけで絵が決まる (= 何度描いても同じ絵になる)。
 * 描いてよい範囲は y = TOP〜BOTTOM (上は見出し帯、下は会話窓)。
 */
public final class StageArt {
    private StageArt() { }

    public static final int TOP = 14;
    public static final int BOTTOM = 146;
    public static final int AREA_H = BOTTOM - TOP;

    /** アニメーションが参照するもの。 */
    public record Ctx(ProjectFacts facts, byte[] salt, byte[] key, Map<String, String> measured, OfficialData official,
                      JavacProbe.Result javac) { }

    @FunctionalInterface
    public interface Painter {
        void paint(PixelCanvas c, double t, Ctx x);
    }

    private static final Map<String, Painter> PAINTERS = new LinkedHashMap<>();

    static {
        Art1.register(PAINTERS);
        Art2.register(PAINTERS);
        Art3.register(PAINTERS);
        Art4.register(PAINTERS);
        Art5.register(PAINTERS);
        Art6.register(PAINTERS);
        Art7.register(PAINTERS);
        Art8.register(PAINTERS);
    }

    public static boolean has(String scene) {
        return PAINTERS.containsKey(scene);
    }

    public static Set<String> sceneNames() {
        return PAINTERS.keySet();
    }

    public static void draw(String scene, PixelCanvas c, double t, Ctx x) {
        var p = PAINTERS.get(scene);
        if (p != null) p.paint(c, t, x);
        else {
            bg(c, Black);
            c.textCenter("(未定義の場面 " + scene + ")", 192, 70, Red);
        }
    }

    /*================================================================ 共通の小道具 */

    /** start 秒から dur 秒かけて 0→1。 */
    static double p(double t, double start, double dur) {
        return Math.max(0, Math.min(1, (t - start) / dur));
    }

    static int lerp(int a, int b, double p) {
        return a + (int) Math.round((b - a) * p);
    }

    static double ease(double p) {
        return p < 0.5 ? 2 * p * p : 1 - Math.pow(-2 * p + 2, 2) / 2;
    }

    static boolean blink(double t, double hz) {
        return (int) (t * hz * 2) % 2 == 0;
    }

    /** 周期 period 秒でくり返す t。 */
    static double loop(double t, double period) {
        return t % period;
    }

    static void bg(PixelCanvas c, int color) {
        c.fill(0, TOP, PixelCanvas.W, AREA_H, color);
    }

    /** 方眼の背景 (工場・設計図の雰囲気)。 */
    static void grid(PixelCanvas c, int bg, int line, int step) {
        bg(c, bg);
        for (int x = 0; x < PixelCanvas.W; x += step) c.fill(x, TOP, 1, AREA_H, line);
        for (int y = TOP; y < BOTTOM; y += step) c.fill(0, y, PixelCanvas.W, 1, line);
    }

    /** 上下にゆれる (待機のアニメーション)。 */
    static int bob(double t, double speed) {
        return (int) (Math.sin(t * speed * Math.PI) * 1.5);
    }

    static void hero(PixelCanvas c, int x, int y, double t, boolean walking, boolean flip) {
        c.sprite(walking && (int) (t * 6) % 2 == 1 ? "hero2" : "hero", x, y + (walking ? 0 : bob(t, 1)), 2, flip, null);
    }

    static void hakase(PixelCanvas c, int x, int y, double t, boolean flip) {
        c.sprite("hakase", x, y + bob(t, 0.8), 2, flip, null);
    }

    /** ロボット (色違いで Maven / javac / JVM / JIT / AI を描き分ける)。 */
    static void robot(PixelCanvas c, int x, int y, double t, String remap, int scale) {
        c.sprite("robot", x, y + bob(t, 1.2), scale, false, remap);
    }

    public static final String JAVAC_REMAP = "6e52";
    public static final String JVM_REMAP = "6c51c7";
    public static final String JIT_REMAP = "6952";
    public static final String AI_REMAP = "6d52cb";

    /** 歯車。t で向きを変えて回っているように見せる。 */
    static void gear(PixelCanvas c, int x, int y, double t, int scale, String remap) {
        c.sprite("gear", x, y, scale, (int) (t * 6) % 2 == 1, remap);
    }

    /** 線に沿って動く光の粒 (データが流れている表現)。 */
    static void packet(PixelCanvas c, int x0, int y0, int x1, int y1, double p, int color, int size) {
        int x = lerp(x0, x1, p);
        int y = lerp(y0, y1, p);
        c.fill(x - size / 2, y - size / 2, size, size, color);
        c.rect(x - size / 2 - 1, y - size / 2 - 1, size + 2, size + 2, Black);
    }

    static void check(PixelCanvas c, int x, int y, int color) {
        c.line(x, y + 3, x + 2, y + 5, color);
        c.line(x + 2, y + 5, x + 7, y, color);
        c.line(x, y + 4, x + 2, y + 6, color);
        c.line(x + 2, y + 6, x + 7, y + 1, color);
    }

    static void cross(PixelCanvas c, int x, int y, int size, int color) {
        c.line(x, y, x + size, y + size, color);
        c.line(x + 1, y, x + size + 1, y + size, color);
        c.line(x + size, y, x, y + size, color);
        c.line(x + size + 1, y, x + 1, y + size, color);
    }

    /** マウスの矢印。 */
    static void cursor(PixelCanvas c, int x, int y) {
        for (int i = 0; i < 8; i++) {
            c.fill(x, y + i, i + 1, 1, White);
            c.pixel(x + i + 1, y + i, Black);
        }
        c.fill(x, y + 8, 5, 1, Black);
        c.fill(x + 2, y + 8, 2, 3, White);
        c.line(x, y, x, y + 8, Black);
    }

    /** フキダシ (\n で改行)。 */
    static void bubble(PixelCanvas c, int x, int y, String text, int tailX, int tailY, FontSize size) {
        var lines = text.split("\n");
        int w = 0;
        for (var l : lines) w = Math.max(w, PixelCanvas.measure(l, size));
        w += 8;
        int lh = PixelCanvas.lineHeight(size);
        int h = lines.length * lh + 6;
        c.line(tailX, tailY, x + w / 2 - 3, y + h - 1, Black);
        c.line(tailX + 1, tailY, x + w / 2 + 3, y + h - 1, Black);
        c.fill(x, y, w, h, White);
        c.rect(x, y, w, h, Black);
        for (int i = 0; i < lines.length; i++) c.text(lines[i], x + 4, y + 3 + i * lh, Black, size);
    }

    /** ファイルのアイコン + 名前。 */
    static void fileIcon(PixelCanvas c, int x, int y, String name, int fg) {
        c.sprite("file", x, y, 1);
        if (!name.isEmpty()) c.text(name, x + 12, y + 1, fg, FontSize.SMALL);
    }

    /** 名前付きの箱。 */
    static void block(PixelCanvas c, int x, int y, int w, int h, String text, int bg, int fg, FontSize size) {
        c.fill(x, y, w, h, bg);
        c.rect(x, y, w, h, Black);
        c.fill(x + 1, y + h - 2, w - 2, 1, Black);
        c.textCenter(text, x + w / 2, y + (h - PixelCanvas.lineHeight(size)) / 2 + 1, fg, size);
    }

    static void block(PixelCanvas c, int x, int y, int w, int h, String text, int bg, int fg) {
        block(c, x, y, w, h, text, bg, fg, FontSize.SMALL);
    }

    public static int tokenColor(MiniLexer.Kind k) {
        return switch (k) {
            case KEYWORD -> Sky;
            case IDENTIFIER -> White;
            case NUMBER -> Pink;
            case STRING -> Orange;
            case COMMENT -> Green;
            case PUNCTUATION -> Silver;
            case WHITESPACE -> White;
        };
    }

    /**
     * 色付きのコードを描く (10px)。visibleChars 文字まで表示し、それ以降は描かない
     * (タイプ中の表現)。戻り値は最後に描いた文字の位置 (カーソル用)。
     */
    static int[] code(PixelCanvas c, List<String> lines, int x, int y, int maxLines, int firstLine, int visibleChars,
                      int lineNoWidth, int highlight, int maxWidth) {
        int shown = 0;
        int[] cur = {x, y};
        for (int i = 0; i < maxLines && firstLine + i < lines.size(); i++) {
            int ln = firstLine + i;
            int yy = y + i * 10;
            if (ln == highlight) c.fill(x - 2, yy - 1, Math.min(380 - x, maxWidth + 4), 10, Plum);
            if (lineNoWidth > 0) c.text(String.format("%3d", ln + 1), x, yy, Slate, FontSize.SMALL);
            int xx = x + lineNoWidth;
            var line = PixelCanvas.measure(lines.get(ln), FontSize.SMALL) > maxWidth - lineNoWidth
                    ? PixelCanvas.ellipsis(lines.get(ln), maxWidth - lineNoWidth, FontSize.SMALL) : lines.get(ln);
            for (var tok : MiniLexer.tokenize(line)) {
                var text = tok.text();
                if (shown >= visibleChars) return cur;
                if (shown + text.length() > visibleChars) text = text.substring(0, visibleChars - shown);
                c.text(text, xx, yy, tokenColor(tok.kind()), FontSize.SMALL);
                xx += PixelCanvas.measure(text, FontSize.SMALL);
                shown += text.length();
                cur = new int[] {xx, yy};
            }
            shown++;
            cur = new int[] {x + lineNoWidth, yy + 10};
        }
        return cur;
    }

    static int countChars(List<String> lines, int upto) {
        int n = 0;
        for (int i = 0; i < upto && i < lines.size(); i++) n += lines.get(i).length() + 1;
        return n;
    }

    /** コードの窓 (タイトルバー付き)。 */
    static void codePanel(PixelCanvas c, int x0, int y0, int w, List<String> lines, int highlight, String title) {
        c.appWindow(x0, y0, w, lines.size() * 10 + 18, title, Sky, Black);
        code(c, lines, x0 + 6, y0 + 15, lines.size(), 0, Integer.MAX_VALUE, 0, highlight, w - 12);
    }

    /**
     * バイトコードの 1 行 ("  12: invokestatic  PasswordHasher.derive(...)") を色分けして描く。
     * 位置は灰色、命令名は空色、残りは白 (hot なら黄色)。
     */
    static void bytecodeLine(PixelCanvas c, String ln, int x, int y, int width, boolean hot) {
        int colon = ln.indexOf(':');
        if (colon > 0 && colon < 6) {
            c.text(ln.substring(0, colon + 1), x, y, Slate, FontSize.SMALL);
            var rest = ln.substring(colon + 1).strip();
            int sp = rest.indexOf(' ');
            var op = sp > 0 ? rest.substring(0, sp) : rest;
            c.text(op, x + 30, y, Sky, FontSize.SMALL);
            if (sp > 0)
                c.text(PixelCanvas.ellipsis(rest.substring(sp + 1).strip(), width - 105, FontSize.SMALL), x + 105, y, hot ? Yellow : White, FontSize.SMALL);
        } else c.text(PixelCanvas.ellipsis(ln, width, FontSize.SMALL), x, y, White, FontSize.SMALL);
    }

    /** 命令名を取り出す ("  12: invokestatic …" → invokestatic)。 */
    public static String mnemonicOf(String line) {
        int colon = line.indexOf(':');
        var rest = colon >= 0 ? line.substring(colon + 1).strip() : line.strip();
        int sp = rest.indexOf(' ');
        return sp > 0 ? rest.substring(0, sp) : rest;
    }

    /**
     * 画面下の帯に、命令の公式の説明 (JVMS 第 6 章の Operation) と日本語の一言を出す。
     */
    static void officialNote(PixelCanvas c, OfficialData od, String mnemonic, int y) {
        c.fill(0, y, PixelCanvas.W, BOTTOM - y, Black);
        var in = od == null ? null : od.instruction(mnemonic);
        var ja = OpcodeNotes.of(mnemonic);
        c.label("公式", 4, y + 1, Black, Lavender);
        if (in != null) {
            c.text(PixelCanvas.ellipsis("JVMS se" + od.jvmsUsed + " §6.5 " + mnemonic + " (0x" + Integer.toHexString(in.opcode()) + "): "
                    + in.operation(), 350, FontSize.SMALL), 30, y + 1, Lavender, FontSize.SMALL);
        } else c.text(mnemonic + " : 公式の説明は未取得 (公式資料室で取得)", 30, y + 1, Slate, FontSize.SMALL);
        if (!ja.isEmpty()) c.text(PixelCanvas.ellipsis("= " + ja, 330, FontSize.SMALL), 50, y + 12, White, FontSize.SMALL);
    }
}
