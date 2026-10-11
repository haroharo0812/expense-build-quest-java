package buildquest.core.facts;

import buildquest.core.json.Json;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 解説の題材にする「ワークフロー型基幹システム (Java版)」の実データ。
 * 実フォルダを読めたときは ProjectScanner が作り、読めないときは同梱の控え
 * (src/main/resources/buildquest/snapshot.json) を使う。
 */
public final class ProjectFacts {

    /** パッケージ 1 つ分 (kikan.core.services など)。 */
    public record PackageInfo(String name, int files, int lines) {
        /** app / core / その他。 */
        public String layer() {
            if (name.startsWith("kikan.app")) return "app";
            if (name.startsWith("kikan.core")) return "core";
            return "other";
        }

        /** kikan.core.services → core.services */
        public String shortName() {
            return name.startsWith("kikan.") ? name.substring(6) : name;
        }
    }

    /** pom.xml の dependency 1 件。 */
    public record Dependency(String groupId, String artifactId, String version, String scope, String type) {
        public boolean isRuntime() {
            return (scope.isEmpty() || scope.equals("compile") || scope.equals("runtime")) && !type.equals("dll");
        }
    }

    /** 依存の木の 1 本の枝 (parent が頼っている child)。parent が "pom" なら直接の依存。 */
    public record Edge(String parent, String child) { }

    public String sourceRoot = "";
    public boolean live;
    /** いつ読んだか (控えなら控えを作った日)。 */
    public String scannedAt = "";

    public final List<PackageInfo> packages = new ArrayList<>();
    public int testFiles;
    public int testLines;

    public String groupId = "", artifactId = "", version = "", release = "", finalName = "";
    public final List<Dependency> dependencies = new ArrayList<>();
    public final List<String> plugins = new ArrayList<>();

    /** 画面で「書いている途中」を見せるソース (PasswordHasher.java の先頭部分)。 */
    public final List<String> sampleSource = new ArrayList<>();

    /** target\lib の JAR。 */
    public final List<String> libJars = new ArrayList<>();
    public final List<Edge> depTree = new ArrayList<>();
    /** mssql-jdbc の pom に書かれた optional の依存の数 (Maven は取り寄せない)。 */
    public int optionalOfMssql;
    /** .m2\repository に見つかった直接の依存 (artifactId)。 */
    public final List<String> m2Found = new ArrayList<>();

    public int classFiles;
    public int innerClasses;
    public int testClassFiles;
    public int majorVersion;
    public int minorVersion;
    /** PasswordHasher.class の定数プールの数と先頭。 */
    public int poolCount;
    public final List<String> poolPreview = new ArrayList<>();
    /** 逆アセンブルした命令 (verify / derive / login の抜粋 / clinit / main)。 */
    public final Map<String, List<String>> bytecode = new LinkedHashMap<>();
    /** 命令に添える説明 (レシピの文字列・ラムダの本体・ブートストラップの名前など)。 */
    public final Map<String, String> notes = new LinkedHashMap<>();
    public boolean bytecodeLive;
    /** 全 .class を数えた、コンパイラが補ったもの (lambda$ メソッド・文字列連結の indy など)。 */
    public final Map<String, Integer> compilerMade = new LinkedHashMap<>();

    public String jarName = "";
    public int jarEntries;
    public String jarMainClass = "";
    public int jarClassPath;

    public int tables, views, sqlFiles;
    public final Map<String, Integer> features = new LinkedHashMap<>();

    /** 配置済みの app-image (%LOCALAPPDATA%\Programs\WorkflowKikanJava) を読めたか。 */
    public boolean imageFound;
    public int imageModules;
    public boolean imageHasLocaledata;
    public final List<String> imageCfg = new ArrayList<>();

    /**
     * --add-modules を書かずに jpackage したときの既定のモジュール数。
     * 2026-10-11 にこの PC (Microsoft OpenJDK 25.0.4.1) で小さな JAR を jpackage して数えた値 (52 個。
     * jdk.localedata と jdk.charsets は入らない)。起動のたびには測らない。
     */
    public static final int JPACKAGE_DEFAULT_MODULES = 52;

    /*================================================================ 集計 */

    public int totalFiles() {
        return packages.stream().mapToInt(PackageInfo::files).sum();
    }

    public int totalLines() {
        return packages.stream().mapToInt(PackageInfo::lines).sum();
    }

    public List<Dependency> directRuntime() {
        return dependencies.stream().filter(Dependency::isRuntime).toList();
    }

    public PackageInfo find(String name) {
        for (var p : packages)
            if (p.name().equals(name) || p.shortName().equals(name)) return p;
        return null;
    }

