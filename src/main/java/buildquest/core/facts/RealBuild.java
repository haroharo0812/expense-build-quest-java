package buildquest.core.facts;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * 題材を、この PC の Maven で本当にコンパイルする (「本物のビルドを見る」)。
 *
 * 題材のフォルダには何も書かない。pom.xml と src\main を %TEMP%\BuildQuestJava\work に写し、
 * そこで mvn -o -B compile を動かす (オフラインで失敗したらオンラインでもう一度)。
 * 写すときは中身が同じファイルを触らないので、2 回目は Maven の「Nothing to compile」が見られる。
 */
public final class RealBuild {
    private RealBuild() { }

    public static Path workDir() {
        return Path.of(System.getProperty("java.io.tmpdir"), "BuildQuestJava", "work");
    }

    /** mvn.cmd の場所 (MAVEN_HOME → M2_HOME → PATH)。見つからなければ null。 */
    public static Path findMaven() {
        for (var env : List.of("MAVEN_HOME", "M2_HOME")) {
            var home = System.getenv(env);
            if (home != null) {
                var p = Path.of(home, "bin", "mvn.cmd");
                if (Files.isRegularFile(p)) return p;
            }
        }
        var path = System.getenv("PATH");
        if (path != null)
            for (var dir : path.split(java.io.File.pathSeparator)) {
                try {
                    var p = Path.of(dir.strip(), "mvn.cmd");
                    if (Files.isRegularFile(p)) return p;
                } catch (Exception ex) {
                    // 変な PATH は飛ばす
                }
            }
        return null;
    }

    /**
     * pom.xml と src\main を work に写す。大きさと更新日時が同じファイルは写さない。
     * 題材から消えたファイルは work からも消す。戻り値は写したファイルの数。
     */
    public static int prepare(Path root, Path work) throws IOException {
        Files.createDirectories(work);
        int copied = 0;
        if (copyIfChanged(root.resolve("pom.xml"), work.resolve("pom.xml"))) copied++;
        var srcRoot = root.resolve("src").resolve("main");
        var dstRoot = work.resolve("src").resolve("main");
        var seen = new HashSet<Path>();
        try (Stream<Path> s = Files.walk(srcRoot)) {
            for (var p : s.filter(Files::isRegularFile).toList()) {
                var rel = srcRoot.relativize(p);
                seen.add(rel);
                if (copyIfChanged(p, dstRoot.resolve(rel.toString()))) copied++;
            }
        }
        if (Files.isDirectory(dstRoot)) {
            var stale = new ArrayList<Path>();
            Files.walkFileTree(dstRoot, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    if (!seen.contains(dstRoot.relativize(file))) stale.add(file);
                    return FileVisitResult.CONTINUE;
                }
            });
            for (var p : stale) Files.deleteIfExists(p);
        }
        return copied;
    }

    static boolean copyIfChanged(Path from, Path to) throws IOException {
        if (Files.isRegularFile(to) && Files.size(to) == Files.size(from)
                && Files.getLastModifiedTime(to).equals(Files.getLastModifiedTime(from))) return false;
        Files.createDirectories(to.getParent());
        Files.copy(from, to, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
        return true;
    }

    /** mvn を動かす。出力は 1 行ずつ sink へ。戻り値は終了コード (起動できなければ -1)。 */
    public static int runMaven(Path mvn, Path work, boolean offline, Consumer<String> sink, List<Process> holder) {
        var cmd = new ArrayList<String>();
        cmd.add("cmd.exe");
        cmd.add("/c");
        cmd.add(mvn.toString());
        if (offline) cmd.add("-o");
        cmd.add("-B");
        cmd.add("compile");
        cmd.add("-f");
        cmd.add(work.resolve("pom.xml").toString());
        var pb = new ProcessBuilder(cmd).directory(work.toFile()).redirectErrorStream(true);
        var opts = System.getenv("MAVEN_OPTS");
        pb.environment().put("MAVEN_OPTS", (opts == null ? "" : opts + " ") + "-Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8");
        var javaHome = System.getenv("JAVA_HOME");
        if (javaHome == null || javaHome.isBlank()) {
            // jpackage の実行環境から起動したとき、JAVA_HOME が無ければ同梱の runtime を渡す (javac が無いので失敗はする)
            pb.environment().put("JAVA_HOME", System.getProperty("java.home"));
        }
        try {
            var p = pb.start();
            if (holder != null) holder.add(p);
            try (var r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) sink.accept(line);
            }
            return p.waitFor();
        } catch (IOException ex) {
            sink.accept("mvn を起動できませんでした: " + ex.getMessage());
            return -1;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return -1;
        }
    }

    /** 結果。classFile はできた PasswordHasher.class (無ければ null)。 */
    public record Result(int exitCode, boolean usedOnline, Path classFile, long millis) {
        public boolean ok() {
            return exitCode == 0;
        }
    }

    /** 写す → オフラインでコンパイル → 失敗したらオンラインでもう一度。 */
    public static Result build(Path root, Consumer<String> sink, List<Process> holder) {
        long t0 = System.nanoTime();
        var mvn = findMaven();
        if (mvn == null) {
            sink.accept("mvn.cmd が見つかりません (MAVEN_HOME か PATH を確かめてください)");
            return new Result(-1, false, null, 0);
        }
        var work = workDir();
        try {
            int n = prepare(root, work);
            sink.accept("題材の pom.xml と src\\main を %TEMP%\\BuildQuestJava\\work に写しました (更新 " + n + " ファイル)");
        } catch (IOException ex) {
            sink.accept("写せませんでした: " + ex.getMessage());
            return new Result(-1, false, null, 0);
        }
        sink.accept("> mvn -o -B compile");
        int code = runMaven(mvn, work, true, sink, holder);
        boolean online = false;
        if (code != 0) {
            sink.accept("> オフラインで失敗したので、オンラインでもう一度: mvn -B compile");
            code = runMaven(mvn, work, false, sink, holder);
            online = true;
        }
        var cls = work.resolve("target/classes").resolve(ProjectScanner.HASHER_CLASS);
        return new Result(code, online, code == 0 && Files.isRegularFile(cls) ? cls : null, (System.nanoTime() - t0) / 1_000_000);
    }
}
