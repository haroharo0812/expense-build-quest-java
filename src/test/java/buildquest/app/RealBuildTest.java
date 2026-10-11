package buildquest.app;

import buildquest.TestSupport;
import buildquest.app.scenes.RealBuildScene;
import buildquest.core.classfile.ClassFile;
import buildquest.core.classfile.Disassembler;
import buildquest.core.facts.RealBuild;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * 本物の mvn compile を一時フォルダで実行して成功し、できた .class を読めること。
 * 題材のフォルダには何も書き込まないこと。
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class RealBuildTest {

    static Path root() {
        var r = TestSupport.subjectRoot();
        assumeTrue(r != null, "題材フォルダが無い PC では飛ばす");
        assumeTrue(RealBuild.findMaven() != null, "Maven が無い PC では飛ばす");
        return r;
    }

    @Test
    @Order(1)
    void realMavenCompileSucceedsAndProducesReadableClasses() throws Exception {
        var r = root();
        var before = TestSupport.fingerprint(r);
        var log = new ArrayList<String>();
        var result = RealBuild.build(r, log::add, null);
        assertTrue(result.ok(), "mvn compile が失敗:\n" + String.join("\n", log.subList(Math.max(0, log.size() - 40), log.size())));
        assertTrue(log.stream().anyMatch(l -> l.contains("BUILD SUCCESS")));
        assertNotNull(result.classFile());
        var cf = ClassFile.parse(Files.readAllBytes(result.classFile()));
        assertEquals(69, cf.major);
        var verify = Disassembler.lines(cf, "verify");
        assertTrue(verify.stream().anyMatch(l -> l.contains("MessageDigest.isEqual")));
        assertEquals(before, TestSupport.fingerprint(r), "題材のフォルダに書き込んだ");
        assertTrue(result.classFile().startsWith(RealBuild.workDir()));
    }

    @Test
    @Order(2)
    void secondCompileIsIncremental() throws Exception {
        var r = root();
        assumeTrue(Files.isDirectory(RealBuild.workDir().resolve("target/classes")));
        var log = new ArrayList<String>();
        var result = RealBuild.build(r, log::add, null);
        assertTrue(result.ok());
        assertTrue(log.stream().anyMatch(l -> l.contains("Nothing to compile")), "2 回目は増分で飛ばすはず:\n" + String.join("\n", log));
        assertTrue(log.getFirst().contains("更新 0 ファイル"), log.getFirst());
    }

    @Test
    @Order(3)
    void sceneShowsTheFreshBytecode() throws Exception {
        root();
        var cls = RealBuild.workDir().resolve("target/classes/kikan/core/services/PasswordHasher.class");
        assumeTrue(Files.isRegularFile(cls));
        var game = TestSupport.game();
        var rb = new RealBuildScene(game);
        rb.injectForShots(java.util.List.of("[INFO] BUILD SUCCESS"), RealBuildScene.State.SUCCEEDED, cls, 1234);
        rb.toggleBytecode();
        assertTrue(rb.showingBytecode());
        assertTrue(rb.bytecode().stream().anyMatch(l -> l.contains("invokestatic")));
        rb.moveCursor(3);
        rb.draw(new buildquest.app.engine.PixelCanvas());
    }

    @Test
    void prepareCopiesOnlyChangedFiles(@TempDir Path dir) throws Exception {
        var src = dir.resolve("src");
        Files.createDirectories(src.resolve("src/main/java/a"));
        Files.writeString(src.resolve("pom.xml"), "<project/>");
        Files.writeString(src.resolve("src/main/java/a/A.java"), "class A {}");
        var work = dir.resolve("work");
        assertEquals(2, RealBuild.prepare(src, work));
        assertEquals(0, RealBuild.prepare(src, work));
        Files.delete(src.resolve("src/main/java/a/A.java"));
        Files.writeString(src.resolve("src/main/java/a/B.java"), "class B {}");
        assertEquals(1, RealBuild.prepare(src, work));
        assertFalse(Files.exists(work.resolve("src/main/java/a/A.java")), "題材から消えたファイルは写しからも消す");
    }
}
