package buildquest.core;

import buildquest.TestSupport;
import buildquest.core.facts.ProjectFacts;
import buildquest.core.facts.ProjectScanner;
import buildquest.core.json.Json;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** 題材 (expense-accounting-java) の読み取りと、同梱の控え。 */
class ScannerTest {

    static Path root() {
        var r = TestSupport.subjectRoot();
        assumeTrue(r != null, "題材フォルダが無い PC では飛ばす");
        return r;
    }

    @Test
    void locateFindsTheSubject() {
        var r = root();
        assertTrue(ProjectScanner.isRoot(r));
        assertEquals("expense-accounting-java", r.getFileName().toString());
    }

    @Test
    void countsJavaFilesPerPackage() throws Exception {
        var r = root();
        var f = TestSupport.liveFacts();
        long files;
        try (Stream<Path> s = Files.walk(r.resolve("src/main/java"))) {
            files = s.filter(p -> p.toString().endsWith(".java")).count();
        }
        assertEquals(files, f.totalFiles());
        assertTrue(f.packages.size() >= 5);
        assertNotNull(f.find("kikan.core.services"));
        assertTrue(f.totalLines() > 10_000);
        assertTrue(f.testFiles > 0);
        assertTrue(f.feature("record") > 0 && f.feature("textBlock") > 0 && f.feature("var") > 0);
    }

    @Test
    void readsPom() {
        root();
        var f = TestSupport.liveFacts();
        assertEquals("25", f.release);
        assertEquals("workflow-kikan", f.finalName);
        assertTrue(f.dependencies.stream().anyMatch(d -> d.artifactId().equals("mssql-jdbc") && d.version().endsWith(".jre11")),
                "${mssql.version} が解決されている");
        assertTrue(f.dependencies.stream().anyMatch(d -> d.scope().equals("test")));
        assertTrue(f.plugins.stream().anyMatch(p -> p.startsWith("maven-compiler-plugin ")));
    }

    @Test
    void libJarsAndDependencyTree() {
        root();
        var f = TestSupport.liveFacts();
        assertFalse(f.libJars.isEmpty());
        assertTrue(f.depTree.contains(new ProjectFacts.Edge("HikariCP", "slf4j-api")), f.depTree.toString());
        assertTrue(f.depTree.contains(new ProjectFacts.Edge("jackson-databind", "jackson-core")));
        // 直接の依存と芋づるの合計が lib の JAR の数と同じ
        assertEquals(f.libJars.size(), f.depTree.size());
        assertTrue(f.optionalOfMssql > 0, "mssql-jdbc の pom の optional");
    }

    @Test
    void classFilesAndJar() throws Exception {
        var r = root();
        var f = TestSupport.liveFacts();
        assumeTrue(Files.isDirectory(r.resolve("target/classes")));
        long n;
        try (Stream<Path> s = Files.walk(r.resolve("target/classes"))) {
            n = s.filter(p -> p.toString().endsWith(".class")).count();
        }
        assertEquals(n, f.classFiles);
        assertTrue(f.innerClasses > 0 && f.innerClasses < f.classFiles);
        assertEquals(69, f.majorVersion);
        assertTrue(f.compilerMade.get("lambdaMethods") > 0);
        assertTrue(f.compilerMade.get("concatBootstraps") > 0);
        if (!f.jarName.isEmpty()) assertEquals("kikan.app.Program", f.jarMainClass);
    }

    @Test
    void databaseScripts() {
        root();
        var f = TestSupport.liveFacts();
        assertTrue(f.sqlFiles > 0);
        assertTrue(f.tables > 50, "テーブル " + f.tables);
        assertTrue(f.views >= 0);
    }

    @Test
    void sampleSourceIsTheRealPasswordHasher() {
        root();
        var f = TestSupport.liveFacts();
        assertEquals("package kikan.core.services;", f.sampleSource.getFirst());
        assertTrue(f.sampleSource.stream().anyMatch(l -> l.contains("public static final int Iterations = 100_000;")));
        assertTrue(f.sampleSource.getLast().strip().equals("}"));
        assertTrue(f.bc("src.verify").getFirst().startsWith("public static boolean verify("));
    }

    @Test
    void scanningDoesNotWriteIntoTheSubject() throws Exception {
        var r = root();
        var before = TestSupport.fingerprint(r);
        ProjectScanner.scan(r);
        assertEquals(before, TestSupport.fingerprint(r));
    }

    @Test
    void snapshotLoadsAndMatchesTheShapeOfALiveScan() {
        var s = ProjectFacts.snapshot();
        assertFalse(s.live);
        assertTrue(s.totalFiles() > 0 && s.classFiles > 0 && s.tables > 0);
        assertFalse(s.bc("verify").isEmpty());
        assertTrue(s.sourceRoot.startsWith("%USERPROFILE%") || !s.sourceRoot.contains("Users"), "控えに利用者名を残さない");
        var r = TestSupport.subjectRoot();
        if (r != null) {
            var live = TestSupport.liveFacts();
            assertEquals(live.packages.stream().map(ProjectFacts.PackageInfo::name).toList(),
                    s.packages.stream().map(ProjectFacts.PackageInfo::name).toList(), "控えが古い (--dump-snapshot で作り直す)");
        }
    }

    @Test
    void factsJsonRoundTrip() {
        var f = TestSupport.liveFacts();
        var back = ProjectFacts.fromJson(Json.obj(Json.parse(Json.write(f.toJson()))));
        assertEquals(f.totalFiles(), back.totalFiles());
        assertEquals(f.bc("verify"), back.bc("verify"));
        assertEquals(f.note("concat.recipe"), back.note("concat.recipe"));
        assertEquals(f.depTree, back.depTree);
        assertEquals(f.features, back.features);
    }

    @Test
    void placeholdersAreFilled() {
        var f = TestSupport.liveFacts();
        var text = f.fill("{files} / {lines} / {major} / {jars} / {pbkdf2ms}", java.util.Map.of("pbkdf2ms", "99"));
        assertFalse(text.contains("{"), text);
        assertTrue(text.endsWith("/ 99"));
    }

    @Test
    void countLinesLikeAnEditor() {
        assertEquals(0, ProjectScanner.countLines(""));
        assertEquals(1, ProjectScanner.countLines("a"));
        assertEquals(2, ProjectScanner.countLines("a\nb\n"));
        assertEquals(3, ProjectScanner.countLines("a\r\nb\r\nc"));
    }
}
