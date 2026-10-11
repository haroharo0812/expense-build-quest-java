package buildquest.app.scenes;

import buildquest.app.engine.Game;
import buildquest.app.engine.PixelCanvas;
import buildquest.app.engine.PixelCanvas.FontSize;
import buildquest.app.engine.Scene;
import buildquest.app.engine.Sfx.Sound;
import buildquest.app.engine.Ui;
import buildquest.core.content.Models.Term;
import buildquest.core.content.StageCatalog;

import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static buildquest.core.pixel.Palette.*;

/** 用語ずかん。クリアしたステージの用語だけ読める。 */
public final class GlossaryScene extends Scene {
    public static final int ROWS = 11;
    private final Supplier<Scene> back;
    private final List<Term> terms = new ArrayList<>();
    private int cursor;
    private int top;

    public GlossaryScene(Game game, Supplier<Scene> back) {
        super(game);
        this.back = back;
        for (var s : StageCatalog.ALL) terms.addAll(s.terms());
    }

    private boolean open(Term t) {
        return game.progress.of(t.stage()).cleared;
    }

    public int count() {
        return terms.size();
    }

    @Override
    public void draw(PixelCanvas c) {
        c.clear(Navy);
        int opened = (int) terms.stream().filter(this::open).count();
        Ui.hud(c, "用語ずかん", opened + " / " + terms.size() + " 語", Green);
        c.window(4, 18, 168, 196, Black, Silver);
        for (int i = 0; i < ROWS && top + i < terms.size(); i++) {
            var t = terms.get(top + i);
            int y = 26 + i * 16;
            boolean sel = top + i == cursor;
            if (sel) c.fill(8, y - 2, 156, 14, Plum);
            var st = StageCatalog.get(t.stage());
            c.fill(12, y + 2, 5, 5, Ui.phaseColor(st.phase()));
            c.text(open(t) ? PixelCanvas.ellipsis(t.word(), 140, FontSize.NORMAL) : "？？？？", 22, y, open(t) ? (sel ? Yellow : White) : Slate);
        }
        int total = Math.max(1, terms.size() - ROWS);
        c.fill(166, 24, 2, 184, Slate);
        c.fill(165, 24 + (int) (170 * (top / (double) total)), 4, 14, Silver);

        var cur = terms.get(cursor);
        var stage = StageCatalog.get(cur.stage());
        c.window(176, 18, 204, 196, Navy, Ui.phaseColor(stage.phase()));
        c.label("STAGE " + stage.no() + " " + stage.title(), 186, 26, Black, Ui.phaseColor(stage.phase()));
        if (open(cur)) {
            var wl = PixelCanvas.wrap(cur.word(), 184);
            for (int i = 0; i < wl.size(); i++) c.text(wl.get(i), 186, 44 + i * 14, Yellow);
            var dl = PixelCanvas.wrap(cur.description(), 184);
            for (int i = 0; i < dl.size() && i < 9; i++) c.text(dl.get(i), 186, 52 + wl.size() * 14 + i * 15, White);
        } else {
            c.sprite("lock", 268, 80, 3);
            c.textCenter("この用語は", 278, 124, Silver);
            c.textCenter("STAGE " + stage.no() + " をクリアすると", 278, 140, Silver);
            c.textCenter("読めるようになる", 278, 156, Silver);
        }
        c.text("↑↓ 選ぶ  Esc もどる", 186, 198, Slate, FontSize.SMALL);
    }

    public void select(int index) {
        cursor = Math.max(0, Math.min(terms.size() - 1, index));
        if (cursor < top) top = cursor;
        if (cursor >= top + ROWS) top = cursor - ROWS + 1;
    }

    @Override
    public void key(int code) {
        switch (code) {
            case KeyEvent.VK_UP -> {
                select(cursor - 1);
                game.sfx.play(Sound.SELECT);
            }
            case KeyEvent.VK_DOWN -> {
                select(cursor + 1);
                game.sfx.play(Sound.SELECT);
            }
            case KeyEvent.VK_PAGE_UP -> select(cursor - ROWS);
            case KeyEvent.VK_PAGE_DOWN -> select(cursor + ROWS);
            case KeyEvent.VK_ESCAPE, KeyEvent.VK_BACK_SPACE, KeyEvent.VK_G -> game.go(back.get());
            default -> { }
        }
    }

    @Override
    public void click(int x, int y, int button) {
        if (button == RIGHT) {
            game.go(back.get());
            return;
        }
        if (x < 172 && y >= 24) {
            int row = (y - 24) / 16;
            if (row < ROWS) select(top + row);
        }
    }
}