    public String mainClass() {
        return jarMainClass.isEmpty() ? "kikan.app.Program" : jarMainClass;
    }

    public int feature(String key) {
        return features.getOrDefault(key, 0);
    }

    public List<String> bc(String key) {
        return bytecode.getOrDefault(key, List.of());
    }

    public String note(String key) {
        return notes.getOrDefault(key, "");
    }

    public static String n0(long v) {
        return NumberFormat.getIntegerInstance(Locale.JAPAN).format(v);
    }

    /** 台詞の {key} を置き換える値。 */
    public Map<String, String> placeholders() {
        var d = new LinkedHashMap<String, String>();
        d.put("pkgs", Integer.toString(packages.size()));
        d.put("files", n0(totalFiles()));
        d.put("lines", n0(totalLines()));
        d.put("testfiles", n0(testFiles));
        d.put("testlines", n0(testLines));
        d.put("source", live ? "実フォルダ" : "同梱の控え");
        d.put("release", release.isEmpty() ? "25" : release);
        d.put("records", n0(feature("record")));
        d.put("textblocks", n0(feature("textBlock")));
        d.put("lambdas", n0(feature("lambda")));
        d.put("direct", Integer.toString(directRuntime().size()));
        d.put("jars", Integer.toString(libJars.size()));
        d.put("optional", Integer.toString(optionalOfMssql));
        d.put("classes", n0(classFiles));
        d.put("inner", n0(innerClasses));
        d.put("major", Integer.toString(majorVersion));
        d.put("bc", bytecodeLive ? "ビルド済みの .class から直接読んだ本物" : "控えに取っておいた本物");
        d.put("mainclass", mainClass());
        d.put("defmods", Integer.toString(JPACKAGE_DEFAULT_MODULES));
        d.put("sqlfiles", Integer.toString(sqlFiles));
        d.put("tables", Integer.toString(tables));
        d.put("views", Integer.toString(views));
        d.put("imagemods", Integer.toString(imageModules));
        return d;
    }

    /** {key} を置き換える。extra は実行時に測った値 (PBKDF2 の所要時間など)。 */
    public String fill(String text, Map<String, String> extra) {
        if (text.indexOf('{') < 0) return text;
        for (var e : placeholders().entrySet()) text = text.replace("{" + e.getKey() + "}", e.getValue());
        if (extra != null)
            for (var e : extra.entrySet()) text = text.replace("{" + e.getKey() + "}", e.getValue());
        return text;
    }

    /*================================================================ 控え (JSON) */

    public Map<String, Object> toJson() {
        var m = new LinkedHashMap<String, Object>();
        m.put("note", "expense-accounting-java から読み取った値の控え。手で直さず --dump-snapshot で作り直す。");
        var home = System.getProperty("user.home");
        m.put("sourceRoot", home != null && sourceRoot.startsWith(home) ? "%USERPROFILE%" + sourceRoot.substring(home.length()) : sourceRoot);
        m.put("scannedAt", scannedAt);
        var pk = new ArrayList<Object>();
        for (var p : packages) pk.add(List.of(p.name(), p.files(), p.lines()));
        m.put("packages", pk);
        m.put("testFiles", testFiles);
        m.put("testLines", testLines);
        m.put("pom", new LinkedHashMap<>(Map.of("groupId", groupId, "artifactId", artifactId, "version", version,
                "release", release, "finalName", finalName)));
        var deps = new ArrayList<Object>();
        for (var d : dependencies) deps.add(List.of(d.groupId(), d.artifactId(), d.version(), d.scope(), d.type()));
        m.put("dependencies", deps);
        m.put("plugins", plugins);
        m.put("sampleSource", sampleSource);
        m.put("libJars", libJars);
        var edges = new ArrayList<Object>();
        for (var e : depTree) edges.add(List.of(e.parent(), e.child()));
        m.put("depTree", edges);
        m.put("optionalOfMssql", optionalOfMssql);
        m.put("m2Found", m2Found);
        m.put("classFiles", classFiles);
        m.put("innerClasses", innerClasses);
        m.put("testClassFiles", testClassFiles);
        m.put("majorVersion", majorVersion);
        m.put("minorVersion", minorVersion);
        m.put("poolCount", poolCount);
        m.put("poolPreview", poolPreview);
        m.put("bytecode", bytecode);
        m.put("notes", notes);
        m.put("compilerMade", compilerMade);
        m.put("jar", new LinkedHashMap<>(Map.of("name", jarName, "entries", jarEntries, "mainClass", jarMainClass,
                "classPath", jarClassPath)));
        m.put("db", new LinkedHashMap<>(Map.of("tables", tables, "views", views, "sqlFiles", sqlFiles)));
        m.put("features", features);
        m.put("image", new LinkedHashMap<>(Map.of("found", imageFound, "modules", imageModules,
                "hasLocaledata", imageHasLocaledata, "cfg", imageCfg)));
        return m;
    }

