package buildquest.app.engine;

import buildquest.app.scenes.TitleScene;
import buildquest.core.facts.ProjectFacts;
import buildquest.core.game.GameProgress;
import buildquest.core.lang.JavacProbe;
import buildquest.core.official.OfficialData;
import buildquest.core.official.OfficialStore;
import buildquest.core.sim.BusinessSim;

import java.lang.management.ManagementFactory;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** ゲーム全体で共有するもの (題材の実データ・進み具合・音・実測値・公式資料・画面切替)。 */
public final class Game implements AutoCloseable {
    public final ProjectFacts facts;
    public final GameProgress progress;
    public final Path progressPath;
    public final Sfx sfx;
    /** 自動撮影・テスト中は音を鳴らさず、保存もしない。 */
    public final boolean headless;

    /** 実行時に測った値 (台詞の {pbkdf2ms} {loaded} {jitms} など)。 */
    public final Map<String, String> measured = new LinkedHashMap<>();
    public final byte[] demoSalt = {0x3A, (byte) 0x91, 0x0C, (byte) 0xE7, 0x55, 0x2B, (byte) 0xD4, 0x18,
        0x6F, (byte) 0xA0, 0x47, (byte) 0xC9, 0x0E, (byte) 0x83, (byte) 0xB2, 0x7D};
    public final byte[] demoKey;
    public final double pbkdf2Ms;

    /** 公式資料 (取得済み → なければ同梱の控え)。公式資料室で取り直すと差し替わる。 */
    public volatile OfficialData official;
    public final Path officialDir;

    /** javac にわざと間違えたソースを渡した結果 (裏で用意する。null の間は控えを出す)。 */
    public volatile JavacProbe.Result javacResult;

    public Scene current;
    private Scene next;
    /** 画面切替のフェード (0→1 で暗転、1→0 で明転)。 */
    public double fade;
    private int fadeDir;

    public Runnable exitRequested = () -> { };

    public Game(ProjectFacts facts, GameProgress progress, Path progressPath, boolean headless, Path officialDir) {
        this.facts = facts;
        this.progress = progress;
        this.progressPath = progressPath;
        this.headless = headless;
        this.officialDir = officialDir;
        this.sfx = new Sfx(!headless);
        this.sfx.muted = progress.muted || headless;

        // ログインのステージで見せる PBKDF2 を、この PC で実際に計算して時間を測る
        var m = BusinessSim.measurePbkdf2("Kikan#2026", demoSalt);
        demoKey = m.key();
        pbkdf2Ms = m.milliseconds();
        measured.put("pbkdf2ms", ProjectFacts.n0(Math.max(1, Math.round(m.milliseconds()))));
        refreshJvmStats();

        official = officialDir == null ? OfficialStore.bundled() : OfficialStore.load(officialDir);

        if (headless) javacResult = JavacProbe.compileBroken();
        else {
            var t = new Thread(() -> javacResult = JavacProbe.compileBroken(), "javac-probe");
            t.setDaemon(true);
            t.start();
        }
        current = new TitleScene(this);
    }

    /** いまこの JVM が読み込んでいるクラスの数と、JIT が翻訳に使った時間 (ステージ 5 で見せる)。 */
    public void refreshJvmStats() {
        try {
            measured.put("loaded", ProjectFacts.n0(ManagementFactory.getClassLoadingMXBean().getLoadedClassCount()));
            var comp = ManagementFactory.getCompilationMXBean();
            measured.put("jitms", comp != null && comp.isCompilationTimeMonitoringSupported()
                    ? ProjectFacts.n0(comp.getTotalCompilationTime()) : "?");
            measured.put("jit", comp != null ? comp.getName() : "?");
        } catch (Throwable ex) {
            measured.put("loaded", "?");
            measured.put("jitms", "?");
        }
    }

    public void go(Scene scene, boolean withFade) {
        if (!withFade || headless) {
            current.leave();
            current = scene;
            return;
        }
        next = scene;
        fadeDir = 1;
    }

    public void go(Scene scene) {
        go(scene, true);
    }

    public boolean fading() {
        return fadeDir != 0;
    }

    public void update(double dt) {
        if (fadeDir != 0) {
            fade += fadeDir * dt * 4;
            if (fadeDir > 0 && fade >= 1) {
                fade = 1;
                current.leave();
                current = next;
                next = null;
                fadeDir = -1;
            } else if (fadeDir < 0 && fade <= 0) {
                fade = 0;
                fadeDir = 0;
            }
        }
        current.update(dt);
    }

    public void draw(PixelCanvas c) {
        current.draw(c);
        // ドット絵らしく、黒の網点を段階的に重ねて暗くする
        if (fade > 0) c.dither(0, 0, PixelCanvas.W, PixelCanvas.H, 0, (int) Math.ceil(fade * 4));
    }

    public void toggleMute() {
        progress.muted = !progress.muted;
        sfx.muted = progress.muted || headless;
        save();
    }

    public void save() {
        if (!headless && progressPath != null) progress.save(progressPath);
    }

    public void exit() {
        exitRequested.run();
    }

    @Override
    public void close() {
        sfx.close();
    }
}
