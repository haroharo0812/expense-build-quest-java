package buildquest.app;

import buildquest.TestSupport;
import buildquest.app.art.StageArt;
import buildquest.app.engine.PixelCanvas;
import buildquest.app.scenes.StageScene;
import buildquest.core.content.StageCatalog;
import buildquest.core.official.OfficialStore;
import buildquest.core.pixel.Palette;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** 全場面を複数の時刻で描き、例外が出ず、会話窓 (y ≥ 146) へはみ出さないこと。 */
class ArtTest {

    static final double[] TIMES = {0, 0.4, 1.3, 2.7, 4.5, 9.0, 31.7};

    static Stream<String> scenes() {
        return StageArt.sceneNames().stream();
    }

    static StageArt.Ctx ctx(buildquest.core.facts.ProjectFacts f) {
        var salt = new byte[16];
        var key = new byte[32];
        for (int i = 0; i < 32; i++) key[i] = (byte) (i * 9);
        return new StageArt.Ctx(f, salt, key, Map.of("pbkdf2ms", "123", "loaded", "4,567", "jitms", "890", "jit", "HotSpot"),
                OfficialStore.bundled(), null);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("scenes")
    void sceneDrawsWithoutTouchingTheDialog(String scene) {
        var c = new PixelCanvas();
        for (var f : new buildquest.core.facts.ProjectFacts[] {TestSupport.liveFacts(), TestSupport.snapshotFacts()}) {
            for (double t : TIMES) {
                c.clear(Palette.Black);
                c.fill(0, StageArt.BOTTOM, PixelCanvas.W, PixelCanvas.H - StageArt.BOTTOM, Palette.Pink);
                StageArt.draw(scene, c, t, ctx(f));
                for (int y = StageArt.BOTTOM; y < PixelCanvas.H; y++)
                    for (int x = 0; x < PixelCanvas.W; x++)
                        assertEquals(Palette.RGB[Palette.Pink], c.get(x, y), scene + " t=" + t + " が会話窓 (" + x + "," + y + ") に描いた");
                var colors = new HashSet<Integer>();
                for (int y = StageArt.TOP; y < StageArt.BOTTOM; y += 3)
                    for (int x = 0; x < PixelCanvas.W; x += 3) colors.add(c.get(x, y));
                assertTrue(colors.size() >= 3, scene + " が何も描いていない");
            }
        }
    }

    @Test
    void unknownSceneShowsAMessageInsteadOfFailing() {
        var c = new PixelCanvas();
        StageArt.draw("s9_nothing", c, 0, ctx(TestSupport.snapshotFacts()));
    }

    @Test
    void everyBeatRendersAsAFullScreen() {
        var game = TestSupport.game();
        var c = new PixelCanvas();
        int n = 0;
        for (var s : StageCatalog.ALL)
            for (int b = 0; b < s.beats().size(); b++) {
                var sc = new StageScene(game, s, b);
                sc.artTime = 3;
                sc.completeText();
                game.go(sc, false);
                game.draw(c);
                assertTrue(sc.textDone());
                n++;
            }
        assertEquals(StageCatalog.ALL.stream().mapToInt(s -> s.beats().size()).sum(), n);
    }
}
