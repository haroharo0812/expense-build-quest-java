package buildquest.app.scenes;

import buildquest.app.art.Art3;
import buildquest.app.art.Art5;
import buildquest.app.engine.Game;
import buildquest.app.engine.PixelCanvas;
import buildquest.app.engine.PixelCanvas.FontSize;
import buildquest.app.engine.Scene;
import buildquest.app.engine.Sfx.Sound;
import buildquest.app.engine.Ui;
import buildquest.core.facts.ProjectFacts;
import buildquest.core.lang.MiniLexer;

import java.awt.event.KeyEvent;
import java.util.ArrayList;

import static buildquest.core.pixel.Palette.*;

/** タイトル画面。 */
public final class TitleScene extends Scene {
    public static final String[] ITEMS = {"ぼうけんを はじめる", "用語ずかん", "本物のビルドを見る", "公式資料室", "おわる"};
    private int cursor;

    public TitleScene(Game game) {
        super(game);
    }

    public int cursor() {
        return cursor;
    }

    @Override
    public void draw(PixelCanvas c) {
        c.clear(Black);
        // 背景: ソースコードのトークンが流れ落ちる
        var lines = new ArrayList<String>(Art3.VERIFY_FALLBACK);
        lines.addAll(Art5.MAIN_SOURCE);
        for (int col = 0; col < 12; col++) {
            var ln = lines.get(col % lines.size());
            var toks = MiniLexer.significant(ln);
            int y = (int) ((time * (10 + col % 4 * 4) + col * 37) % 260) - 40;
            for (int i = 0; i < toks.size() && i < 6; i++) {
                var tx = toks.get(i).text();
                c.text(tx.length() > 12 ? tx.substring(0, 12) : tx, 4 + col * 32, y - i * 11, i == 0 ? Forest : Navy, FontSize.SMALL);
            }
        }
        c.fill(0, 186, PixelCanvas.W, 30, Forest);
        c.dither(0, 186, PixelCanvas.W, 4, Green, 2);

        int tw = PixelCanvas.measure("ビルドクエスト") * 3;
        int bob = (int) (Math.sin(time * 2) * 2);
        c.bigText("ビルドクエスト", (PixelCanvas.W - tw) / 2, 10 + bob, Yellow, 3, Plum);
        c.textCenter("～ ソースコードが動くまで ～  Java 版", 192, 56, White, FontSize.NORMAL, true);

        c.sprite("hero", 40, 132, 4);
        c.sprite("hakase", 300, 124, 4, true, null);

        c.window(118, 74, 148, 86, Navy, White);
        for (int i = 0; i < ITEMS.length; i++) {
            int y = 82 + i * 15;
            c.text(ITEMS[i], 140, y, i == cursor ? Yellow : White);
            if (i == cursor) Ui.pointer(c, 128, y + 2, time);
        }
        var f = game.facts;
        var src = f.live
                ? "題材: expense-accounting-java (実フォルダ " + f.packages.size() + " パッケージ / " + ProjectFacts.n0(f.totalFiles()) + " ファイル)"
                : "題材: expense-accounting-java (同梱の控え " + f.scannedAt + ")";
        c.textCenter(src, 192, 192, White, FontSize.SMALL, true);
        c.textCenter("F1 操作説明   M 音 " + (game.progress.muted ? "OFF" : "ON") + "   総得点 " + ProjectFacts.n0(game.progress.totalScore()),
                192, 204, Silver, FontSize.SMALL, true);
    }

    @Override
    public void key(int code) {
        switch (code) {
            case KeyEvent.VK_UP -> {
                cursor = (cursor + ITEMS.length - 1) % ITEMS.length;
                game.sfx.play(Sound.SELECT);
            }
            case KeyEvent.VK_DOWN -> {
                cursor = (cursor + 1) % ITEMS.length;
                game.sfx.play(Sound.SELECT);
            }
            case KeyEvent.VK_ENTER, KeyEvent.VK_SPACE, KeyEvent.VK_Z -> choose();
            case KeyEvent.VK_O -> {
                cursor = 3;
                choose();
            }
            case KeyEvent.VK_ESCAPE -> game.exit();
            default -> { }
        }
    }

    @Override
    public void click(int x, int y, int button) {
        for (int i = 0; i < ITEMS.length; i++) {
            int iy = 82 + i * 15;
            if (x >= 124 && x <= 262 && y >= iy - 2 && y < iy + 13) {
                cursor = i;
                choose();
                return;
            }
        }
    }

    public void choose() {
        game.sfx.play(Sound.CONFIRM);
        switch (cursor) {
            case 0 -> game.go(new MapScene(game, 0));
            case 1 -> game.go(new GlossaryScene(game, () -> new TitleScene(game)));
            case 2 -> game.go(new RealBuildScene(game));
            case 3 -> game.go(new LibraryScene(game, () -> new TitleScene(game)));
            default -> game.exit();
        }
    }

    public void select(int i) {
        cursor = Math.max(0, Math.min(ITEMS.length - 1, i));
    }
}
