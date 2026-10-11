package buildquest.core.game;

import buildquest.core.json.Json;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 進み具合 (クリア状況・最高点)。%APPDATA%\BuildQuestJava\progress.json に保存する。
 * 壊れていたら最初からやり直せばよいので、読めないときは空で始める。
 */
public final class GameProgress {

    /** 1 ステージ分の記録。 */
    public static final class StageRecord {
        public boolean cleared;
        public int bestScore;
        public int bestCorrect;
    }

    public static final int POINTS_PER_CORRECT = 100;
    /** 1 回目で正解したときの上乗せ。 */
    public static final int FIRST_TRY_BONUS = 50;

    public final Map<Integer, StageRecord> stages = new TreeMap<>();
    public boolean muted;
    /** 台詞を 1 文字ずつ出す速さ (文字/秒)。 */
    public int textSpeed = 40;

    public StageRecord of(int stageNo) {
        return stages.computeIfAbsent(stageNo, k -> new StageRecord());
    }

    /** 1 面は最初から、それ以降は前の面をクリアすると選べる。 */
    public boolean isUnlocked(int stageNo) {
        return stageNo <= 1 || of(stageNo - 1).cleared;
    }

    public int totalScore() {
        return stages.values().stream().mapToInt(s -> s.bestScore).sum();
    }

    public int clearedCount() {
        return (int) stages.values().stream().filter(s -> s.cleared).count();
    }

    /** クイズの採点。tries は各問で正解までに選んだ回数 (1 = 一発正解)。 */
    public static int score(List<Integer> tries) {
        int sum = 0;
        for (int t : tries) {
            if (t == 1) sum += POINTS_PER_CORRECT + FIRST_TRY_BONUS;
            else if (t == 2) sum += POINTS_PER_CORRECT / 2;
        }
        return sum;
    }

    /** 一発正解の数で ★ を 0〜3 個。 */
    public static int stars(int firstTryCorrect, int questions) {
        return questions == 0 ? 3 : firstTryCorrect * 3 / questions;
    }

    /** 結果を記録する。最高点は下げない。 */
    public void record(int stageNo, int score, int firstTryCorrect) {
        var r = of(stageNo);
        r.cleared = true;
        r.bestScore = Math.max(r.bestScore, score);
        r.bestCorrect = Math.max(r.bestCorrect, firstTryCorrect);
    }

    public static Path defaultPath() {
        var appData = System.getenv("APPDATA");
        var base = appData != null ? Path.of(appData) : Path.of(System.getProperty("user.home"), "AppData", "Roaming");
        return base.resolve("BuildQuestJava").resolve("progress.json");
    }

    public String toJsonText() {
        var m = new LinkedHashMap<String, Object>();
        var st = new LinkedHashMap<String, Object>();
        for (var e : stages.entrySet()) {
            var r = new LinkedHashMap<String, Object>();
            r.put("cleared", e.getValue().cleared);
            r.put("bestScore", e.getValue().bestScore);
            r.put("bestCorrect", e.getValue().bestCorrect);
            st.put(Integer.toString(e.getKey()), r);
        }
        m.put("stages", st);
        m.put("muted", muted);
        m.put("textSpeed", textSpeed);
        return Json.write(m);
    }

    public static GameProgress fromJsonText(String text) {
        var p = new GameProgress();
        var m = Json.obj(Json.parse(text));
        for (var e : Json.obj(m.get("stages")).entrySet()) {
            var r = Json.obj(e.getValue());
            var rec = p.of(Integer.parseInt(e.getKey()));
            rec.cleared = Json.bool(r.get("cleared"), false);
            rec.bestScore = Json.num(r.get("bestScore"), 0);
            rec.bestCorrect = Json.num(r.get("bestCorrect"), 0);
        }
        p.muted = Json.bool(m.get("muted"), false);
        p.textSpeed = Math.max(10, Math.min(120, Json.num(m.get("textSpeed"), 40)));
        return p;
    }

    public static GameProgress load(Path path) {
        try {
            if (Files.isRegularFile(path)) return fromJsonText(Files.readString(path, StandardCharsets.UTF_8));
        } catch (Exception ex) {
            // 壊れた保存データは捨てて最初から
        }
        return new GameProgress();
    }

    public void save(Path path) {
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, toJsonText(), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            // 保存できなくても遊べるようにする
        }
    }
}
