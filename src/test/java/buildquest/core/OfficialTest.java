package buildquest.core;

import buildquest.TestSupport;
import buildquest.core.classfile.Opcodes;
import buildquest.core.json.Json;
import buildquest.core.official.OfficialData;
import buildquest.core.official.OfficialFetcher;
import buildquest.core.official.OfficialParsers;
import buildquest.core.official.OfficialStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * 公式ページのパーサー。src/test/resources/official に、2026-10-11 に実際に取得したページを控えとして置き、
 * それを読んで確かめる (ネットが無くても通る)。
 */
class OfficialTest {

    @Test
    void specsIndexListsJlsAndJvmsVersions() throws Exception {
        var v = OfficialParsers.specVersions(TestSupport.resource("specs.html"));
        assertTrue(v.get(0).contains(25) && v.get(1).contains(25));
        assertEquals(27, (int) v.get(1).getLast(), "2026-10 時点の JVMS の最新は se27");
        assertEquals(7, (int) v.get(1).getFirst());
    }

    @Test
    void jvmsChapter6HasAllInstructions() throws Exception {
        var map = OfficialParsers.instructions(TestSupport.resource("jvms-6.html"));
        assertEquals(202, map.size());
        var aload0 = map.get("aload_0");
        assertEquals(42, aload0.opcode());
        assertEquals("aload_<n>", aload0.section());
        assertEquals("jvms-6.5.aload_n", aload0.anchor());
        assertEquals("Load reference from local variable", aload0.operation());
        assertEquals("Invoke a dynamically-computed call site", map.get("invokedynamic").operation());
        assertFalse(map.get("ifnull").description().contains(" ."), "タグを消した跡の空白が残らない");
        for (var in : map.values()) assertFalse(in.operation().isEmpty() || in.description().isEmpty(), in.mnemonic());
    }

    /** 自作の命令表 (Opcodes) の 0〜201 番が、公式の番号と名前に一致する。 */
    @Test
    void ownOpcodeTableAgreesWithTheOfficialSpec() throws Exception {
        var map = OfficialParsers.instructions(TestSupport.resource("jvms-6.html"));
        for (int op = 0; op < 202; op++) {
            var in = map.get(Opcodes.NAMES[op]);
            assertNotNull(in, "公式に無い名前: " + Opcodes.NAMES[op]);
            assertEquals(op, in.opcode(), Opcodes.NAMES[op]);
        }
    }

    @Test
    void jvmsChapter4MajorRange() throws Exception {
        assertArrayEquals(new int[] {45, 71}, OfficialParsers.majorRange(TestSupport.resource("jvms-4.html")));
    }

    @Test
    void jvmsTable12AMapsJava25ToMajor69() throws Exception {
        var rows = OfficialParsers.versionTable(TestSupport.resource("jvms-1.html"));
        assertTrue(rows.size() >= 28);
        var d = new OfficialData();
        d.classVersions.addAll(rows);
        assertEquals("25", d.javaSeOfMajor(69));
        assertEquals("1.0.2", rows.getFirst().javaSe());
        assertEquals(45, rows.getFirst().latest());
    }

    @Test
    void openJdkReleases() throws Exception {
        var rel = OfficialParsers.releases(TestSupport.resource("openjdk.html"));
        var d = new OfficialData();
        d.releases.addAll(rel);
        assertEquals(27, d.latestGa());
        assertEquals(28, d.inDevelopment());
        assertTrue(rel.stream().anyMatch(r -> r.version() == 25 && r.status().equals("GA 2025/09/16")));
    }

    @Test
    void jepListsOfNewAndOldPageFormats() throws Exception {
        var j16 = OfficialParsers.jeps(TestSupport.resource("jdk-16.html"));
        assertTrue(j16.contains(new OfficialData.Jep(395, "Records")));
        assertTrue(j16.stream().anyMatch(j -> j.number() == 394 && j.title().startsWith("Pattern Matching for instanceof")));
        var j10 = OfficialParsers.jeps(TestSupport.resource("jdk-10.html"));
        assertTrue(j10.stream().anyMatch(j -> j.number() == 286 && j.title().contains("Local-Variable Type")), "JDK 10 の古い書き方");
        for (var e : OfficialFetcher.FEATURES) {
            var list = OfficialParsers.jeps(TestSupport.resource("jdk-" + e.release() + ".html"));
            assertTrue(list.stream().anyMatch(j -> j.number() == e.jep() && j.title().contains(e.keyword())), e.feature());
        }
    }

    @Test
    void mavenMetadataAndStableVersions() throws Exception {
        var md = OfficialParsers.mavenMetadata(TestSupport.resource("maven.xml"));
        assertTrue(md.versions().size() > 50);
        assertTrue(md.versions().contains("3.9.16"));
        var stable = OfficialParsers.latestStable(md.versions(), "3.9.16");
        assertFalse(stable.contains("rc") || stable.contains("alpha"));
        assertTrue(OfficialParsers.compareVersions(stable, "3.9.16") >= 0);
        var ms = OfficialParsers.mavenMetadata(TestSupport.resource("dep-mssql-jdbc.xml"));
        assertTrue(OfficialParsers.latestStable(ms.versions(), "13.6.0.jre11").endsWith(".jre11"), "同じ系統 (jre11) から選ぶ");
        assertTrue(OfficialParsers.compareVersions("3.10.0", "3.9.16") > 0);
        assertEquals(0, OfficialParsers.compareVersions("1.2", "1.2.0"));
    }

