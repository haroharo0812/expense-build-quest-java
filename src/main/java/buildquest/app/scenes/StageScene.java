package buildquest.app.scenes;

import buildquest.app.art.StageArt;
import buildquest.app.engine.Game;
import buildquest.app.engine.PixelCanvas;
import buildquest.app.engine.Scene;
import buildquest.app.engine.Sfx.Sound;
import buildquest.app.engine.Ui;
import buildquest.core.content.Models.Beat;
import buildquest.core.content.Models.Stage;

import java.awt.event.KeyEvent;

import static buildquest.core.pixel.Palette.*;

/**
 * ステージ本編。上でアニメーション、下の会話窓で台詞を 1 文字ずつ出す。
 * 同じ場面が続くコマでは、アニメーションの時間を引き継いで途切れないようにする。
 */
public final class StageScene extends Scene {
    private final Stage stage;
    private int beatIndex;
    /** 場面 (scene 名) が始まってからの秒数。アニメーションはこれで描く。 */
    public double artTime;
    /** 台詞を出し始めてからの秒数。 */
    public double textTime;
    private boolean auto;
    private double autoWait;

    public StageScene(Game game, Stage stage, int beat) {
        super(game);
        this.stage = stage;
        this.beatIndex = Math.max(0, Math.min(stage.beats().size() - 1, beat));
        // ステージ 5 の「いまの JVM」の値は、ステージに入った時に測り直す
        game.refreshJvmStats();
    }

    public Stage stage() {
        return stage;
    }

    public int beatIndex() {
        return beatIndex;
    }

    public boolean auto() {
        return auto;
    }

    public Beat beat() {
        return stage.beats().get(beatIndex);
    }

    public String currentText() {
        return game.facts.fill(beat().text(), game.measured);
    }

    public int typed() {
        return (int) (textTime * game.progress.textSpeed);
    }

    public boolean textDone() {
        return typed() >= currentText().length();
    }

    public void completeText() {
        textTime = currentText().length() / (double) game.progress.textSpeed + 0.01;
    }

    public StageArt.Ctx ctx() {
        return new StageArt.Ctx(game.facts, game.demoSalt, game.demoKey, game.measured, game.official, game.javacResult);
    }

    @Override
    public void update(double dt) {
        super.update(dt);
        artTime += dt;
        int before = typed();
        textTime += dt;
        if (typed() != before && typed() < currentText().length() && typed() % 4 == 0) game.sfx.play(Sound.BLIP);
        if (auto && textDone()) {
            autoWait += dt;
            if (autoWait > 2.6) next();
        }
    }

    @Override
    public void draw(PixelCanvas c) {
        c.clear(Black);
        StageArt.draw(beat().scene(), c, artTime, ctx());
        var right = (auto ? "AUTO  " : "") + (beatIndex + 1) + "/" + stage.beats().size();
        Ui.hud(c, "STAGE " + stage.no() + "  " + stage.title(), right, Ui.phaseColor(stage.phase()));
        int barW = 60;
        int bx = PixelCanvas.W - 8 - PixelCanvas.measure(right) - barW;
        c.bar(bx, 5, barW, 3, (beatIndex + 1) / (double) stage.beats().size(), Ui.phaseColor(stage.phase()), Slate);
        Ui.dialog(c, beat().speaker(), currentText(), typed(), time);
    }

    public void next() {
        autoWait = 0;
        if (!textDone()) {
            completeText();
            return;
        }
        if (beatIndex + 1 >= stage.beats().size()) {
            game.sfx.play(Sound.CONFIRM);
            game.go(new QuizScene(game, stage));
            return;
        }
        game.sfx.play(Sound.BLIP);
        goTo(beatIndex + 1);
    }

    public void prev() {
        if (beatIndex == 0) return;
        game.sfx.play(Sound.SELECT);
        goTo(beatIndex - 1);
    }

    private void goTo(int index) {
        boolean same = stage.beats().get(index).scene().equals(beat().scene());
        beatIndex = index;
        textTime = 0;
        autoWait = 0;
        if (!same) artTime = 0;
    }

    @Override
    public void key(int code) {
        switch (code) {
            case KeyEvent.VK_ENTER, KeyEvent.VK_SPACE, KeyEvent.VK_Z, KeyEvent.VK_RIGHT -> next();
            case KeyEvent.VK_LEFT, KeyEvent.VK_BACK_SPACE -> prev();
            case KeyEvent.VK_A -> {
                auto = !auto;
                autoWait = 0;
                game.sfx.play(Sound.SELECT);
            }
            case KeyEvent.VK_ESCAPE -> game.go(new MapScene(game, stage.no()));
            default -> { }
        }
    }

    @Override
    public void click(int x, int y, int button) {
        if (button == RIGHT) prev();
        else next();
    }
}
