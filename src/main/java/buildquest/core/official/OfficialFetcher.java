package buildquest.core.official;

import buildquest.core.facts.ProjectFacts;
import buildquest.core.official.OfficialData.DepLatest;
import buildquest.core.official.OfficialData.FeatureJep;
import buildquest.core.official.OfficialData.Source;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * 公式サイトから最新の仕様を取りに行く (公式資料室の「取得」)。
 *
 * 取得元:
 *   docs.oracle.com/javase/specs/ (JLS / JVMS の最新版) → JVMS 第 6 章 (命令) / 第 4 章 (major の範囲) / 第 1 章 (版数表)
 *   openjdk.org/projects/jdk/ (最新の JDK) → 各リリースの JEP 一覧
 *   repo.maven.apache.org (Maven 本体と題材の依存の maven-metadata.xml)
 *   docs.oracle.com/en/java/javase/{N}/docs/specs/man/java.html (java ランチャーのオプション)
 * 取ったページは raw フォルダにそのまま残す (あとで同じものを読み直せるように)。
 */
public final class OfficialFetcher {

    /** 題材の書き方と、それを正式に入れた JEP (公式ページで番号と題名を確かめる)。 */
    public record Expected(String feature, int release, int jep, String keyword) { }

    public static final List<Expected> FEATURES = List.of(
            new Expected("var", 10, 286, "Local-Variable Type"),
            new Expected("switchArrow", 14, 361, "Switch Expressions"),
            new Expected("textBlock", 15, 378, "Text Blocks"),
            new Expected("record", 16, 395, "Records"),
            new Expected("instanceofPattern", 16, 394, "Pattern Matching for instanceof"),
            new Expected("switchPattern", 21, 441, "Pattern Matching for switch"));

    /** java ランチャーの man ページから読むオプション (ステージ 4・5 で使う)。 */
    public static final List<String> JAVA_OPTIONS = List.of(
            "--add-modules", "--enable-native-access", "-verbose:class", "-Xint", "-XX:-TieredCompilation", "-Xshare:");

    private final HttpClient http;
    private final Path rawDir;
    private final Consumer<String> progress;

