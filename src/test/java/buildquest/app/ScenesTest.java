package buildquest.app;

import buildquest.TestSupport;
import buildquest.app.engine.PixelCanvas;
import buildquest.app.scenes.GlossaryScene;
import buildquest.app.scenes.LibraryScene;
import buildquest.app.scenes.MapScene;
import buildquest.app.scenes.QuizScene;
import buildquest.app.scenes.RealBuildScene;
import buildquest.app.scenes.ResultScene;
import buildquest.app.scenes.StageScene;
import buildquest.app.scenes.TitleScene;
import buildquest.core.content.StageCatalog;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.event.KeyEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** 画面遷移とクイズの流れ。 */
class ScenesTest {

    @Test
    void titleMenuLeadsToEachScreen() {
        var game = TestSupport.game();
        assertInstanceOf(TitleScene.class, game.current);
        var title = (TitleScene) game.current;
        title.choose();
        assertInstanceOf(MapScene.class, game.current);
        for (int i = 1; i <= 3; i++) {
            var t = new TitleScene(game);
            game.go(t, false);
            t.select(i);
            t.choose();
        }
        assertInstanceOf(LibraryScene.class, game.current);
        var t = new TitleScene(game);
        game.go(t, false);
        t.select(2);
        t.choose();
        assertInstanceOf(RealBuildScene.class, game.current);
    }

    @Test
    void lockedStagesCannotBeEntered() {
        var game = TestSupport.game();
        var map = new MapScene(game, 3);
        game.go(map, false);
        assertEquals(3, map.selectedStage());
        map.enter();
        assertSame(map, game.current, "STAGE 3 はまだ選べない");
        var first = new MapScene(game, 0);
        assertEquals(1, first.selectedStage());
        game.go(first, false);
        first.enter();
        assertInstanceOf(StageScene.class, game.current);
    }

    @Test
    void stageAdvancesBeatByBeatAndKeepsAnimationTimeOnTheSameScene() {
        var game = TestSupport.game();
        var stage = StageCatalog.get(3);
        var sc = new StageScene(game, stage, 0);
        game.go(sc, false);
        sc.update(1.0);
        double art = sc.artTime;
        sc.next();
        assertEquals(0, sc.beatIndex(), "1 回目の Enter は全文を出すだけ");
        sc.next();
        assertEquals(1, sc.beatIndex());
        assertEquals(art, sc.artTime, 1e-9, "同じ場面 (s3_lexer) なら絵の時間を引き継ぐ");
        sc.completeText();
        sc.next();
        assertEquals(2, sc.beatIndex());
        assertEquals(0, sc.artTime, 1e-9, "場面が変わったら 0 から");
        sc.prev();
        assertEquals(1, sc.beatIndex());
        sc.key(KeyEvent.VK_ESCAPE);
        assertInstanceOf(MapScene.class, game.current);
    }

    @Test
    void autoModeAdvances() {
        var game = TestSupport.game();
        var sc = new StageScene(game, StageCatalog.get(1), 0);
        game.go(sc, false);
        sc.key(KeyEvent.VK_A);
        assertTrue(sc.auto());
        for (int i = 0; i < 200 && sc.beatIndex() == 0; i++) sc.update(0.1);
        assertEquals(1, sc.beatIndex());
    }

    @Test
    void finishingAStageGoesThroughQuizAndResult() {
        var game = TestSupport.game();
        var stage = StageCatalog.get(1);
        var sc = new StageScene(game, stage, stage.beats().size() - 1);
        game.go(sc, false);
        sc.completeText();
        sc.next();
        var quiz = assertInstanceOf(QuizScene.class, game.current);
        for (int q = 0; q < 3; q++) {
            if (q == 1) quiz.choose((quiz.correctShownIndex() + 1) % 3);
            quiz.choose(quiz.correctShownIndex());
            assertTrue(quiz.answered());
            quiz.nextQuestion();
        }
        var result = assertInstanceOf(ResultScene.class, game.current);
        assertEquals(150 + 50 + 150, result.score());
        assertTrue(game.progress.of(1).cleared);
        assertTrue(game.progress.isUnlocked(2));
        result.time = 1;
        result.key(KeyEvent.VK_ENTER);
        var map = assertInstanceOf(MapScene.class, game.current);
        assertEquals(2, map.selectedStage());
    }

    @Test
    void wrongAnswerCannotBeChosenTwice() {
        var game = TestSupport.game();
        var quiz = new QuizScene(game, StageCatalog.get(2));
        int wrong = (quiz.correctShownIndex() + 1) % 3;
        quiz.choose(wrong);
        quiz.choose(wrong);
        quiz.choose(quiz.correctShownIndex());
        assertEquals(java.util.List.of(2), quiz.tries());
    }

    @Test
    void glossaryOpensOnlyClearedTerms() {
        var game = TestSupport.game();
        var g = new GlossaryScene(game, () -> new TitleScene(game));
        assertTrue(g.count() >= 40);
        game.go(g, false);
        g.select(1000);
        var c = new PixelCanvas();
        game.draw(c);
        g.key(KeyEvent.VK_ESCAPE);
        assertInstanceOf(TitleScene.class, game.current);
    }

    @Test
    void libraryPagesAndInstructionOrder() {
        var game = TestSupport.game();
        var lib = new LibraryScene(game, () -> new MapScene(game, 0));
        game.go(lib, false);
        var c = new PixelCanvas();
        for (int p = 0; p < LibraryScene.PAGES.length; p++) {
            lib.page(p);
            lib.draw(c);
        }
        var order = lib.instructionOrder();
        assertEquals(202, order.size());
        assertTrue(lib.usedCount() >= 10, "題材のバイトコードに出てくる命令が先頭に並ぶ");
        assertTrue(order.subList(0, lib.usedCount()).contains("invokedynamic"));
        lib.key(KeyEvent.VK_RIGHT);
        assertEquals(0, lib.page(), "最後のページの次は最初");
        lib.key(KeyEvent.VK_ESCAPE);
        assertInstanceOf(MapScene.class, game.current);
    }

    @Test
    void realBuildSceneWithoutSubjectIsUnavailable() {
        var snap = TestSupport.snapshotFacts();
        var game = TestSupport.game(snap);
        var rb = new RealBuildScene(game);
        if (TestSupport.subjectRoot() == null) assertEquals(RealBuildScene.State.UNAVAILABLE, rb.state());
        else assertEquals(RealBuildScene.State.READY, rb.state());
    }

    @Test
    void stageFiveRefreshesLiveJvmNumbers() {
        var game = TestSupport.game();
        game.measured.remove("loaded");
        new StageScene(game, StageCatalog.get(5), 5);
        assertTrue(game.measured.get("loaded").matches("[\\d,]+"), game.measured.toString());
        assertNotNull(game.measured.get("jitms"));
    }

    @Test
    void shotsWriteEveryScreen(@TempDir Path dir) throws Exception {
        int n = Shots.run(dir, TestSupport.snapshotFacts(), 1, false);
        int beats = StageCatalog.ALL.stream().mapToInt(s -> s.beats().size()).sum();
        assertEquals(2 + beats + 7 + LibraryScene.PAGES.length, n);
        try (Stream<Path> s = Files.list(dir)) {
            assertEquals(n, s.filter(p -> p.toString().endsWith(".png")).count());
        }
    }
}
