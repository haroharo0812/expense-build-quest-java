package buildquest.app.engine;

import buildquest.core.pixel.Palette;
import buildquest.core.pixel.Sprite;
import buildquest.core.pixel.SpriteBank;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 384×216 の低解像度キャンバス。ここに描いてから整数倍に拡大して画面へ出す。
 * 図形はピクセル配列へ直接書き、文字は「ＭＳ ゴシック」をアンチエイリアスなしで描いてドット文字にする。
 * 文字の幅は「半角 = 高さの半分、全角 = 高さ」と決めて 1 文字ずつ置くので、測った幅と描いた幅がずれない。
 */
public final class PixelCanvas {
    public static final int W = 384;
    public static final int H = 216;

    public enum FontSize { NORMAL, SMALL }

    public final BufferedImage buffer = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
    private final int[] data = ((DataBufferInt) buffer.getRaster().getDataBuffer()).getData();
    private final Graphics2D g = buffer.createGraphics();
    private final Font normal;
    private final Font small;
    private final int ascentNormal;
    private final int ascentSmall;
    private final Color[] colors = new Color[16];

    /** 実際に使ったフォントの名前 (テスト・README 用)。 */
    public static String fontFamily = "";

    public PixelCanvas() {
        for (int i = 0; i < 16; i++) colors[i] = new Color(Palette.RGB[i]);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_SPEED);
        var face = pickFace();
        normal = new Font(face, Font.PLAIN, 12);
        small = new Font(face, Font.PLAIN, 10);
        ascentNormal = g.getFontMetrics(normal).getAscent();
        ascentSmall = g.getFontMetrics(small).getAscent();
    }

    /** 日本語が化けない等幅のゴシック。見つからなければ Java の論理フォント Monospaced。 */
    static String pickFace() {
        Set<String> names;
        try {
            names = Set.of(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames(Locale.ROOT));
        } catch (Exception ex) {
            names = Set.of();
        }
        for (var f : List.of("MS Gothic", "ＭＳ ゴシック", "BIZ UDGothic", "MS UI Gothic")) {
            if (names.contains(f)) {
                fontFamily = f;
                return f;
            }
        }
        fontFamily = Font.MONOSPACED;
        return Font.MONOSPACED;
    }

    /*================================================================ 図形 */

    public void clear(int c) {
        java.util.Arrays.fill(data, Palette.RGB[c]);
    }

    public void fill(int x, int y, int w, int h, int c) {
        if (w <= 0 || h <= 0) return;
        int x0 = Math.max(0, x), y0 = Math.max(0, y);
        int x1 = Math.min(W, x + w), y1 = Math.min(H, y + h);
        int rgb = Palette.RGB[c];
        for (int yy = y0; yy < y1; yy++) {
            int row = yy * W;
            for (int xx = x0; xx < x1; xx++) data[row + xx] = rgb;
        }
    }

    public void pixel(int x, int y, int c) {
        if (x >= 0 && y >= 0 && x < W && y < H) data[y * W + x] = Palette.RGB[c];
    }

    public int get(int x, int y) {
        return data[y * W + x] & 0xFFFFFF;
    }

    public void rect(int x, int y, int w, int h, int c) {
        fill(x, y, w, 1, c);
        fill(x, y + h - 1, w, 1, c);
        fill(x, y, 1, h, c);
        fill(x + w - 1, y, 1, h, c);
    }

    /** 網点で一部だけ塗る (ドット絵の半透明表現)。level は 1〜3 (4 分の level を塗る)。2×2 のベイヤー配列 0 2 / 3 1。 */
    public void dither(int x, int y, int w, int h, int c, int level) {
        if (w <= 0 || h <= 0 || level <= 0) return;
        if (level >= 4) {
            fill(x, y, w, h, c);
            return;
        }
        int rgb = Palette.RGB[c];
        int[] order = {0, 2, 3, 1};
        int x0 = Math.max(0, x), y0 = Math.max(0, y);
        int x1 = Math.min(W, x + w), y1 = Math.min(H, y + h);
        for (int yy = y0; yy < y1; yy++)
            for (int xx = x0; xx < x1; xx++)
                if (order[(xx & 1) + (yy & 1) * 2] < level) data[yy * W + xx] = rgb;
    }

    /** ブレゼンハムの直線。dash &gt; 0 なら点線 (offset でアニメーション)。 */
    public void line(int x0, int y0, int x1, int y1, int c, int dash, int offset) {
        int dx = Math.abs(x1 - x0), sx = x0 < x1 ? 1 : -1;
        int dy = -Math.abs(y1 - y0), sy = y0 < y1 ? 1 : -1;
        int err = dx + dy, n = 0;
        while (true) {
            if (dash <= 0 || Math.floorMod(Math.floorDiv(n + offset, dash), 2) == 0) pixel(x0, y0, c);
            if (x0 == x1 && y0 == y1) break;
            int e2 = 2 * err;
            if (e2 >= dy) {
                err += dy;
                x0 += sx;
            }
            if (e2 <= dx) {
                err += dx;
                y0 += sy;
            }
            if (++n > 4000) break;
        }
    }

    public void line(int x0, int y0, int x1, int y1, int c) {
        line(x0, y0, x1, y1, c, 0, 0);
    }

    /** 矢印 (先端に三角)。 */
    public void arrow(int x0, int y0, int x1, int y1, int c, int dash, int offset) {
        line(x0, y0, x1, y1, c, dash, offset);
        double ang = Math.atan2(y1 - y0, x1 - x0);
        for (int i = 1; i <= 3; i++) {
            int bx = x1 - (int) Math.round(Math.cos(ang) * i);
            int by = y1 - (int) Math.round(Math.sin(ang) * i);
            double px = -Math.sin(ang) * i;
            double py = Math.cos(ang) * i;
            line(bx - (int) Math.round(px), by - (int) Math.round(py), bx + (int) Math.round(px), by + (int) Math.round(py), c);
        }
    }

    public void arrow(int x0, int y0, int x1, int y1, int c) {
        arrow(x0, y0, x1, y1, c, 0, 0);
    }

    public void circle(int cx, int cy, int r, int c, boolean fill) {
        for (int y = -r; y <= r; y++)
            for (int x = -r; x <= r; x++) {
                int d = x * x + y * y;
                if (fill ? d <= r * r + r : d <= r * r + r && d >= (r - 1) * (r - 1) + (r - 1)) pixel(cx + x, cy + y, c);
            }
    }

    /** RPG 風の窓 (二重の枠)。 */
    public void window(int x, int y, int w, int h, int bg, int frame) {
        fill(x + 1, y + 1, w - 2, h - 2, bg);
        rect(x, y, w, h, Palette.Black);
        rect(x + 1, y + 1, w - 2, h - 2, frame);
        rect(x + 2, y + 2, w - 4, h - 4, Palette.Black);
    }

    /** OS 風の小窓 (タイトルバー付き)。 */
    public void appWindow(int x, int y, int w, int h, String title, int bar, int body) {
        fill(x, y, w, h, body);
        rect(x, y, w, h, Palette.Black);
        fill(x + 1, y + 1, w - 2, 11, bar);
        text(ellipsis(title, w - 22, FontSize.SMALL), x + 3, y + 2, Palette.White, FontSize.SMALL);
        fill(x + w - 10, y + 3, 7, 7, Palette.Red);
    }

    public void bar(int x, int y, int w, int h, double ratio, int fg, int bg) {
        fill(x, y, w, h, bg);
        fill(x, y, (int) Math.round(w * Math.max(0, Math.min(1, ratio))), h, fg);
    }

    /*================================================================ 文字 */

    public static int fullWidth(FontSize size) {
        return size == FontSize.NORMAL ? 12 : 10;
    }

    public static int charWidth(char ch, FontSize size) {
        int full = fullWidth(size);
        return isHalfWidth(ch) ? full / 2 : full;
    }

    public static boolean isHalfWidth(char ch) {
        return ch < 0x80 || (ch >= '｡' && ch <= 'ﾟ');
    }

    public static int measure(String s, FontSize size) {
        int w = 0;
        for (int i = 0; i < s.length(); i++) w += charWidth(s.charAt(i), size);
        return w;
    }

    public static int measure(String s) {
        return measure(s, FontSize.NORMAL);
    }

    public static int lineHeight(FontSize size) {
        return size == FontSize.NORMAL ? 14 : 11;
    }

    /** 幅に収まらない分を … で切る。 */
    public static String ellipsis(String s, int width, FontSize size) {
        if (measure(s, size) <= width) return s;
        int w = charWidth('…', size);
        var sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (w + charWidth(ch, size) > width) break;
            w += charWidth(ch, size);
            sb.append(ch);
        }
        return sb + "…";
    }

    private static final String NO_START = "、。，．・：；？！ー）」』】〉》”’,.)]}:;!?…";
    private static final String NO_END = "（「『【〈《([{";

    private static boolean isWordChar(char c) {
        return c < 0x80 && (Character.isLetterOrDigit(c) || "_.-\\/@%+#$<>=:,".indexOf(c) >= 0);
    }

    /**
     * 幅で折り返す。行頭に来てはいけない句読点・閉じ括弧はぶら下げる。
     * 英数字の単語 (空白で区切られた塊) は途中で切らない (長すぎる単語だけは切る)。
     */
    public static List<String> wrap(String text, int width, FontSize size) {
        var lines = new ArrayList<String>();
        for (var para : text.split("\n", -1)) {
            var line = new StringBuilder();
            int w = 0;
            int i = 0;
            while (i < para.length()) {
                int j = i;
                if (isWordChar(para.charAt(i))) {
                    while (j < para.length() && isWordChar(para.charAt(j))) j++;
                } else j = i + 1;
                var word = para.substring(i, j);
                int ww = measure(word, size);
                if (w + ww > width && !line.isEmpty() && !(word.length() == 1 && NO_START.indexOf(word.charAt(0)) >= 0)) {
                    var carry = "";
                    while (line.length() > 1 && NO_END.indexOf(line.charAt(line.length() - 1)) >= 0) {
                        carry = line.charAt(line.length() - 1) + carry;
                        line.setLength(line.length() - 1);
                    }
                    lines.add(line.toString().stripTrailing());
                    line.setLength(0);
                    line.append(carry);
                    w = measure(carry, size);
                    if (word.equals(" ")) {
                        i = j;
                        continue;
                    }
                }
                if (ww > width) {
                    for (int k = 0; k < word.length(); k++) {
                        char ch = word.charAt(k);
                        if (w + charWidth(ch, size) > width && !line.isEmpty()) {
                            lines.add(line.toString());
                            line.setLength(0);
                            w = 0;
                        }
                        line.append(ch);
                        w += charWidth(ch, size);
                    }
                } else {
                    line.append(word);
                    w += ww;
                }
                i = j;
            }
            lines.add(line.toString().stripTrailing());
        }
        return lines;
    }

    public static List<String> wrap(String text, int width) {
        return wrap(text, width, FontSize.NORMAL);
    }

    /** 1 文字ずつ、決めた幅で置いていく。 */
    public void text(String s, int x, int y, int c, FontSize size) {
        if (s == null || s.isEmpty()) return;
        var font = size == FontSize.NORMAL ? normal : small;
        int base = y + (size == FontSize.NORMAL ? ascentNormal : ascentSmall);
        g.setFont(font);
        g.setColor(colors[c]);
        int xx = x;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            int cw = charWidth(ch, size);
            if (ch != ' ' && ch != '　' && xx < W && xx + cw > 0) g.drawString(String.valueOf(ch), xx, base);
            xx += cw;
        }
    }

    public void text(String s, int x, int y, int c) {
        text(s, x, y, c, FontSize.NORMAL);
    }

    /** 1 ドットの影付き文字。 */
    public void textShadow(String s, int x, int y, int c, FontSize size) {
        text(s, x + 1, y + 1, Palette.Black, size);
        text(s, x, y, c, size);
    }

    public void textCenter(String s, int cx, int y, int c, FontSize size, boolean shadow) {
        int x = cx - measure(s, size) / 2;
        if (shadow) textShadow(s, x, y, c, size);
        else text(s, x, y, c, size);
    }

    public void textCenter(String s, int cx, int y, int c, FontSize size) {
        textCenter(s, cx, y, c, size, false);
    }

    public void textCenter(String s, int cx, int y, int c) {
        textCenter(s, cx, y, c, FontSize.NORMAL, false);
    }

    /** 背景付きのラベル。 */
    public void label(String s, int x, int y, int fg, int bg, FontSize size) {
        int w = measure(s, size);
        fill(x - 2, y - 1, w + 4, lineHeight(size), bg);
        text(s, x, y, fg, size);
    }

    public void label(String s, int x, int y, int fg, int bg) {
        label(s, x, y, fg, bg, FontSize.SMALL);
    }

    public void labelCenter(String s, int cx, int y, int fg, int bg, FontSize size) {
        label(s, cx - measure(s, size) / 2, y, fg, bg, size);
    }

    public void labelCenter(String s, int cx, int y, int fg, int bg) {
        labelCenter(s, cx, y, fg, bg, FontSize.SMALL);
    }

    /** 12px の文字を scale 倍に拡大して描く (タイトル用の大きなドット文字)。 */
    public void bigText(String s, int x, int y, int c, int scale, int shadow) {
        int w = Math.max(1, measure(s));
        var tmp = new BufferedImage(w, 14, BufferedImage.TYPE_INT_ARGB);
        var tg = tmp.createGraphics();
        tg.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
        tg.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
        tg.setFont(normal);
        tg.setColor(Color.WHITE);
        int xx = 0;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            tg.drawString(String.valueOf(ch), xx, ascentNormal);
            xx += charWidth(ch, FontSize.NORMAL);
        }
        tg.dispose();
        for (int pass = shadow >= 0 ? 0 : 1; pass < 2; pass++) {
            int col = pass == 0 ? shadow : c;
            int off = pass == 0 ? scale : 0;
            for (int py = 0; py < 14; py++)
                for (int px = 0; px < w; px++)
                    if ((tmp.getRGB(px, py) >>> 24) > 0x80) fill(x + px * scale + off, y + py * scale + off, scale, scale, col);
        }
    }

    /*================================================================ ドット絵 */

    private final Map<String, int[]> remapCache = new HashMap<>();

    private int[] remapOf(String remap) {
        if (remap == null) return null;
        return remapCache.computeIfAbsent(remap, r -> {
            var map = new int[16];
            for (int i = 0; i < 16; i++) map[i] = i;
            for (int i = 0; i + 1 < r.length(); i += 2) map[Palette.indexOf(r.charAt(i))] = Palette.indexOf(r.charAt(i + 1));
            return map;
        });
    }

    /**
     * ドット絵を描く。remap は "56" のように「元の色番号→新しい色番号」を 2 文字ずつ並べたもの
     * (同じ絵を色違いで使う)。
     */
    public void sprite(String name, int x, int y, int scale, boolean flip, String remap) {
        Sprite s = SpriteBank.get(name);
        var map = remapOf(remap);
        for (int sy = 0; sy < s.height; sy++)
            for (int sx = 0; sx < s.width; sx++) {
                int p = s.at(sx, sy);
                if (p < 0) continue;
                int col = map == null ? p : map[p];
                int dx = flip ? s.width - 1 - sx : sx;
                fill(x + dx * scale, y + sy * scale, scale, scale, col);
            }
    }

    public void sprite(String name, int x, int y, int scale) {
        sprite(name, x, y, scale, false, null);
    }

    public static int[] spriteSize(String name) {
        var s = SpriteBank.get(name);
        return new int[] {s.width, s.height};
    }
}
