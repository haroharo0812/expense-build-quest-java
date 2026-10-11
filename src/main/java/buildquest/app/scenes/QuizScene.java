package buildquest.app.scenes;

import buildquest.app.engine.Game;
import buildquest.app.engine.PixelCanvas;
import buildquest.app.engine.PixelCanvas.FontSize;
import buildquest.app.engine.Scene;
import buildquest.app.engine.Sfx.Sound;
import buildquest.app.engine.Ui;
import buildquest.core.content.Models.QuizQuestion;
import buildquest.core.content.Models.Stage;
import buildquest.core.content.StageCatalog;

import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static buildquest.core.pixel.Palette.*;

/** ステージ終わりのクイズ。まちがえたら選び直せる (一発正解ほど高得点)。 */
public final class QuizScene extends Scene {
    private final Stage stage;
    private final List<Integer> tries = new ArrayList<>();
    private int q;
    private int[] order = new int[0];
    private final Set<Integer> wrong = new HashSet<>();
    private int cursor;
    private int triesNow;
    private boolean answered;
    private double feedbackTime;

    public QuizScene(Game game, Stage stage) {
        super(game);
        this.stage = stage;
        shuffle();
    }

    public int questionIndex() {
        return q;
    }

    public boolean answered() {
        return answered;
    }

    public List<Integer> tries() {
        return tries;
    }

    private QuizQuestion question() {
        return stage.quiz().get(q);
    }

    /** 選択肢の並びを問題ごとに入れ替える (正解がいつも 1 番にならないように)。 */
    private void shuffle() {
        var rnd = new Random(stage.no() * 97L + q * 13L + (game.headless ? 0 : System.nanoTime()));
        int n = question().choices().size();
        var list = new ArrayList<Integer>();
        for (int i = 0; i < n; i++) list.add(i);
        java.util.Collections.shuffle(list, rnd);
        order = list.stream().mapToInt(Integer::intValue).toArray();
        wrong.clear();
        cursor = 0;
        triesNow = 0;
        answered = false;
    }

    /** 画面上の shown 番目の選択肢を選ぶ。 */
    public void choose(int shown) {
        if (answered || wrong.contains(shown) || shown < 0 || shown >= order.length) return;
        triesNow++;
        feedbackTime = 0;
        if (order[shown] == question().answer()) {
            answered = true;
            tries.add(triesNow);
            game.sfx.play(Sound.CORRECT);
        } else {
            wrong.add(shown);
            game.sfx.play(Sound.WRONG);
        }
    }

    /** 正解の選択肢が画面の何番目にあるか (自動撮影・テスト用)。 */
    public int correctShownIndex() {
        for (int i = 0; i < order.length; i++) if (order[i] == question().answer()) return i;
        return -1;
    }

    public void nextQuestion() {
        if (!answered) return;
        if (q + 1 >= stage.quiz().size()) {
            game.go(new ResultScene(game, stage, tries));
            return;
        }
        q++;
        shuffle();
        game.sfx.play(Sound.BLIP);
    }

    @Override
    public void update(double dt) {
        super.update(dt);
        feedbackTime += dt;
    }

    @Override
    public void draw(PixelCanvas c) {
        c.clear(Navy);
        c.dither(0, 14, PixelCanvas.W, 136, Plum, 1);
        Ui.hud(c, "STAGE " + stage.no() + "  クイズ", (q + 1) + " / " + stage.quiz().size() + " 問", Yellow);
        c.sprite("hakase", 8, 22 + (int) (Math.sin(time * 2) * 1.5), 2);
        c.window(40, 20, 340, 40, Black, Yellow);
        var ql = PixelCanvas.wrap(question().question(), 320);
        for (int i = 0; i < ql.size() && i < 2; i++) c.text(ql.get(i), 50, 28 + i * 14, White);
        for (int i = 0; i < order.length; i++) {
            int y = 68 + i * 24;
            var choice = question().choices().get(order[i]);
            boolean isWrong = wrong.contains(i);
            boolean isRight = answered && order[i] == question().answer();
            int frame = isRight ? Green : isWrong ? Red : i == cursor ? Yellow : Silver;
            c.window(40, y, 340, 20, isRight ? Forest : isWrong ? Black : Navy, frame);
            c.text((i + 1) + ".", 50, y + 4, frame);
            c.text(PixelCanvas.ellipsis(choice, 300, FontSize.NORMAL), 68, y + 4, isWrong ? Slate : White);
            if (isWrong) c.line(66, y + 10, 68 + PixelCanvas.measure(choice), y + 10, Red);
            if (!answered && i == cursor) Ui.pointer(c, 30, y + 6, time);
            if (isRight) c.sprite("star", 364, y + 6, 1);
        }
        if (answered) {
            var head = triesNow == 1 ? "せいかい!  " : "せいかい  ";
            Ui.dialog(c, StageCatalog.HAKASE, head + question().explanation(), (int) (feedbackTime * 60), time, true, Green);
        } else if (!wrong.isEmpty())
            Ui.dialog(c, StageCatalog.HAKASE, "ざんねん… もう一度えらんでみよう。", 99, time, false, Red);
        else
            Ui.dialog(c, StageCatalog.HAKASE, "↑↓ で選んで Enter。数字キー 1〜3 でも答えられるぞ。", 99, time, false, White);
    }

    @Override
    public void key(int code) {
        if (answered) {
            if (code == KeyEvent.VK_ENTER || code == KeyEvent.VK_SPACE || code == KeyEvent.VK_Z || code == KeyEvent.VK_RIGHT) nextQuestion();
            else if (code == KeyEvent.VK_ESCAPE) game.go(new MapScene(game, stage.no()));
            return;
        }
        switch (code) {
            case KeyEvent.VK_UP -> {
                cursor = (cursor + order.length - 1) % order.length;
                game.sfx.play(Sound.SELECT);
            }
            case KeyEvent.VK_DOWN -> {
                cursor = (cursor + 1) % order.length;
                game.sfx.play(Sound.SELECT);
            }
            case KeyEvent.VK_ENTER, KeyEvent.VK_SPACE, KeyEvent.VK_Z -> choose(cursor);
            case KeyEvent.VK_1, KeyEvent.VK_NUMPAD1 -> choose(0);
            case KeyEvent.VK_2, KeyEvent.VK_NUMPAD2 -> choose(1);
            case KeyEvent.VK_3, KeyEvent.VK_NUMPAD3 -> choose(2);
            case KeyEvent.VK_ESCAPE -> game.go(new MapScene(game, stage.no()));
            default -> { }
        }
    }

    @Override
    public void click(int x, int y, int button) {
        if (answered) {
            nextQuestion();
            return;
        }
        for (int i = 0; i < order.length; i++) {
            int cy = 68 + i * 24;
            if (x >= 40 && x < 380 && y >= cy && y < cy + 20) {
                cursor = i;
                choose(i);
                return;
            }
        }
    }
}
