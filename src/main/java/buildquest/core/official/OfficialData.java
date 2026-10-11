package buildquest.core.official;

import buildquest.core.json.Json;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 公式サイトから取得して読み取った最新仕様 (公式資料室で見せ、ゲーム中の補足にも使う)。
 * 取得結果は %APPDATA%\BuildQuestJava\official\official.json に保存し、取得できない時は同梱の控えを使う。
 */
public final class OfficialData {

    /** JVMS 第 6 章の命令 1 つ (aload_0 などの別名ごとに 1 件)。 */
    public record Instruction(String mnemonic, int opcode, String section, String anchor, String operation, String description) { }

    /** JVMS 表 1.2-A の 1 行 (Java SE の版と class ファイルの major)。 */
    public record VersionRow(String javaSe, String released, int earliest, int latest) { }

    /** OpenJDK の JDK 1 リリース (status は "GA 2026/09/15" や "in development")。 */
    public record Release(int version, String status) {
        public boolean isGa() {
            return status.startsWith("GA");
        }
    }

    public record Jep(int number, String title) { }

    /** 題材が使っている書き方と、それを Java に入れた JEP。confirmed は公式ページで番号と題名を確かめたか。 */
    public record FeatureJep(String feature, int release, int jep, String title, boolean confirmed) { }

    /** Maven Central の最新版。used は題材の pom の版。 */
    public record DepLatest(String groupId, String artifactId, String used, String latest, String release, String lastUpdated) { }

    /** 取得元 1 件の結果。 */
    public record Source(String key, String name, String url, boolean ok, int count, String message) { }

    public String fetchedAt = "";
    /** live (いま取得) / cache (前回の取得) / bundled (同梱の控え)。 */
    public String origin = "bundled";

    public final List<Integer> jlsVersions = new ArrayList<>();
    public final List<Integer> jvmsVersions = new ArrayList<>();
    public int jvmsUsed;
    public final Map<String, Instruction> instructions = new LinkedHashMap<>();
    public int majorMin;
    public int majorMax;
    public final List<VersionRow> classVersions = new ArrayList<>();
    public final List<Release> releases = new ArrayList<>();
    public final Map<Integer, List<Jep>> jeps = new LinkedHashMap<>();
    public final List<FeatureJep> featureJeps = new ArrayList<>();
    public String mavenLatest = "";
    public String mavenLatestStable = "";
    public int mavenVersions;
    public final List<DepLatest> deps = new ArrayList<>();
    public int javaManVersion;
    public final Map<String, String> javaOptions = new LinkedHashMap<>();
    public final List<Source> sources = new ArrayList<>();

    /*================================================================ 引き出し */

    public Instruction instruction(String mnemonic) {
        return instructions.get(mnemonic);
    }

    public int latestGa() {
        return releases.stream().filter(Release::isGa).mapToInt(Release::version).max().orElse(0);
    }

    public int inDevelopment() {
        return releases.stream().filter(r -> !r.isGa()).mapToInt(Release::version).max().orElse(0);
    }

    /** major の版に対応する Java SE (表 1.2-A の Latest が一致する行)。 */
    public String javaSeOfMajor(int major) {
        for (var r : classVersions)
            if (r.latest() == major) return r.javaSe();
        return "";
    }

    public VersionRow rowOf(String javaSe) {
        for (var r : classVersions)
            if (r.javaSe().equals(javaSe)) return r;
        return null;
    }

    public DepLatest dep(String artifactId) {
        for (var d : deps)
            if (d.artifactId().equals(artifactId)) return d;
        return null;
    }

    public FeatureJep featureJep(String feature) {
        for (var f : featureJeps)
            if (f.feature().equals(feature)) return f;
        return null;
    }

    /** JVMS 第 6 章の節の URL。 */
    public String jvmsUrl(Instruction in) {
        return "https://docs.oracle.com/javase/specs/jvms/se" + jvmsUsed + "/html/jvms-6.html#" + in.anchor();
    }

    public int okSources() {
        return (int) sources.stream().filter(Source::ok).count();
    }

    /*================================================================ JSON */

