package buildquest;

import buildquest.app.GameFrame;
import buildquest.app.Shots;
import buildquest.app.engine.Game;
import buildquest.core.facts.ProjectScanner;
import buildquest.core.game.GameProgress;
import buildquest.core.json.Json;
import buildquest.core.official.OfficialFetcher;
import buildquest.core.official.OfficialStore;

import javax.swing.SwingUtilities;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 起動の入口。引数:
 *   --shots &lt;フォルダ&gt;         全画面を PNG に書き出して終了 (窓は開かない)。--realbuild を付けると本物のビルドも撮る
 *   --source &lt;フォルダ&gt;        題材 (expense-accounting-java) の場所を指定
 *   --dump-snapshot &lt;ファイル&gt;  題材を読んだ値を控え (JSON) に書き出す
 *   --fetch-official &lt;ファイル&gt; 公式サイトから取得した結果を JSON に書き出す (同梱の控えを作り直す)
 */
public final class Main {
    private Main() { }

    public static void main(String[] args) throws Exception {
        var source = arg(args, "--source");
        var root = source != null ? Path.of(source) : null;

        var dump = arg(args, "--dump-snapshot");
        if (dump != null) {
            var r = root != null ? root : ProjectScanner.locate(ProjectScanner.appLocation());
            if (r == null) {
                System.err.println("題材フォルダが見つかりません");
                System.exit(1);
            }
            var f = ProjectScanner.scan(r);
            Files.writeString(Path.of(dump), Json.write(f.toJson()), StandardCharsets.UTF_8);
            System.out.println("控えを書き出しました: " + dump + " (" + f.totalFiles() + " ファイル)");
            return;
        }

        var icon = arg(args, "--make-icon");
        if (icon != null) {
            IconMaker.write(Path.of(icon));
            System.out.println("アイコンを書き出しました: " + icon);
            return;
        }

        var facts = ProjectScanner.loadOrSnapshot(root);

        var official = arg(args, "--fetch-official");
        if (official != null) {
            var raw = arg(args, "--raw");
            var d = new OfficialFetcher(raw == null ? null : Path.of(raw), System.out::println).fetchAll(facts);
            d.origin = "bundled";
            Files.writeString(Path.of(official), Json.write(d.toJson()), StandardCharsets.UTF_8);
            System.out.println("公式資料を書き出しました: " + official);
            return;
        }

        var shots = arg(args, "--shots");
        if (shots != null) {
            boolean real = java.util.Arrays.asList(args).contains("--realbuild");
            int count = Shots.run(Path.of(shots).toAbsolutePath(), facts, 2, real);
            System.out.println(count + " 枚を保存しました: " + shots);
            System.exit(0);
            return;
        }

        var path = GameProgress.defaultPath();
        var game = new Game(facts, GameProgress.load(path), path, false, OfficialStore.defaultDir());
        SwingUtilities.invokeLater(() -> {
            var frame = new GameFrame(game);
            frame.setVisible(true);
        });
    }

    static String arg(String[] args, String name) {
        for (int i = 0; i + 1 < args.length; i++)
            if (args[i].equals(name)) return args[i + 1];
        return null;
    }

    /** 控えを作り直すときの説明 (README と同じ)。 */
    public static final String HOW_TO_REFRESH =
            "java -cp target\\classes buildquest.Main --dump-snapshot src\\main\\resources\\buildquest\\snapshot.json";
}
