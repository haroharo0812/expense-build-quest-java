package buildquest.app.engine;

import buildquest.app.engine.PixelCanvas.FontSize;
import buildquest.core.content.Models.Phase;
import buildquest.core.content.StageCatalog;

import static buildquest.core.pixel.Palette.*;

/** 画面をまたいで使う部品 (会話窓・見出し帯など)。 */
public final class Ui {
    private Ui() { }

    public static final int DIALOG_Y = 150;
    public static final int DIALOG_TEXT_WIDTH = 356;
    public static final int DIALOG_MAX_LINES = 3;

    public static int speakerColor(String speaker) {
        return switch (speaker) {
            case StageCatalog.HAKASE -> White;
            case StageCatalog.MAVEN -> Silver;
            case StageCatalog.JAVAC -> Pink;
            case StageCatalog.JVM -> Sky;
            case StageCatalog.JIT -> Orange;
            case StageCatalog.SQLSERVER -> Yellow;
            default -> Green;
        };
    }

    public static int phaseColor(Phase p) {
        return switch (p) {
            case SOURCE -> Green;
            case BUILD -> Orange;
            case RUN -> Sky;
        };
    }

    /** 下の会話窓。typed 文字まで表示する。全部出たら ▼ を点滅させる。 */
    public static void dialog(PixelCanvas c, String speaker, String text, int typed, double time, boolean showArrow, int frame) {
        c.window(4, DIALOG_Y, 376, 64, Navy, frame);
        if (!speaker.isEmpty()) {
            int w = PixelCanvas.measure(speaker) + 12;
            c.fill(12, DIALOG_Y - 8, w, 14, Black);
            c.rect(12, DIALOG_Y - 8, w, 14, frame);
            c.text(speaker, 18, DIALOG_Y - 7, speakerColor(speaker));
        }
        var lines = PixelCanvas.wrap(text, DIALOG_TEXT_WIDTH);
        int left = typed;
        for (int i = 0; i < lines.size() && i < DIALOG_MAX_LINES; i++) {
            if (left <= 0) break;
            var s = lines.get(i).length() <= left ? lines.get(i) : lines.get(i).substring(0, left);
            left -= lines.get(i).length();
            c.text(s, 14, DIALOG_Y + 9 + i * 15, White);
        }
        if (showArrow && typed >= text.length() && (int) (time * 3) % 2 == 0) {
            c.fill(364, DIALOG_Y + 52, 7, 1, Yellow);
            c.fill(365, DIALOG_Y + 53, 5, 1, Yellow);
            c.fill(366, DIALOG_Y + 54, 3, 1, Yellow);
            c.fill(367, DIALOG_Y + 55, 1, 1, Yellow);
        }
    }

    public static void dialog(PixelCanvas c, String speaker, String text, int typed, double time) {
        dialog(c, speaker, text, typed, time, true, White);
    }

    /** 上の見出し帯。 */
    public static void hud(PixelCanvas c, String left, String right, int accent) {
        c.fill(0, 0, PixelCanvas.W, 13, Black);
        c.fill(0, 13, PixelCanvas.W, 1, accent);
        c.text(left, 4, 1, White);
        if (!right.isEmpty()) c.text(right, PixelCanvas.W - 4 - PixelCanvas.measure(right), 1, accent);
    }

    /** メニューの ▶ カーソル。 */
    public static void pointer(PixelCanvas c, int x, int y, double time, int color) {
        int dx = (int) (time * 4) % 2;
        for (int i = 0; i < 4; i++) c.fill(x + dx + i, y + i, 1, 9 - i * 2, color);
    }

    public static void pointer(PixelCanvas c, int x, int y, double time) {
        pointer(c, x, y, time, Yellow);
    }

    public static void stars(PixelCanvas c, int x, int y, int count, int max) {
        for (int i = 0; i < max; i++) c.sprite("star", x + i * 9, y, 1, false, i < count ? null : "a5");
    }

    /** 操作説明 (F1)。 */
    public static void help(PixelCanvas c) {
        c.dither(0, 0, PixelCanvas.W, PixelCanvas.H, Black, 3);
        c.window(30, 12, 324, 192, Navy, Yellow);
        c.textCenter("操作説明", 192, 20, Yellow);
        String[] rows = {
            "Enter / Space / クリック … すすむ・決定",
            "← / Backspace / 右クリック … 1 コマもどる",
            "↑ ↓ … 選ぶ (メニュー・クイズ・命令)",
            "A … 自動再生 ON / OFF",
            "Esc … マップ・タイトルへもどる",
            "G … 用語ずかん (マップで)",
            "O … 公式資料室 (タイトル・マップで)",
            "M … 音 ON / OFF     + / - … 文字の速さ",
            "F11 … 全画面   F12 … 画面を保存",
            "F1 … この説明を閉じる",
        };
        for (int i = 0; i < rows.length; i++) c.text(rows[i], 46, 40 + i * 15, White);
        c.text("※ 画面の保存先: ピクチャ\\BuildQuestJava", 46, 188, Silver, FontSize.SMALL);
    }
}