    public Map<String, Object> toJson() {
        var m = new LinkedHashMap<String, Object>();
        m.put("fetchedAt", fetchedAt);
        m.put("jlsVersions", new ArrayList<Object>(jlsVersions));
        m.put("jvmsVersions", new ArrayList<Object>(jvmsVersions));
        m.put("jvmsUsed", jvmsUsed);
        var ins = new ArrayList<Object>();
        for (var i : instructions.values())
            ins.add(new ArrayList<Object>(List.of(i.mnemonic(), i.opcode(), i.section(), i.anchor(), i.operation(), i.description())));
        m.put("instructions", ins);
        m.put("majorMin", majorMin);
        m.put("majorMax", majorMax);
        var rows = new ArrayList<Object>();
        for (var r : classVersions) rows.add(new ArrayList<Object>(List.of(r.javaSe(), r.released(), r.earliest(), r.latest())));
        m.put("classVersions", rows);
        var rel = new ArrayList<Object>();
        for (var r : releases) rel.add(new ArrayList<Object>(List.of(r.version(), r.status())));
        m.put("releases", rel);
        var jj = new LinkedHashMap<String, Object>();
        for (var e : jeps.entrySet()) {
            var list = new ArrayList<Object>();
            for (var j : e.getValue()) list.add(new ArrayList<Object>(List.of(j.number(), j.title())));
            jj.put(Integer.toString(e.getKey()), list);
        }
        m.put("jeps", jj);
        var fj = new ArrayList<Object>();
        for (var f : featureJeps) fj.add(new ArrayList<Object>(List.of(f.feature(), f.release(), f.jep(), f.title(), f.confirmed())));
        m.put("featureJeps", fj);
        m.put("mavenLatest", mavenLatest);
        m.put("mavenLatestStable", mavenLatestStable);
        m.put("mavenVersions", mavenVersions);
        var dl = new ArrayList<Object>();
        for (var d : deps)
            dl.add(new ArrayList<Object>(List.of(d.groupId(), d.artifactId(), d.used(), d.latest(), d.release(), d.lastUpdated())));
        m.put("deps", dl);
        m.put("javaManVersion", javaManVersion);
        m.put("javaOptions", new LinkedHashMap<String, Object>(javaOptions));
        var src = new ArrayList<Object>();
        for (var s : sources)
            src.add(new ArrayList<Object>(List.of(s.key(), s.name(), s.url(), s.ok(), s.count(), s.message())));
        m.put("sources", src);
        return m;
    }

    public static OfficialData fromJson(Map<String, Object> m) {
        var d = new OfficialData();
        d.fetchedAt = Json.str(m.get("fetchedAt"), "");
        for (var o : Json.arr(m.get("jlsVersions"))) d.jlsVersions.add(Json.num(o, 0));
        for (var o : Json.arr(m.get("jvmsVersions"))) d.jvmsVersions.add(Json.num(o, 0));
        d.jvmsUsed = Json.num(m.get("jvmsUsed"), 0);
        for (var o : Json.arr(m.get("instructions"))) {
            var a = Json.arr(o);
            var in = new Instruction(Json.str(a.get(0), ""), Json.num(a.get(1), -1), Json.str(a.get(2), ""),
                    Json.str(a.get(3), ""), Json.str(a.get(4), ""), Json.str(a.get(5), ""));
            d.instructions.put(in.mnemonic(), in);
        }
        d.majorMin = Json.num(m.get("majorMin"), 0);
        d.majorMax = Json.num(m.get("majorMax"), 0);
        for (var o : Json.arr(m.get("classVersions"))) {
            var a = Json.arr(o);
            d.classVersions.add(new VersionRow(Json.str(a.get(0), ""), Json.str(a.get(1), ""), Json.num(a.get(2), 0), Json.num(a.get(3), 0)));
        }
        for (var o : Json.arr(m.get("releases"))) {
            var a = Json.arr(o);
            d.releases.add(new Release(Json.num(a.get(0), 0), Json.str(a.get(1), "")));
        }
        for (var e : Json.obj(m.get("jeps")).entrySet()) {
            var list = new ArrayList<Jep>();
            for (var o : Json.arr(e.getValue())) {
                var a = Json.arr(o);
                list.add(new Jep(Json.num(a.get(0), 0), Json.str(a.get(1), "")));
            }
            d.jeps.put(Integer.parseInt(e.getKey()), list);
        }
        for (var o : Json.arr(m.get("featureJeps"))) {
            var a = Json.arr(o);
            d.featureJeps.add(new FeatureJep(Json.str(a.get(0), ""), Json.num(a.get(1), 0), Json.num(a.get(2), 0),
                    Json.str(a.get(3), ""), Json.bool(a.get(4), false)));
        }
        d.mavenLatest = Json.str(m.get("mavenLatest"), "");
        d.mavenLatestStable = Json.str(m.get("mavenLatestStable"), "");
        d.mavenVersions = Json.num(m.get("mavenVersions"), 0);
        for (var o : Json.arr(m.get("deps"))) {
            var a = Json.strings(o);
            d.deps.add(new DepLatest(a.get(0), a.get(1), a.get(2), a.get(3), a.get(4), a.get(5)));
        }
        d.javaManVersion = Json.num(m.get("javaManVersion"), 0);
        for (var e : Json.obj(m.get("javaOptions")).entrySet()) d.javaOptions.put(e.getKey(), Json.str(e.getValue(), ""));
        for (var o : Json.arr(m.get("sources"))) {
            var a = Json.arr(o);
            d.sources.add(new Source(Json.str(a.get(0), ""), Json.str(a.get(1), ""), Json.str(a.get(2), ""),
                    Json.bool(a.get(3), false), Json.num(a.get(4), 0), Json.str(a.get(5), "")));
        }
        return d;
    }
}
