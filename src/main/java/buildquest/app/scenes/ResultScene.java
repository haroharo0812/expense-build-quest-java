package buildquest.app.scenes;

import buildquest.app.engine.Game;
import buildquest.app.engine.PixelCanvas;
import buildquest.app.engine.PixelCanvas.FontSize;
import buildquest.app.engine.Scene;
import buildquest.app.engine.Sfx.Sound;
import buildquest.app.engine.Ui;
import buildquest.core.content.Models.Stage;
import buildquest.core.content.Models.Term;
import buildquest.core.content.StageCatalog;
import buildquest.core.facts.ProjectFacts;
import buildquest.core.game.GameProgress;

import java.awt.event.KeyEvent;
import java.util.List;

import static buildquest.core.pixel.Palette.*;

/** ステージの結果。得点を数え上げ、★と図鑑に増えた用語を見せる。 */
public final class ResultScene extends Scene {
    private final Stage stage;
    private final int score;
    private final int firstTry;
    private final int stars;
    private final boolean newRecord;

    public ResultScene(Game game, Stage stage, List<Integer> tries) {
        super(game);
        this.stage = stage;
        this.score = GameProgress.score(tries);
        this.firstTry = (int) tries.stream().filter(t -> t == 1).count();
        this.stars = GameProgress.stars(firstTry, stage.quiz().size());
        this.newRecord = score > game.progress.of(stage.no()).bestScore;
        game.progress.record(stage.no(), score, firstTry);
        game.save();
        game.sfx.play(Sound.CLEAR);
    }

    public int score() {
        return score;
    }

    @Override
    public void draw(PixelCanvas c) {
        c.clear(Navy);
        int[] conf = {Yellow, Pink, Sky, Green};
        for (int i = 0; i < 30; i++) {
            int y = (int) ((time * 30 + i * 41) % 230) - 10;
            c.fill((i * 73) % 384, y, 2, 2, conf[i % 4]);
        }
        Ui.hud(c, "STAGE " + stage.no() + "  " + stage.title(), "クリア!", Yellow);
        c.bigText("STAGE CLEAR", 192 - PixelCanvas.measure("STAGE CLEAR"), 22, Yellow, 2, Plum);
        c.window(40, 56, 304, 88, Black, Yellow);
        int shown = (int) (score * Math.min(1, time / 1.2));
        c.text("得点", 56, 66, Silver);
        c.text(String.format("%5d", shown), 140, 66, Yellow);
        if (newRecord && time > 1.3 && (int) (time * 3) % 2 == 0) c.label("NEW RECORD", 210, 66, Black, Pink);
        c.text("一発正解 " + firstTry + " / " + stage.quiz().size(), 56, 84, White);
        for (int i = 0; i < 3; i++) {
            if (time < 1.4 + i * 0.3) break;
            c.sprite("star", 210 + i * 26, 82, 3, false, i < stars ? null : "a5");
        }
        c.text("図鑑に追加:", 56, 108, Green, FontSize.SMALL);
        var terms = String.join(" / ", stage.terms().stream().map(Term::word).toList());
        var lines = PixelCanvas.wrap(terms, 270, FontSize.SMALL);
        for (int i = 0; i < lines.size() && i < 2; i++) c.text(lines.get(i), 64, 120 + i * 11, White, FontSize.SMALL);
        boolean last = stage.no() == StageCatalog.ALL.size();
        var msg = last
                ? "全ステージ制覇! 総得点 " + ProjectFacts.n0(game.progress.totalScore()) + "。ソースが動くまでの旅はこれでおしまいじゃ。"
                : "次は STAGE " + (stage.no() + 1) + "『" + StageCatalog.get(stage.no() + 1).title() + "』。Enter でマップへ。";
        Ui.dialog(c, StageCatalog.HAKASE, msg, 999, time);
    }

    @Override
    public void key(int code) {
        if (time < 0.5) return;
        if (code == KeyEvent.VK_ENTER || code == KeyEvent.VK_SPACE || code == KeyEvent.VK_Z || code == KeyEvent.VK_ESCAPE)
            game.go(new MapScene(game, Math.min(StageCatalog.ALL.size(), stage.no() + 1)));
    }

    @Override
    public void click(int x, int y, int button) {
        key(KeyEvent.VK_ENTER);
    }
}
