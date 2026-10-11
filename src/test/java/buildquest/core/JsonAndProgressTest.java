package buildquest.core;

import buildquest.core.game.GameProgress;
import buildquest.core.json.Json;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 自前の JSON と、進み具合の採点・保存。 */
class JsonAndProgressTest {

    @Test
    void jsonRoundTripKeepsValuesAndOrder() {
        var m = new LinkedHashMap<String, Object>();
        m.put("z", 1);
        m.put("a", "日本語 \"引用\" \\ 改行\n");
        m.put("list", List.of(1, 2.5, true, "x"));
        m.put("nested", new LinkedHashMap<>(java.util.Map.of("k", List.of())));
        m.put("nil", null);
        var back = Json.obj(Json.parse(Json.write(m)));
        assertEquals(List.of("z", "a", "list", "nested", "nil"), List.copyOf(back.keySet()));
        assertEquals("日本語 \"引用\" \\ 改行\n", back.get("a"));
        assertEquals(1L, back.get("z"));
        assertEquals(2.5, Json.arr(back.get("list")).get(1));
        assertNull(back.get("nil"));
    }

    @Test
    void jsonParsesEscapesAndBom() {
        var v = Json.obj(Json.parse("﻿{\"s\":\"\\u3042\\t\\/\"}"));
        assertEquals("あ\t/", v.get("s"));
    }

    @Test
    void jsonRejectsBrokenText() {
        assertThrows(IllegalArgumentException.class, () -> Json.parse("{\"a\": }"));
        assertThrows(IllegalArgumentException.class, () -> Json.parse("[1, 2"));
        assertThrows(IllegalArgumentException.class, () -> Json.parse("{} x"));
    }

    @Test
    void scoreAndStars() {
        assertEquals(450, GameProgress.score(List.of(1, 1, 1)));
        assertEquals(350, GameProgress.score(List.of(1, 1, 2)));
        assertEquals(150, GameProgress.score(List.of(1, 3, 4)));
        assertEquals(3, GameProgress.stars(3, 3));
        assertEquals(2, GameProgress.stars(2, 3));
        assertEquals(0, GameProgress.stars(0, 3));
    }

    @Test
    void recordKeepsBestAndUnlocksNext() {
        var p = new GameProgress();
        assertTrue(p.isUnlocked(1));
        assertFalse(p.isUnlocked(2));
        p.record(1, 350, 2);
        p.record(1, 150, 1);
        assertEquals(350, p.of(1).bestScore);
        assertEquals(2, p.of(1).bestCorrect);
        assertTrue(p.isUnlocked(2));
        assertEquals(350, p.totalScore());
        assertEquals(1, p.clearedCount());
    }

    @Test
    void saveAndLoadRoundTrip(@TempDir Path dir) {
        var p = new GameProgress();
        p.record(3, 300, 2);
        p.muted = true;
        p.textSpeed = 70;
        var file = dir.resolve("sub").resolve("progress.json");
        p.save(file);
        var q = GameProgress.load(file);
        assertTrue(q.of(3).cleared);
        assertEquals(300, q.of(3).bestScore);
        assertTrue(q.muted);
        assertEquals(70, q.textSpeed);
    }

    @Test
    void brokenSaveStartsFresh(@TempDir Path dir) throws Exception {
        var file = dir.resolve("progress.json");
        Files.writeString(file, "{ これは壊れている", StandardCharsets.UTF_8);
        var p = GameProgress.load(file);
        assertEquals(0, p.totalScore());
        assertEquals(40, p.textSpeed);
    }

    @Test
    void defaultPathIsUnderAppData() {
        var path = GameProgress.defaultPath().toString();
        assertTrue(path.endsWith("BuildQuestJava\\progress.json") || path.endsWith("BuildQuestJava/progress.json"), path);
    }
}
