package buildquest.core;

import buildquest.TestSupport;
import buildquest.app.art.StageArt;
import buildquest.app.engine.PixelCanvas;
import buildquest.app.engine.PixelCanvas.FontSize;
import buildquest.app.engine.Ui;
import buildquest.app.scenes.MapScene;
import buildquest.core.content.Models.Term;
import buildquest.core.content.StageCatalog;
import buildquest.core.facts.ProjectFacts;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** 台本 (ステージ・コマ・クイズ・用語) の整合。 */
class ContentTest {

    /** 測った値の代わり (桁の多い値で、はみ出しを厳しめに確かめる)。 */
    static Map<String, String> measured() {
        var m = new LinkedHashMap<String, String>();
        m.put("pbkdf2ms", "12,345");
        m.put("loaded", "12,345");
        m.put("jitms", "123,456");
        return m;
    }

    @Test
    void eightStagesInOrder() {
        assertEquals(8, StageCatalog.ALL.size());
        for (int i = 0; i < 8; i++) assertEquals(i + 1, StageCatalog.ALL.get(i).no());
        assertEquals(MapScene.NODES.length, StageCatalog.ALL.size());
    }

    @Test
    void beatCountIsAboutSixty() {
        int beats = StageCatalog.ALL.stream().mapToInt(s -> s.beats().size()).sum();
        assertTrue(beats >= 50 && beats <= 65, "コマ数 " + beats);
    }

    @Test
    void everySceneHasAPainterAndEveryPainterIsUsed() {
        var used = new HashSet<String>();
        for (var s : StageCatalog.ALL)
            for (var b : s.beats()) {
                assertTrue(StageArt.has(b.scene()), "絵が無い場面: " + b.scene());
                assertTrue(b.scene().startsWith("s" + s.no() + "_"), "ステージ番号と場面名が合わない: " + b.scene());
                used.add(b.scene());
            }
        assertEquals(StageArt.sceneNames(), used, "使われていない絵がある");
    }

    @Test
    void speakersAreKnown() {
        Set<String> known = Set.of(StageCatalog.HAKASE, StageCatalog.MAVEN, StageCatalog.JAVAC, StageCatalog.JVM,
                StageCatalog.JIT, StageCatalog.SQLSERVER);
        for (var s : StageCatalog.ALL)
            for (var b : s.beats()) assertTrue(known.contains(b.speaker()), b.speaker());
    }

    private static void allLinesFit(ProjectFacts f) {
        for (var s : StageCatalog.ALL)
            for (var b : s.beats()) {
                var text = f.fill(b.text(), measured());
                assertFalse(text.matches("(?s).*\\{[a-z0-9.]+}.*"), "差し込みが残っている: " + text);
                var lines = PixelCanvas.wrap(text, Ui.DIALOG_TEXT_WIDTH);
                assertTrue(lines.size() <= Ui.DIALOG_MAX_LINES, "会話窓に収まらない (" + lines.size() + " 行): " + text);
            }
    }

    @Test
    void dialogFitsThreeLinesWithLiveFacts() {
        allLinesFit(TestSupport.liveFacts());
    }

    @Test
    void dialogFitsThreeLinesWithSnapshot() {
        allLinesFit(TestSupport.snapshotFacts());
    }

    @Test
    void placeholdersUsedInScriptExist() {
        var keys = TestSupport.snapshotFacts().placeholders().keySet();
        var m = java.util.regex.Pattern.compile("\\{([a-z0-9.]+)}");
        for (var s : StageCatalog.ALL)
            for (var b : s.beats()) {
                var mm = m.matcher(b.text());
                while (mm.find())
                    assertTrue(keys.contains(mm.group(1)) || measured().containsKey(mm.group(1)), "未定義の差し込み {" + mm.group(1) + "}");
            }
    }

    @Test
    void quizHasThreeQuestionsWithValidAnswers() {
        for (var s : StageCatalog.ALL) {
            assertEquals(3, s.quiz().size(), "STAGE " + s.no());
            for (var q : s.quiz()) {
                assertEquals(3, q.choices().size());
                assertTrue(q.answer() >= 0 && q.answer() < 3);
                assertEquals(3, new HashSet<>(q.choices()).size(), "選択肢が重複: " + q.question());
            }
        }
    }

    @Test
    void quizTextsFitTheirBoxes() {
        for (var s : StageCatalog.ALL)
            for (var q : s.quiz()) {
                assertTrue(PixelCanvas.wrap(q.question(), 320).size() <= 2, "問題が 2 行を超える: " + q.question());
                for (var c : q.choices()) assertTrue(PixelCanvas.measure(c) <= 300, "選択肢が長い: " + c);
                var answer = "せいかい!  " + q.explanation();
                assertTrue(PixelCanvas.wrap(answer, Ui.DIALOG_TEXT_WIDTH).size() <= 3, "解説が 3 行を超える: " + q.explanation());
            }
    }

    @Test
    void termsAreUniqueAndFitTheGlossary() {
        var words = new HashSet<String>();
        int n = 0;
        for (var s : StageCatalog.ALL) {
            assertTrue(s.terms().size() >= 4, "STAGE " + s.no() + " の用語が少ない");
            for (Term t : s.terms()) {
                n++;
                assertEquals(s.no(), t.stage());
                assertTrue(words.add(t.word()), "用語が重複: " + t.word());
                var wl = PixelCanvas.wrap(t.word(), 184);
                var dl = PixelCanvas.wrap(t.description(), 184);
                assertTrue(wl.size() <= 2 && dl.size() + wl.size() <= 10, "ずかんに収まらない: " + t.word());
            }
        }
        assertTrue(n >= 40, "用語数 " + n);
    }

    @Test
    void stageTitlesAndGoalsFitTheMapWindow() {
        for (var s : StageCatalog.ALL) {
            assertTrue(PixelCanvas.measure(s.goal()) <= 350, "目標が長い: " + s.goal());
            assertTrue(PixelCanvas.measure("STAGE 8  " + s.title()) <= 300, s.title());
        }
    }

    @Test
    void resultTermLineFits() {
        for (var s : StageCatalog.ALL) {
            var terms = String.join(" / ", s.terms().stream().map(Term::word).toList());
            assertTrue(PixelCanvas.wrap(terms, 270, FontSize.SMALL).size() <= 2, "結果画面の用語が 2 行を超える: STAGE " + s.no());
        }
    }
}
