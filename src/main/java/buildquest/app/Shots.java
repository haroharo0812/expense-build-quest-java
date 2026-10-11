package buildquest.app;

import buildquest.app.engine.Game;
import buildquest.app.engine.PixelCanvas;
import buildquest.app.engine.Scene;
import buildquest.app.scenes.GlossaryScene;
import buildquest.app.scenes.LibraryScene;
import buildquest.app.scenes.MapScene;
import buildquest.app.scenes.QuizScene;
import buildquest.app.scenes.RealBuildScene;
import buildquest.app.scenes.ResultScene;
import buildquest.app.scenes.StageScene;
import buildquest.app.scenes.TitleScene;
import buildquest.core.content.StageCatalog;
import buildquest.core.facts.ProjectFacts;
import buildquest.core.facts.RealBuild;
import buildquest.core.game.GameProgress;
import buildquest.core.official.OfficialStore;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 画面を自動で描いて PNG に保存する (--shots &lt;フォルダ&gt;)。窓は開かない。
 * 全ステージの全コマ + タイトル・マップ・クイズ・結果・図鑑・本物のビルド・公式資料室。
 */
public final class Shots {
    private Shots() { }

    public static BufferedImage scaled(BufferedImage src, int scale) {
        var big = new BufferedImage(src.getWidth() * scale, src.getHeight() * scale, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < big.getHeight(); y++)
            for (int x = 0; x < big.getWidth(); x++) big.setRGB(x, y, src.getRGB(x / scale, y / scale));
        return big;
    }

    static void deleteTree(Path dir) throws IOException {
        if (!Files.isDirectory(dir)) return;
        try (var s = Files.walk(dir)) {
            for (var p : s.sorted(java.util.Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
        }
    }

    /** 戻り値は保存した枚数。realBuild が true なら、本物のビルドも実行して撮る。 */
    public static int run(Path dir, ProjectFacts facts, int scale, boolean realBuild) throws IOException {
        Files.createDirectories(dir);
        var progress = new GameProgress();
        progress.record(1, 450, 3);
        progress.record(2, 350, 2);
        progress.record(3, 300, 2);
        var game = new Game(facts, progress, null, true, OfficialStore.defaultDir());
        var canvas = new PixelCanvas();
        int[] n = {0};
        class Shooter {
            void shot(String name, Scene scene, double time) throws IOException {
                scene.time = time;
                game.go(scene, false);
                game.draw(canvas);
                ImageIO.write(scaled(canvas.buffer, scale), "png", dir.resolve(name + ".png").toFile());
                n[0]++;
            }
        }
        var s = new Shooter();
        s.shot("00_title", new TitleScene(game), 1.0);
        s.shot("01_map", new MapScene(game, 4), 0.5);

        for (var stage : StageCatalog.ALL) {
            for (int b = 0; b < stage.beats().size(); b++) {
                var sc = new StageScene(game, stage, b);
                sc.artTime = 4.5;
                sc.completeText();
                s.shot(String.format("s%d_%02d_%s", stage.no(), b + 1, stage.beats().get(b).scene()), sc, 4.5);
            }
        }

        var quiz = new QuizScene(game, StageCatalog.get(3));
        s.shot("90_quiz", quiz, 0.4);
        quiz.choose((quiz.correctShownIndex() + 1) % 3);
        s.shot("91_quiz_wrong", quiz, 0.6);
        quiz.choose(quiz.correctShownIndex());
        quiz.update(3);
        s.shot("92_quiz_correct", quiz, 1.0);
        s.shot("93_result", new ResultScene(game, StageCatalog.get(3), List.of(1, 1, 2)), 3.0);
        var glossary = new GlossaryScene(game, () -> new TitleScene(game));
        glossary.select(10);
        s.shot("94_glossary", glossary, 1.0);
        glossary.select(36);
        s.shot("95_glossary_locked", glossary, 1.0);

        var rb = new RealBuildScene(game);
        s.shot("96_realbuild", rb, 1.0);
        if (realBuild && rb.state() == RealBuildScene.State.READY) {
            var lines = new ArrayList<String>();
            var root = Path.of(facts.sourceRoot);
            // 撮影では、前回の出力を消して全部を翻訳し直すところを撮る (消すのは一時フォルダの target だけ)
            deleteTree(RealBuild.workDir().resolve("target"));
            var r = RealBuild.build(root, lines::add, null);
            rb.injectForShots(lines, r.ok() ? RealBuildScene.State.SUCCEEDED : RealBuildScene.State.FAILED, r.classFile(), r.millis());
            s.shot("97_realbuild_done", rb, 2.0);
            if (r.ok()) {
                rb.toggleBytecode();
                rb.moveCursor(10);
                s.shot("98_realbuild_bytecode", rb, 2.0);
            }
        }

        var lib = new LibraryScene(game, () -> new TitleScene(game));
        for (int p = 0; p < LibraryScene.PAGES.length; p++) {
            lib.page(p);
            if (p == 2) lib.cursor(4);
            s.shot(String.format("99_library_%d", p), lib, 1.0);
        }
        game.close();
        return n[0];
    }
}