    @Test
    void javaLauncherOptions() throws Exception {
        var opts = OfficialParsers.javaOptions(TestSupport.resource("java-man.html"), OfficialFetcher.JAVA_OPTIONS);
        assertTrue(opts.get("--add-modules").startsWith("Specifies the root modules"), opts.get("--add-modules"));
        assertTrue(opts.get("-Xint").contains("interpreted-only"));
        assertTrue(opts.get("-XX:-TieredCompilation").contains("tiered compilation"));
        assertTrue(opts.get("--enable-native-access").startsWith("Native access"));
    }

    @Test
    void textDecodesEntitiesAndDropsInlineTags() {
        assertEquals("a < b & §2.6", OfficialParsers.text("a &lt; b &amp; <a href=\"x\">&sect;2.6</a>"));
        assertEquals("objectref is pushed", OfficialParsers.text("<span class=\"emphasis\"><em>objectref</em></span> is\n pushed"));
    }

    @Test
    void bundledCopyLoads() {
        var d = OfficialStore.bundled();
        assertEquals("bundled", d.origin);
        assertEquals(202, d.instructions.size());
        assertFalse(d.fetchedAt.isEmpty());
        assertTrue(d.okSources() >= 8, "同梱の控えは取得元 9 件のうち 8 件以上が成功したもの");
        assertTrue(d.featureJeps.stream().allMatch(OfficialData.FeatureJep::confirmed));
    }

    @Test
    void officialDataJsonRoundTrip() {
        var d = OfficialStore.bundled();
        var back = OfficialData.fromJson(Json.obj(Json.parse(Json.write(d.toJson()))));
        assertEquals(d.instructions, back.instructions);
        assertEquals(d.classVersions, back.classVersions);
        assertEquals(d.jeps, back.jeps);
        assertEquals(d.deps, back.deps);
        assertEquals(d.javaOptions, back.javaOptions);
    }

    @Test
    void diffFindsChanges() {
        var a = OfficialStore.bundled();
        var b = OfficialData.fromJson(Json.obj(Json.parse(Json.write(a.toJson()))));
        assertEquals(List.of("前回から変わったところはありません。"), OfficialStore.diff(a, b));
        b.releases.addFirst(new OfficialData.Release(29, "in development"));
        b.releases.replaceAll(r -> r.version() == 28 ? new OfficialData.Release(28, "GA 2027/03/16") : r);
        b.mavenLatestStable = "9.9.9";
        var in = b.instructions.get("nop");
        b.instructions.put("nop", new OfficialData.Instruction("nop", 0, in.section(), in.anchor(), "Do nothing at all", in.description()));
        var diff = OfficialStore.diff(a, b);
        assertTrue(diff.contains("JDK の最新 GA: 27 → 28"), diff.toString());
        assertTrue(diff.contains("開発中の JDK: 28 → 29"));
        assertTrue(diff.stream().anyMatch(s -> s.startsWith("Maven の最新安定版")));
        assertTrue(diff.stream().anyMatch(s -> s.startsWith("説明が変わった命令: 1 個 (nop)")));
        assertEquals("比べる前回の取得結果がありません。", OfficialStore.diff(null, b).getFirst());
    }

    @Test
    void storeSavesAndKeepsThePrevious(@TempDir Path dir) throws Exception {
        assertEquals("bundled", OfficialStore.load(dir).origin, "何も無ければ同梱の控え");
        var a = OfficialStore.bundled();
        a.fetchedAt = "A";
        OfficialStore.save(dir, a);
        var b = OfficialStore.bundled();
        b.fetchedAt = "B";
        OfficialStore.save(dir, b);
        var cur = OfficialStore.load(dir);
        assertEquals("cache", cur.origin);
        assertEquals("B", cur.fetchedAt);
        assertEquals("A", OfficialStore.previous(dir).fetchedAt);
    }

    /** ネットにつながる PC では、本当に公式サイトから索引を取れる (つながらなければ飛ばす)。 */
    @Test
    void liveFetchOfTheSpecsIndex() throws Exception {
        var html = new java.util.concurrent.atomic.AtomicReference<String>();
        try {
            var client = java.net.http.HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(8)).build();
            var res = client.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create("https://docs.oracle.com/javase/specs/"))
                    .timeout(java.time.Duration.ofSeconds(15)).build(), java.net.http.HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() == 200) html.set(res.body());
        } catch (Exception ex) {
            // つながらない
        }
        assumeTrue(html.get() != null, "ネットにつながらないので飛ばす");
        var v = OfficialParsers.specVersions(html.get());
        assertTrue(v.get(1).getLast() >= 27);
    }
}
