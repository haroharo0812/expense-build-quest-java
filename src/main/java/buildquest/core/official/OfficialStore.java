package buildquest.core.official;

import buildquest.core.json.Json;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 * 公式資料の保存場所。
 *   %APPDATA%\BuildQuestJava\official\official.json       … 最後に取得したもの
 *   %APPDATA%\BuildQuestJava\official\official.prev.json  … その 1 つ前 (差分を出すため)
 *   %APPDATA%\BuildQuestJava\official\raw\               … 取得したページそのもの
 * どれも無ければ、同梱の控え (src/main/resources/buildquest/official.json) を使う。
 */
public final class OfficialStore {
    private OfficialStore() { }

    public static final String BUNDLED_RESOURCE = "/buildquest/official.json";

    public static Path defaultDir() {
        var appData = System.getenv("APPDATA");
        var base = appData != null ? Path.of(appData) : Path.of(System.getProperty("user.home"), "AppData", "Roaming");
        return base.resolve("BuildQuestJava").resolve("official");
    }

    public static OfficialData bundled() {
        try (InputStream in = OfficialStore.class.getResourceAsStream(BUNDLED_RESOURCE)) {
            if (in == null) return new OfficialData();
            var d = OfficialData.fromJson(Json.obj(Json.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8))));
            d.origin = "bundled";
            return d;
        } catch (Exception ex) {
            return new OfficialData();
        }
    }

    static OfficialData read(Path file) {
        try {
            if (!Files.isRegularFile(file)) return null;
            return OfficialData.fromJson(Json.obj(Json.parse(Files.readString(file, StandardCharsets.UTF_8))));
        } catch (Exception ex) {
            return null;
        }
    }

    /** 前回の取得結果。無ければ同梱の控え。 */
    public static OfficialData load(Path dir) {
        var d = dir == null ? null : read(dir.resolve("official.json"));
        if (d != null && !d.instructions.isEmpty()) {
            d.origin = "cache";
            return d;
        }
        return bundled();
    }

    /** 1 つ前の取得結果 (無ければ null)。 */
    public static OfficialData previous(Path dir) {
        return dir == null ? null : read(dir.resolve("official.prev.json"));
    }

    /** 取得結果を保存する。今までのものは official.prev.json に回す。 */
    public static void save(Path dir, OfficialData d) throws IOException {
        Files.createDirectories(dir);
        var cur = dir.resolve("official.json");
        if (Files.isRegularFile(cur)) Files.move(cur, dir.resolve("official.prev.json"), StandardCopyOption.REPLACE_EXISTING);
        Files.writeString(cur, Json.write(d.toJson()), StandardCharsets.UTF_8);
    }

    /*================================================================ 差分 */

    /** before → after で変わったところ。before が null なら「比べる相手なし」。 */
    public static List<String> diff(OfficialData before, OfficialData after) {
        var out = new ArrayList<String>();
        if (before == null) {
            out.add("比べる前回の取得結果がありません。");
            return out;
        }
        int bj = before.jvmsVersions.isEmpty() ? 0 : before.jvmsVersions.getLast();
        int aj = after.jvmsVersions.isEmpty() ? 0 : after.jvmsVersions.getLast();
        if (bj != aj && aj > 0) out.add("JVMS の最新版: se" + bj + " → se" + aj);
        if (before.latestGa() != after.latestGa() && after.latestGa() > 0)
            out.add("JDK の最新 GA: " + before.latestGa() + " → " + after.latestGa());
        if (before.inDevelopment() != after.inDevelopment() && after.inDevelopment() > 0)
            out.add("開発中の JDK: " + before.inDevelopment() + " → " + after.inDevelopment());
        if (before.majorMax != after.majorMax && after.majorMax > 0)
            out.add("class ファイルの major の上限: " + before.majorMax + " → " + after.majorMax);
        if (before.instructions.size() != after.instructions.size() && !after.instructions.isEmpty())
            out.add("命令の数: " + before.instructions.size() + " → " + after.instructions.size());
        var changed = new ArrayList<String>();
        for (var in : after.instructions.values()) {
            var old = before.instructions.get(in.mnemonic());
            if (old != null && (!old.operation().equals(in.operation()) || !old.description().equals(in.description())))
                changed.add(in.mnemonic());
        }
        if (!changed.isEmpty())
            out.add("説明が変わった命令: " + changed.size() + " 個 (" + String.join(", ", changed.subList(0, Math.min(5, changed.size())))
                    + (changed.size() > 5 ? " …" : "") + ")");
        if (before.classVersions.size() != after.classVersions.size() && !after.classVersions.isEmpty())
            out.add("版数表の行: " + before.classVersions.size() + " → " + after.classVersions.size());
        for (var e : after.jeps.entrySet()) {
            var old = before.jeps.get(e.getKey());
            var known = new HashSet<Integer>();
            if (old != null) old.forEach(j -> known.add(j.number()));
            var added = e.getValue().stream().filter(j -> !known.contains(j.number())).toList();
            if (old == null && !added.isEmpty()) out.add("JDK " + e.getKey() + " の JEP 一覧を新たに取得 (" + added.size() + " 件)");
            else for (var j : added) out.add("JDK " + e.getKey() + " に JEP " + j.number() + " が追加: " + j.title());
        }
        if (!before.mavenLatestStable.equals(after.mavenLatestStable) && !after.mavenLatestStable.isEmpty())
            out.add("Maven の最新安定版: " + empty(before.mavenLatestStable) + " → " + after.mavenLatestStable);
        if (!before.mavenLatest.equals(after.mavenLatest) && !after.mavenLatest.isEmpty())
            out.add("Maven の最新 (先行版を含む): " + empty(before.mavenLatest) + " → " + after.mavenLatest);
        for (var dep : after.deps) {
            var old = before.dep(dep.artifactId());
            var was = old == null ? "" : old.latest();
            if (!was.equals(dep.latest()) && !dep.latest().isEmpty())
                out.add(dep.artifactId() + " の最新版: " + empty(was) + " → " + dep.latest());
        }
        for (var e : after.javaOptions.entrySet()) {
            var old = before.javaOptions.get(e.getKey());
            if (old != null && !old.equals(e.getValue())) out.add("java " + e.getKey() + " の説明が変わりました");
        }
        if (out.isEmpty()) out.add("前回から変わったところはありません。");
        return out;
    }

    private static String empty(String s) {
        return s == null || s.isEmpty() ? "(なし)" : s;
    }
}
