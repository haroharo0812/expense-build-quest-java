package buildquest;

import buildquest.app.engine.Game;
import buildquest.core.facts.ProjectFacts;
import buildquest.core.facts.ProjectScanner;
import buildquest.core.game.GameProgress;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.stream.Stream;

/** テストで共有するもの (題材の場所・読んだ値・ゲーム)。 */
public final class TestSupport {
    private TestSupport() { }

    private static Path root;
    private static boolean rootSearched;
    private static ProjectFacts live;
    private static ProjectFacts snapshot;

    /** 題材フォルダ (無い PC では null。そのときは題材が要るテストを飛ばす)。 */
    public static synchronized Path subjectRoot() {
        if (!rootSearched) {
            rootSearched = true;
            root = ProjectScanner.locate(Path.of("").toAbsolutePath());
        }
        return root;
    }

    public static synchronized ProjectFacts liveFacts() {
        if (live == null) {
            var r = subjectRoot();
            try {
                live = r == null ? ProjectFacts.snapshot() : ProjectScanner.scan(r);
            } catch (IOException ex) {
                throw new RuntimeException(ex);
            }
        }
        return live;
    }

    public static synchronized ProjectFacts snapshotFacts() {
        if (snapshot == null) snapshot = ProjectFacts.snapshot();
        return snapshot;
    }

    /** 音なし・保存なしのゲーム (公式資料は同梱の控え)。 */
    public static Game game(ProjectFacts f) {
        return new Game(f, new GameProgress(), null, true, null);
    }

    public static Game game() {
        return game(liveFacts());
    }

    public static String resource(String name) throws IOException {
        try (var in = TestSupport.class.getResourceAsStream("/official/" + name)) {
            if (in == null) throw new IOException("テスト用の控えがありません: " + name);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** 題材の target\classes と target\lib を読む ClassLoader (題材のクラスを読むだけ。題材には書き込まない)。 */
    public static URLClassLoader subjectLoader() throws IOException {
        var r = subjectRoot();
        var urls = new ArrayList<URL>();
        urls.add(r.resolve("target/classes").toUri().toURL());
        var lib = r.resolve("target/lib");
        if (Files.isDirectory(lib))
            try (Stream<Path> s = Files.list(lib)) {
                for (var p : s.filter(x -> x.toString().endsWith(".jar")).toList()) urls.add(p.toUri().toURL());
            }
        return new URLClassLoader(urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader());
    }

    /** フォルダの「指紋」(ファイル数・合計サイズ・いちばん新しい更新時刻)。書き込んでいないことの確認用。 */
    public static String fingerprint(Path dir) throws IOException {
        long[] acc = new long[3];
        try (Stream<Path> s = Files.walk(dir)) {
            s.filter(p -> !p.toString().contains("\\.git\\") && !p.toString().contains("/.git/"))
                    .filter(Files::isRegularFile)
                    .forEach(p -> {
                        try {
                            acc[0]++;
                            acc[1] += Files.size(p);
                            acc[2] = Math.max(acc[2], Files.getLastModifiedTime(p).toMillis());
                        } catch (IOException ex) {
                            throw new RuntimeException(ex);
                        }
                    });
        }
        return acc[0] + "/" + acc[1] + "/" + acc[2];
    }
}