    public static ProjectFacts fromJson(Map<String, Object> m) {
        var f = new ProjectFacts();
        f.sourceRoot = Json.str(m.get("sourceRoot"), "");
        f.scannedAt = Json.str(m.get("scannedAt"), "");
        for (var o : Json.arr(m.get("packages"))) {
            var a = Json.arr(o);
            f.packages.add(new PackageInfo(Json.str(a.get(0), ""), Json.num(a.get(1), 0), Json.num(a.get(2), 0)));
        }
        f.testFiles = Json.num(m.get("testFiles"), 0);
        f.testLines = Json.num(m.get("testLines"), 0);
        var pom = Json.obj(m.get("pom"));
        f.groupId = Json.str(pom.get("groupId"), "");
        f.artifactId = Json.str(pom.get("artifactId"), "");
        f.version = Json.str(pom.get("version"), "");
        f.release = Json.str(pom.get("release"), "");
        f.finalName = Json.str(pom.get("finalName"), "");
        for (var o : Json.arr(m.get("dependencies"))) {
            var a = Json.strings(o);
            f.dependencies.add(new Dependency(a.get(0), a.get(1), a.get(2), a.get(3), a.get(4)));
        }
        f.plugins.addAll(Json.strings(m.get("plugins")));
        f.sampleSource.addAll(Json.strings(m.get("sampleSource")));
        f.libJars.addAll(Json.strings(m.get("libJars")));
        for (var o : Json.arr(m.get("depTree"))) {
            var a = Json.strings(o);
            f.depTree.add(new Edge(a.get(0), a.get(1)));
        }
        f.optionalOfMssql = Json.num(m.get("optionalOfMssql"), 0);
        f.m2Found.addAll(Json.strings(m.get("m2Found")));
        f.classFiles = Json.num(m.get("classFiles"), 0);
        f.innerClasses = Json.num(m.get("innerClasses"), 0);
        f.testClassFiles = Json.num(m.get("testClassFiles"), 0);
        f.majorVersion = Json.num(m.get("majorVersion"), 0);
        f.minorVersion = Json.num(m.get("minorVersion"), 0);
        f.poolCount = Json.num(m.get("poolCount"), 0);
        f.poolPreview.addAll(Json.strings(m.get("poolPreview")));
        for (var e : Json.obj(m.get("bytecode")).entrySet()) f.bytecode.put(e.getKey(), Json.strings(e.getValue()));
        for (var e : Json.obj(m.get("notes")).entrySet()) f.notes.put(e.getKey(), Json.str(e.getValue(), ""));
        for (var e : Json.obj(m.get("compilerMade")).entrySet()) f.compilerMade.put(e.getKey(), Json.num(e.getValue(), 0));
        var jar = Json.obj(m.get("jar"));
        f.jarName = Json.str(jar.get("name"), "");
        f.jarEntries = Json.num(jar.get("entries"), 0);
        f.jarMainClass = Json.str(jar.get("mainClass"), "");
        f.jarClassPath = Json.num(jar.get("classPath"), 0);
        var db = Json.obj(m.get("db"));
        f.tables = Json.num(db.get("tables"), 0);
        f.views = Json.num(db.get("views"), 0);
        f.sqlFiles = Json.num(db.get("sqlFiles"), 0);
        for (var e : Json.obj(m.get("features")).entrySet()) f.features.put(e.getKey(), Json.num(e.getValue(), 0));
        var img = Json.obj(m.get("image"));
        f.imageFound = Json.bool(img.get("found"), false);
        f.imageModules = Json.num(img.get("modules"), 0);
        f.imageHasLocaledata = Json.bool(img.get("hasLocaledata"), false);
        f.imageCfg.addAll(Json.strings(img.get("cfg")));
        return f;
    }

    public static final String SNAPSHOT_RESOURCE = "/buildquest/snapshot.json";

    /** 同梱の控え。 */
    public static ProjectFacts snapshot() {
        try (InputStream in = ProjectFacts.class.getResourceAsStream(SNAPSHOT_RESOURCE)) {
            if (in == null) throw new IllegalStateException("控え " + SNAPSHOT_RESOURCE + " がありません");
            var f = fromJson(Json.obj(Json.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8))));
            f.live = false;
            f.bytecodeLive = false;
            return f;
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
