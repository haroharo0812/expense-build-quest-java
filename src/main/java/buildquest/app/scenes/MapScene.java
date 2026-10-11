package buildquest.app.scenes;

import buildquest.app.engine.Game;
import buildquest.app.engine.PixelCanvas;
import buildquest.app.engine.PixelCanvas.FontSize;
import buildquest.app.engine.Scene;
import buildquest.app.engine.Sfx.Sound;
import buildquest.app.engine.Ui;
import buildquest.core.content.StageCatalog;
import buildquest.core.facts.ProjectFacts;
import buildquest.core.game.GameProgress;

import java.awt.event.KeyEvent;

import static buildquest.core.pixel.Palette.*;

/** ステージを選ぶワールドマップ。ソースの森 → 工場 → 動作の町 へと道が続く。 */
public final class MapScene extends Scene {
    public static final int[][] NODES = {{36, 118}, {84, 84}, {132, 114}, {180, 80}, {226, 112}, {268, 78}, {312, 108}, {352, 66}};

    private int selected;
    private int from;
    private double walk = 1;

    /** select は 1 始まりのステージ番号。0 なら、まだクリアしていない最初のステージ。 */
    public MapScene(Game game, int select) {
        super(game);
        int firstOpen = 8;
        for (var s : StageCatalog.ALL)
            if (!game.progress.of(s.no()).cleared) {
                firstOpen = s.no();
                break;
            }
        selected = Math.max(0, Math.min(NODES.length - 1, (select <= 0 ? firstOpen : select) - 1));
        from = selected;
    }

    public int selectedStage() {
        return selected + 1;
    }

    @Override
    public void update(double dt) {
        super.update(dt);
        walk = Math.min(1, walk + dt * 3.5);
    }

    @Override
    public void draw(PixelCanvas c) {
        var p = game.progress;
        c.clear(Navy);
        c.fill(0, 14, 62, 136, Forest);
        c.fill(62, 14, 152, 136, Brown);
        c.dither(62, 14, 152, 136, Slate, 2);
        c.fill(214, 14, 170, 136, Navy);
        c.dither(214, 14, 170, 136, Sky, 1);
        for (int[] tr : new int[][] {{4, 24}, {22, 40}, {6, 70}, {40, 30}}) c.sprite("tree", tr[0], tr[1], 1);
        c.sprite("gear", 110, 30, 2, (int) (time * 3) % 2 == 0, "56");
        c.sprite("gear", 150, 120, 2, (int) (time * 3) % 2 == 1, "59");
        c.sprite("jar", 196, 26, 1);
        c.sprite("house", 236, 24, 1);
        c.sprite("db", 300, 20, 1);
        c.sprite("bank", 356, 116, 1);
        c.text("ソース生成", 4, 136, Green, FontSize.SMALL);
        c.text("ビルド", 120, 136, Orange, FontSize.SMALL);
        c.text("動作", 300, 136, Sky, FontSize.SMALL);

        for (int i = 0; i + 1 < NODES.length; i++)
            c.line(NODES[i][0], NODES[i][1], NODES[i + 1][0], NODES[i + 1][1], Peach, 3, (int) (time * 6));

        for (var s : StageCatalog.ALL) {
            int x = NODES[s.no() - 1][0], y = NODES[s.no() - 1][1];
            var rec = p.of(s.no());
            if (!p.isUnlocked(s.no())) {
                c.circle(x, y, 7, Slate, true);
                c.sprite("lock", x - 4, y - 5, 1, false, "a6965");
                continue;
            }
            c.circle(x, y, 8, Black, true);
            c.circle(x, y, 7, rec.cleared ? Yellow : Ui.phaseColor(s.phase()), true);
            c.textCenter(Integer.toString(s.no()), x + 1, y - 5, Black);
            if (rec.cleared) Ui.stars(c, x - 13, y + 10, GameProgress.stars(rec.bestCorrect, s.quiz().size()), 3);
        }

        var a = NODES[from];
        var b = NODES[selected];
        int hx = a[0] + (int) ((b[0] - a[0]) * walk);
        int hy = a[1] + (int) ((b[1] - a[1]) * walk);
        c.sprite(walk < 1 && (int) (time * 8) % 2 == 0 ? "hero2" : "hero", hx - 10, hy - 34 + (int) (Math.sin(time * 4) * 1.5), 2, b[0] < a[0], null);

        var st = StageCatalog.get(selectedStage());
        var r = p.of(selectedStage());
        Ui.hud(c, "ワールドマップ", "総得点 " + ProjectFacts.n0(p.totalScore()) + "  クリア " + p.clearedCount() + "/" + StageCatalog.ALL.size(), Yellow);
        c.window(4, 150, 376, 64, Navy, Ui.phaseColor(st.phase()));
        c.label(st.phase().label, 14, 157, Black, Ui.phaseColor(st.phase()));
        c.text("STAGE " + st.no() + "  " + st.title(), 66, 156, Yellow);
        c.text(PixelCanvas.ellipsis(st.goal(), 350, FontSize.NORMAL), 14, 174, White);
        if (!p.isUnlocked(st.no())) c.text("前のステージをクリアすると進めます", 14, 194, Slate, FontSize.SMALL);
        else {
            c.text(r.cleared ? "最高点 " + r.bestScore : "Enter で出発", 14, 194, r.cleared ? Green : Silver, FontSize.SMALL);
            if (r.cleared) Ui.stars(c, 90, 194, GameProgress.stars(r.bestCorrect, st.quiz().size()), 3);
            c.text(st.beats().size() + " コマ ＋ クイズ " + st.quiz().size() + " 問", 200, 194, Silver, FontSize.SMALL);
        }
        c.text("G:ずかん O:資料室", 92, 2, Slate, FontSize.SMALL);
    }

    private void move(int delta) {
        int next = Math.max(0, Math.min(NODES.length - 1, selected + delta));
        if (next == selected) return;
        from = selected;
        selected = next;
        walk = 0;
        game.sfx.play(Sound.SELECT);
    }

    public void enter() {
        if (!game.progress.isUnlocked(selectedStage())) {
            game.sfx.play(Sound.WRONG);
            return;
        }
        game.sfx.play(Sound.CONFIRM);
        game.go(new StageScene(game, StageCatalog.get(selectedStage()), 0));
    }

    @Override
    public void key(int code) {
        switch (code) {
            case KeyEvent.VK_RIGHT, KeyEvent.VK_DOWN -> move(1);
            case KeyEvent.VK_LEFT, KeyEvent.VK_UP -> move(-1);
            case KeyEvent.VK_ENTER, KeyEvent.VK_SPACE, KeyEvent.VK_Z -> enter();
            case KeyEvent.VK_G -> game.go(new GlossaryScene(game, () -> new MapScene(game, selectedStage())));
            case KeyEvent.VK_O -> game.go(new LibraryScene(game, () -> new MapScene(game, selectedStage())));
            case KeyEvent.VK_ESCAPE -> game.go(new TitleScene(game));
            default -> { }
        }
    }

    @Override
    public void click(int x, int y, int button) {
        for (int i = 0; i < NODES.length; i++) {
            if (Math.abs(NODES[i][0] - x) <= 10 && Math.abs(NODES[i][1] - y) <= 10) {
                if (i == selected) enter();
                else {
                    from = selected;
                    selected = i;
                    walk = 0;
                    game.sfx.play(Sound.SELECT);
                }
                return;
            }
        }
        if (y >= 150) enter();
    }
}
