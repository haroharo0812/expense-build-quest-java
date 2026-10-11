package buildquest.app;

import buildquest.app.engine.PixelCanvas;
import buildquest.app.engine.PixelCanvas.FontSize;
import buildquest.app.engine.Sfx;
import buildquest.core.pixel.Palette;
import buildquest.core.pixel.SpriteBank;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** ドット文字のキャンバス・折り返し・ドット絵・効果音。 */
class CanvasTest {

    static int countColor(PixelCanvas c, int x0, int y0, int w, int h, int color) {
        int n = 0;
        for (int y = y0; y < y0 + h; y++)
            for (int x = x0; x < x0 + w; x++)
                if (c.get(x, y) == Palette.RGB[color]) n++;
        return n;
    }

    @Test
    void measuresHalfAndFullWidth() {
        assertEquals(6, PixelCanvas.charWidth('A', FontSize.NORMAL));
        assertEquals(12, PixelCanvas.charWidth('あ', FontSize.NORMAL));
        assertEquals(5, PixelCanvas.charWidth('ｱ', FontSize.SMALL), "半角カナは半角");
        assertEquals(10 + 5, PixelCanvas.measure("あA", FontSize.SMALL));
    }

    @Test
    void wrapKeepsWordsAndHangsPunctuation() {
        var lines = PixelCanvas.wrap("これは長い文です。PasswordHasher.verify を呼ぶ", 12 * 14);
        assertTrue(lines.stream().noneMatch(l -> l.startsWith("。") || l.startsWith("、")));
        assertTrue(lines.stream().anyMatch(l -> l.contains("PasswordHasher.verify")), "英数字の単語は切らない: " + lines);
        assertEquals(List.of("108,575 行"), PixelCanvas.wrap("108,575 行", 200), "数字の , で切らない");
        assertEquals(2, PixelCanvas.wrap("a\nb", 100).size());
    }

    @Test
    void ellipsisFits() {
        var s = PixelCanvas.ellipsis("あいうえおかきくけこ", 50, FontSize.NORMAL);
        assertTrue(PixelCanvas.measure(s) <= 50);
        assertTrue(s.endsWith("…"));
        assertEquals("abc", PixelCanvas.ellipsis("abc", 50, FontSize.NORMAL));
    }

    @Test
    void japaneseGlyphsAreDrawnWithoutAntialiasing() {
        var c = new PixelCanvas();
        c.clear(Palette.Black);
        c.text("日本語のドット文字", 10, 10, Palette.White);
        int white = countColor(c, 10, 10, 120, 14, Palette.White);
        assertTrue(white > 60, "文字が描かれていない (フォント: " + PixelCanvas.fontFamily + ")");
        // アンチエイリアスなし: 黒と白以外の色が無い
        for (int y = 10; y < 24; y++)
            for (int x = 10; x < 130; x++) {
                int v = c.get(x, y);
                assertTrue(v == Palette.RGB[Palette.Black] || v == Palette.RGB[Palette.White], "中間色がある (" + x + "," + y + ")");
            }
    }

    @Test
    void usesAJapaneseCapableFont() {
        new PixelCanvas();
        assertTrue(List.of("MS Gothic", "ＭＳ ゴシック", "BIZ UDGothic", "MS UI Gothic", "Monospaced").contains(PixelCanvas.fontFamily));
        if (System.getProperty("os.name").startsWith("Windows")) assertEquals("MS Gothic", PixelCanvas.fontFamily);
    }

    @Test
    void shapesStayInsideTheCanvas() {
        var c = new PixelCanvas();
        c.fill(-10, -10, 1000, 1000, Palette.Red);
        c.line(-50, -50, 500, 300, Palette.Green);
        c.circle(0, 0, 20, Palette.Sky, true);
        c.dither(-5, -5, 50, 50, Palette.Navy, 2);
        c.sprite("hakase", 370, 200, 4);
        assertEquals(Palette.RGB[Palette.Red], c.get(383, 0));
    }

    @Test
    void spritesAreRectangularAndUsePalette() {
        assertTrue(SpriteBank.ALL.size() >= 20);
        for (var s : SpriteBank.ALL.values()) {
            assertEquals(s.width * s.height, s.pixels.length);
            for (int p : s.pixels) assertTrue(p >= -1 && p < 16);
        }
        var size = PixelCanvas.spriteSize("jar");
        assertEquals(10, size[0]);
    }

    @Test
    void ditherCoversAQuarterPerLevel() {
        var c = new PixelCanvas();
        c.clear(Palette.Black);
        c.dither(0, 0, 40, 40, Palette.White, 1);
        assertEquals(400, countColor(c, 0, 0, 40, 40, Palette.White));
        c.dither(0, 0, 40, 40, Palette.White, 4);
        assertEquals(1600, countColor(c, 0, 0, 40, 40, Palette.White));
    }

    @Test
    void squareWaveSounds() {
        for (var s : Sfx.Sound.values()) {
            var w = Sfx.wave(Sfx.notes(s));
            double sec = 0;
            for (var n : Sfx.notes(s)) sec += n[1];
            assertEquals((int) Math.round(Sfx.RATE * sec), w.length, 2.0 * Sfx.notes(s).length);
            for (byte b : w) assertTrue((b & 0xFF) >= 128 - 40 && (b & 0xFF) <= 128 + 40);
        }
    }

    @Test
    void silentSfxNeverThrows() {
        try (var sfx = new Sfx(false)) {
            assertFalse(sfx.available());
            for (var s : Sfx.Sound.values()) sfx.play(s);
        }
    }
}