    public OfficialFetcher(Path rawDir, Consumer<String> progress) {
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15))
                .followRedirects(HttpClient.Redirect.NORMAL).build();
        this.rawDir = rawDir;
        this.progress = progress == null ? s -> { } : progress;
    }

    /** 1 ページ取る。失敗したら null。 */
    String get(String key, String url) {
        try {
            var req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(30))
                    .header("User-Agent", "BuildQuestJava/1.0 (learning game; java.net.http)").GET().build();
            var res = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (res.statusCode() != 200) return null;
            var body = res.body();
            if (rawDir != null) {
                Files.createDirectories(rawDir);
                Files.writeString(rawDir.resolve(key + (url.endsWith(".xml") ? ".xml" : ".html")), body, StandardCharsets.UTF_8);
            }
            return body;
        } catch (Exception ex) {
            return null;
        }
    }

    public OfficialData fetchAll(ProjectFacts facts) {
        var d = new OfficialData();
        d.origin = "live";
        d.fetchedAt = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));

        // 1) 仕様書の索引
        var specsUrl = "https://docs.oracle.com/javase/specs/";
        progress.accept("仕様書の索引を取得中…");
        var specs = get("specs", specsUrl);
        if (specs != null) {
            var v = OfficialParsers.specVersions(specs);
            d.jlsVersions.addAll(v.get(0));
            d.jvmsVersions.addAll(v.get(1));
        }
        d.sources.add(new Source("specs", "Java 仕様書の索引 (JLS / JVMS)", specsUrl, !d.jvmsVersions.isEmpty(),
                d.jvmsVersions.size(), d.jvmsVersions.isEmpty() ? "取得できませんでした" : "JVMS se" + d.jvmsVersions.getFirst() + "〜se" + d.jvmsVersions.getLast()));

        // 2) JVMS の最新版 (新しい版から順に試す)
        var candidates = new ArrayList<Integer>(d.jvmsVersions.reversed());
        if (candidates.isEmpty()) candidates.add(25);
        String ch6 = null;
        String ch6Url = "";
        for (var n : candidates) {
            ch6Url = "https://docs.oracle.com/javase/specs/jvms/se" + n + "/html/jvms-6.html";
            progress.accept("JVMS se" + n + " 第 6 章 (命令) を取得中…");
            ch6 = get("jvms-6", ch6Url);
            if (ch6 != null) {
                d.jvmsUsed = n;
                break;
            }
        }
        if (ch6 != null) d.instructions.putAll(OfficialParsers.instructions(ch6));
        d.sources.add(new Source("jvms6", "JVMS 第 6 章 命令セット", ch6Url, !d.instructions.isEmpty(), d.instructions.size(),
                d.instructions.isEmpty() ? "取得できませんでした" : "命令 " + d.instructions.size() + " 個 (se" + d.jvmsUsed + ")"));

        var base = "https://docs.oracle.com/javase/specs/jvms/se" + (d.jvmsUsed == 0 ? 25 : d.jvmsUsed) + "/html/";
        progress.accept("JVMS 第 4 章 (class ファイルの形式) を取得中…");
        var ch4 = get("jvms-4", base + "jvms-4.html");
        var range = ch4 == null ? null : OfficialParsers.majorRange(ch4);
        if (range != null) {
            d.majorMin = range[0];
            d.majorMax = range[1];
        }
        d.sources.add(new Source("jvms4", "JVMS 第 4 章 class ファイル (major の範囲)", base + "jvms-4.html", range != null,
                range == null ? 0 : 1, range == null ? "取得できませんでした" : "major " + d.majorMin + "〜" + d.majorMax));

        progress.accept("JVMS 第 1 章 (版数表) を取得中…");
        var ch1 = get("jvms-1", base + "jvms-1.html");
        if (ch1 != null) d.classVersions.addAll(OfficialParsers.versionTable(ch1));
        d.sources.add(new Source("jvms1", "JVMS 表 1.2-A Java SE と major の対応", base + "jvms-1.html", !d.classVersions.isEmpty(),
                d.classVersions.size(), d.classVersions.isEmpty() ? "取得できませんでした" : d.classVersions.size() + " 行"));

        // 3) OpenJDK
        var ojUrl = "https://openjdk.org/projects/jdk/";
        progress.accept("OpenJDK のリリース一覧を取得中…");
        var oj = get("openjdk", ojUrl);
        if (oj != null) d.releases.addAll(OfficialParsers.releases(oj));
        d.sources.add(new Source("openjdk", "OpenJDK JDK プロジェクト (リリース一覧)", ojUrl, !d.releases.isEmpty(), d.releases.size(),
                d.releases.isEmpty() ? "取得できませんでした" : "GA " + d.latestGa() + " / 開発中 " + d.inDevelopment()));

        var wanted = new java.util.TreeSet<Integer>();
        if (d.latestGa() > 0) wanted.add(d.latestGa());
        if (d.inDevelopment() > 0) wanted.add(d.inDevelopment());
        for (var e : FEATURES) wanted.add(e.release());
        int jepPages = 0, jepCount = 0;
        for (var n : wanted) {
            progress.accept("JDK " + n + " の JEP 一覧を取得中…");
            var page = get("jdk-" + n, ojUrl + n + "/");
            if (page == null) continue;
            var list = OfficialParsers.jeps(page);
            d.jeps.put(n, list);
            jepPages++;
            jepCount += list.size();
        }
        d.sources.add(new Source("jeps", "OpenJDK 各リリースの JEP 一覧", ojUrl + "{N}/", jepPages > 0, jepCount,
                jepPages + " リリース分・JEP " + jepCount + " 件"));
        for (var e : FEATURES) {
            var list = d.jeps.getOrDefault(e.release(), List.of());
            var hit = list.stream().filter(j -> j.number() == e.jep()).findFirst().orElse(null);
            var ok = hit != null && hit.title().contains(e.keyword());
            d.featureJeps.add(new FeatureJep(e.feature(), e.release(), e.jep(), hit == null ? e.keyword() : hit.title(), ok));
        }

        // 4) Maven Central
        var mvnUrl = "https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/maven-metadata.xml";
        progress.accept("Maven 本体の最新版を取得中…");
        var mvn = get("maven", mvnUrl);
        if (mvn != null) {
            var md = OfficialParsers.mavenMetadata(mvn);
            d.mavenLatest = md.release().isEmpty() ? md.latest() : md.release();
            d.mavenLatestStable = OfficialParsers.latestStable(md.versions(), "3.9.0");
            d.mavenVersions = md.versions().size();
        }
        d.sources.add(new Source("maven", "Maven Central: apache-maven", mvnUrl, mvn != null, d.mavenVersions,
                mvn == null ? "取得できませんでした" : "最新 " + d.mavenLatest + " / 安定版 " + d.mavenLatestStable));

        int depOk = 0;
        var deps = facts == null ? List.<ProjectFacts.Dependency>of() : facts.dependencies.stream().filter(x -> !x.scope().equals("test")).toList();
        for (var dep : deps) {
            var url = "https://repo.maven.apache.org/maven2/" + dep.groupId().replace('.', '/') + "/" + dep.artifactId() + "/maven-metadata.xml";
            progress.accept(dep.artifactId() + " の最新版を取得中…");
            var xml = get("dep-" + dep.artifactId(), url);
            if (xml == null) continue;
            var md = OfficialParsers.mavenMetadata(xml);
            d.deps.add(new DepLatest(dep.groupId(), dep.artifactId(), dep.version(),
                    OfficialParsers.latestStable(md.versions(), dep.version()), md.release(), md.lastUpdated()));
            depOk++;
        }
        d.sources.add(new Source("deps", "Maven Central: 題材の依存の maven-metadata.xml",
                "https://repo.maven.apache.org/maven2/{groupId}/{artifactId}/maven-metadata.xml", depOk > 0, depOk,
                depOk + " / " + deps.size() + " 件"));

        // 5) java ランチャー
        int ga = d.latestGa() > 0 ? d.latestGa() : 25;
        var manUrl = "";
        for (var n : List.of(ga, 25)) {
            manUrl = "https://docs.oracle.com/en/java/javase/" + n + "/docs/specs/man/java.html";
            progress.accept("java コマンドの説明 (Java SE " + n + ") を取得中…");
            var man = get("java-man", manUrl);
            if (man == null) continue;
            var opts = OfficialParsers.javaOptions(man, JAVA_OPTIONS);
            if (opts.isEmpty()) continue;
            d.javaOptions.putAll(opts);
            d.javaManVersion = n;
            break;
        }
        d.sources.add(new Source("javaman", "java ランチャーのオプション (man ページ)", manUrl, !d.javaOptions.isEmpty(),
                d.javaOptions.size(), d.javaOptions.isEmpty() ? "取得できませんでした" : "Java SE " + d.javaManVersion + " の " + d.javaOptions.size() + " 項目"));

        progress.accept("取得完了 (" + d.okSources() + " / " + d.sources.size() + " 件)");
        return d;
    }
}
