package buildquest.core.content;

import buildquest.core.content.Models.Beat;
import buildquest.core.content.Models.Phase;
import buildquest.core.content.Models.QuizQuestion;
import buildquest.core.content.Models.Stage;
import buildquest.core.content.Models.Term;

import java.util.List;

/**
 * 全 8 ステージの台本。scene はアニメーションの種類 (app 側の StageArt が描く)。
 * 台詞は 1 コマ 3 行 (全角 29 文字 × 3 行) に収まる長さにしてある (テストで確かめる)。
 * 内容は expense-accounting-java の実装・README・pom.xml・build.ps1 に合わせている。
 */
public final class StageCatalog {
    private StageCatalog() { }

    public static final String HAKASE = "ハカセ";
    public static final String MAVEN = "Maven";
    public static final String JAVAC = "javac";
    public static final String JVM = "JVM";
    public static final String JIT = "JIT";
    public static final String SQLSERVER = "SQL Server";

    public static final List<Stage> ALL = build();

    public static Stage get(int no) {
        for (var s : ALL)
            if (s.no() == no) return s;
        throw new IllegalArgumentException("ステージがありません: " + no);
    }

    private static Beat b(String scene, String speaker, String text) {
        return new Beat(scene, speaker, text);
    }

    private static QuizQuestion q(String question, String a, String b, String c, String explanation) {
        return new QuizQuestion(question, List.of(a, b, c), 0, explanation);
    }

    private static Term t(int stage, String word, String desc) {
        return new Term(word, desc, stage);
    }

    private static List<Stage> build() {
        final String H = HAKASE;
        return List.of(
            new Stage(1, "ソースコードの誕生", "ソースの森", Phase.SOURCE,
                "プログラムの元になるソースコードと、その置き場所を知る",
                List.of(
                    b("s1_town", H, "ようこそ。ここは『ワークフロー型基幹システム (Java版)』の中の世界じゃ。C# 版と同じ仕事を Java 25 でこなすプログラムじゃよ。"),
                    b("s1_generate", H, "始まりは言葉じゃ。『C# 版と同じ画面・計算を Java で』──移植の決まり (PORTING.md) を AI に渡して、ソースを生成した。"),
                    b("s1_editor", H, "生まれたのは人が読めるテキスト＝ソースコード。拡張子 .java が Java のソースじゃ。映っておるのは本物の PasswordHasher.java。"),
                    b("s1_editor", H, "AI が生成したソースも、人が手で書いたソースも、ここから先の扱いは同じ。そしてコンピューターは、まだこれを実行できん。"),
                    b("s1_tree", H, "ソースは {pkgs} 個のパッケージに分かれ、合計 {files} ファイル・{lines} 行。ほかにテストが {testfiles} ファイル。({source}から数えた)"),
                    b("s1_package", H, "Java ではパッケージ名とフォルダが対応する。package kikan.core.services; のファイルは kikan\\core\\services に置く決まりじゃ。"),
                    b("s1_layers", H, "app は画面 (Swing)、core は業務ロジック、その奥に SQL Server。画面は core を呼び、core が JDBC でデータベースと話す。"),
                    b("s1_pom", H, "設計図は pom.xml。何を作るか (jar)、どの版の Java 向けに翻訳するか (release {release})、何に頼るか (依存) が書いてある。"),
                    b("s1_features", H, "新しめの書き方も多い。record が {records} 個、テキストブロックが {textblocks} 個。どれも JEP という提案を経て Java に入った。")),
                List.of(
                    q("Java のソースコードのファイル拡張子は？", ".java", ".class", ".jar",
                        ".java は人が読めるテキスト。.class や .jar はビルドした結果としてできるファイルじゃ。"),
                    q("package kikan.core.services; のファイルを置く場所は？", "kikan\\core\\services", "どこでもよい", "pom.xml の中",
                        "パッケージ名の . をフォルダの区切りに読み替えた場所に置く決まりじゃ。"),
                    q("pom.xml に書かれていないものは？", "申請データそのもの", "依存するライブラリ", "翻訳先の Java の版",
                        "申請データは動いている間に SQL Server へ入るもの。pom.xml は『作り方』だけを書く。")),
                List.of(
                    t(1, "ソースコード", "人が読み書きできるプログラムの文章。Java なら .java ファイル。そのままでは実行できない。"),
                    t(1, "コード生成", "要件を言葉で伝え、AI にソースコードを書かせること。できたソースは人が書いたものと同じ手順でビルドする。"),
                    t(1, "パッケージ", "クラスを入れる名前の箱 (kikan.core.services など)。名前の . がフォルダの区切りに対応する。"),
                    t(1, "pom.xml", "Maven の設計図。何を作るか・Java の版・依存ライブラリ・プラグインを XML で書く。"),
                    t(1, "JEP", "JDK Enhancement Proposal。Java に新しい機能を入れるための提案書。record や var も JEP を経て入った。"))),

            new Stage(2, "材料あつめ", "部品の港", Phase.BUILD,
                "ビルドの段取りと、外部の部品の取り寄せを知る",
                List.of(
                    b("s2_terminal", H, "組み立ての号令はコマンド1つ、mvn package。IDE のビルドボタンも、裏では同じように javac や Maven を動かしておる。"),
                    b("s2_lifecycle", MAVEN, "わたしは Maven。決まった順番＝ライフサイクルで進める。package を頼まれても、validate → compile → test を必ず先に通る。"),
                    b("s2_central", H, "core は外の部品も使う。mssql-jdbc・HikariCP・jackson-databind…。Maven Central から取り寄せ、PC の倉庫 .m2 に置く。"),
                    b("s2_transitive", H, "直接頼んだのは {direct} 個でも、その部品が頼る部品も芋づる式にそろえる。target\\lib に並んだ JAR は {jars} 個じゃ。"),
                    b("s2_incremental", MAVEN, "何も変わっていなければ『Nothing to compile』で翻訳を飛ばす。1 つでも変われば、この版のプラグインはまとめて翻訳し直す。")),
                List.of(
                    q("mvn package を実行すると compile の段は？", "package の前に必ず通る", "飛ばされる", "package の後で行う",
                        "ライフサイクルは順番どおり。package を頼めば validate → compile → test を先に通る。"),
                    q("取り寄せた部品を Maven が置く場所は？", "ユーザーフォルダの .m2", "Windows のフォルダ", "SQL Server の中",
                        "置き場所は .m2\\repository。2 回目からは手元の部品を使うので、取り寄せは要らん。"),
                    q("直接は頼んでいない slf4j-api が target\\lib にあるのはなぜ？", "HikariCP が頼っているから", "Maven のおまけ", "テストで使うから",
                        "芋づる式 (推移的) の依存じゃ。HikariCP の pom に slf4j-api が書いてある。")),
                List.of(
                    t(2, "Maven", "Java のビルドを取り仕切る道具。pom.xml を読み、決まった順番で翻訳・テスト・JAR 作りを進める。"),
                    t(2, "ライフサイクル", "validate → compile → test → package … と決まったビルドの段の並び。後ろの段を頼むと前の段も通る。"),
                    t(2, "Maven Central", "Java の部品 (ライブラリ) を配る公式の倉庫。repo.maven.apache.org から取り寄せる。"),
                    t(2, "ローカルリポジトリ", "取り寄せた部品を PC に置いておく倉庫 (ユーザーフォルダの .m2\\repository)。"),
                    t(2, "推移的依存", "頼んだ部品がさらに頼っている部品。Maven が芋づる式にそろえる。optional やテスト用は除く。"),
                    t(2, "増分コンパイル", "変更が無ければ翻訳を飛ばして速くする仕組み。maven-compiler-plugin は変更を見つけるとまとめて翻訳し直す。"))),

            new Stage(3, "翻訳工場", "コンパイル工場", Phase.BUILD,
                "javac がソースをバイトコード (.class) に変える流れを知る",
                List.of(
                    b("s3_lexer", JAVAC, "わたしは Java コンパイラ javac。まず文字の並びを、意味のある最小単位＝トークンに切り分ける。これが字句解析だ。"),
                    b("s3_lexer", JAVAC, "public・static・final・int はキーワード、Iterations は識別子、100_000 は数値、= と ; は記号。空白は区切りにすぎない。"),
                    b("s3_tree", JAVAC, "トークンを文法に当てはめると構文木になる。『int 型の定数 Iterations を 100000 で初期化』という形が見えてきた。"),
                    b("s3_semantic", JAVAC, "次は意味解析。名前が何を指すか、型が合っているかを確かめる。PasswordHasher.verify は合格だ。"),
                    b("s3_error", JAVAC, "もし String s = 1; と書けば『不適合な型: intをStringに変換できません』。エラーが1つでもあれば .class は作られない。"),
                    b("s3_bytecode", JAVAC, "合格したら .class ファイルに書き出す。先頭には CAFEBABE の印と、版 {major}.0 (Java {release} 向け) が刻まれる。"),
                    b("s3_bytecode", JAVAC, "中身は JVM 用の命令＝バイトコード。これは verify のバイトコード ({bc})。CPU の種類に依存しない命令の列だ。"),
                    b("s3_inline", JAVAC, "derive には Iterations の名前が無く、ldc 100000 と数そのものが入る。static final の定数は、わたしが値を直接埋め込むのだ。"),
                    b("s3_indy", JAVAC, "AuthService.login の文字列の + は invokedynamic に化ける。定数の 5 はレシピに焼き込み、◆の所だけ実行時に差し込む。"),
                    b("s3_lambda", JAVAC, "ラムダ式 r -> {…} は lambda$login$0 という隠しメソッドになる。invokedynamic と LambdaMetafactory が実行時に結び付ける。"),
                    b("s3_output", H, "target\\classes の .class は {classes} 個。.java より多いのは、入れ子のクラスや record が別ファイルになるから ($ 付き {inner} 個)。")),
                List.of(
                    q("ソースを意味のある最小単位に切り分けたものを何という？", "トークン", "パケット", "レコード",
                        "字句解析でできるのがトークン。キーワード・識別子・数値・記号などに分かれる。"),
                    q("javac が出力する命令は？", "バイトコード (.class)", "CPU 専用の機械語", "SQL 文",
                        "javac が出すのはバイトコード。機械語になるのは、実行中に JIT が翻訳するときじゃ。"),
                    q("static final の定数 Iterations を使う所のバイトコードは？", "ldc 100000 (値を直接)", "getstatic Iterations", "invokedynamic",
                        "コンパイル時定数は値が埋め込まれる。だから定数を変えたら、使う側も翻訳し直しが要る。")),
                List.of(
                    t(3, "javac", "Java のコンパイラ。.java を読み、文法と型を確かめて .class (バイトコード) を書き出す。"),
                    t(3, "字句解析・トークン", "文字の並びをキーワード・識別子・数値・記号などの単位に切ること。切った単位がトークン。"),
                    t(3, "構文木", "トークンを文法どおりに組み立てた木構造。宣言・式・文の入れ子が表れる。"),
                    t(3, "意味解析", "名前が何を指すか、型が合っているかを調べる段階。ここでコンパイルエラーが見つかる。"),
                    t(3, "バイトコード", "JVM が実行する、CPU の種類に依存しない命令。1 命令の番号が 1 バイトなのでこう呼ぶ。"),
                    t(3, "class ファイル", "1 つのクラスの翻訳結果。CAFEBABE の印・版・定数プール・フィールド・メソッドが詰まっている。"),
                    t(3, "定数プール", "class ファイルの中の名前と値の一覧表。命令は『何番の定数』と番号で指す。"),
                    t(3, "invokedynamic", "呼び先を実行時に決める命令。文字列の + やラムダ式の結び付けに使われる。"))),

            new Stage(4, "出荷とインストール", "出荷の倉庫", Phase.BUILD,
                "ビルドしたプログラムを配り、使える状態にする手順を知る",
                List.of(
                    b("s4_jar", H, "mvn package の最後に、.class とアイコンを 1 つの ZIP＝JAR にまとめる。入口 {mainclass} は MANIFEST.MF に書かれる。"),
                    b("s4_jpackage", H, "次に build.ps1 が jpackage を呼ぶ。Java の実行環境ごと同梱した EXE (app-image) を作るので、Java の無い PC でも動く。"),
                    b("s4_modules", H, "--add-modules を書かないと、このPCの jpackage は既定の {defmods} 部品で作り、jdk.localedata が抜けて曜日が英語になる。"),
                    b("s4_dist", H, "できたフォルダは EXE・app (JAR と lib)・runtime (Java 本体) の 3 つ。build.ps1 が利用者フォルダの Programs へ配る。"),
                    b("s4_db", H, "データベースは C# 版と共有じゃ。db フォルダの SQL {sqlfiles} 本から作り、数えるとテーブル {tables} 個・ビュー {views} 個が並ぶ。"),
                    b("s4_shortcut", H, "最後にデスクトップとスタートメニューへショートカット。これで『ビルド』の旅は完了。いよいよ動かすぞ。")),
                List.of(
                    q("jpackage の app-image を配る利点は？", "配布先に Java が要らない", "ソースが読めるようになる", "DB が要らなくなる",
                        "Java の実行環境 (runtime) を一緒に配るので、配布先には何も入れなくて済む。そのぶんサイズは大きい。"),
                    q("--add-modules を書かずに jpackage すると抜けたのは？", "jdk.localedata", "java.base", "java.desktop",
                        "java.base や java.desktop は既定で入る。jdk.localedata は API を公開しないので、既定の組に入らん。"),
                    q("JAR ファイルの正体は？", ".class などをまとめた ZIP", "Windows の実行ファイル", "DB のバックアップ",
                        "拡張子を .zip にすれば中身が見られる。MANIFEST.MF に入口のクラスが書いてある。")),
                List.of(
                    t(4, "JAR", "Java Archive。.class や画像を ZIP 形式で 1 つにまとめたファイル。"),
                    t(4, "MANIFEST.MF", "JAR の中の説明書き。入口のクラス (Main-Class) や、一緒に読む JAR (Class-Path) を書く。"),
                    t(4, "jpackage", "JDK 付属の道具。Java の実行環境ごと同梱した EXE やインストーラーを作る。"),
                    t(4, "モジュール", "Java の部品の単位 (java.base・java.desktop など)。必要なものだけ集めて実行環境を小さくできる。"),
                    t(4, "スキーマ", "テーブルや列・ビューなど、データベースの形の定義。db フォルダの SQL で作る。"))),

            new Stage(5, "プログラムの目覚め", "起動の塔", Phase.RUN,
                "ダブルクリックから画面が出るまでの JVM の動きを知る",
                List.of(
                    b("s5_launcher", H, "アイコンをダブルクリック。WorkflowKikanJava.exe は小さな起動係で、.cfg を読み、runtime の jli.dll → jvm.dll を呼び起こす。"),
                    b("s5_classload", JVM, "わたしは JVM。クラスローダーが .class を読む。String は起動用、java.sql はプラットフォーム用、自作クラスはアプリ用のローダーが担当だ。"),
                    b("s5_link", JVM, "読んだら『リンク』。検証で命令の並びが安全かを確かめ、準備で static 変数の場所を用意し、解決で名前を実物に結ぶ。"),
                    b("s5_clinit", JVM, "クラスを初めて使う時に <clinit> が 1 度だけ走る。AuthService なら LockDuration = 15 分 がこの時に作られる。"),
                    b("s5_jit", JIT, "最初はインタプリターが 1 命令ずつ実行。よく呼ばれるメソッドは C1 が手早く、さらに熱いものは C2 がじっくり機械語にする。"),
                    b("s5_live", H, "このゲーム自身も JVM で動いておる。いま読み込み済みのクラスは {loaded} 個、JIT が翻訳に使った時間は合計 {jitms} ミリ秒じゃ。"),
                    b("s5_main", H, "Program.main を上から実行。例外の受け皿を登録し、画面の仕事を invokeLater で EDT へ渡す。そこで設定を読み、接続を確かめる。"),
                    b("s5_ping", SQLSERVER, "SELECT 1 が届いた。1 を返そう。…つながったな。失敗なら接続設定画面が出て、直すまで先へ進まない。"),
                    b("s5_edt", H, "Swing の画面は EDT というスレッド 1 本が受け持つ。クリックやキーはイベントとして列に並び、EDT が順に担当の処理へ配る。"),
                    b("s5_shell", H, "ShellContext がログイン画面とメイン画面を切り替える。どちらを閉じても終了、ログアウトだけはログイン画面へ戻る。")),
                List.of(
                    q("バイトコードが機械語に翻訳されるのはいつ？", "よく呼ばれると分かった時", "ソースを保存した時", "インストールした時",
                        "最初はインタプリターで実行し、何度も呼ばれるメソッドを C1・C2 が機械語にする。だから起動直後は少し遅い。"),
                    q("<clinit> (クラスの初期化) が走るのは？", "初めて使う時に 1 度だけ", "メソッドを呼ぶたび", "アプリの終了時",
                        "static 変数の初期化はクラスごとに 1 回。AuthService の LockDuration もその時に作られる。"),
                    q("Swing の画面を操作してよいスレッドは？", "EDT", "どのスレッドでもよい", "GC のスレッド",
                        "だから Program.main は SwingUtilities.invokeLater で、画面の仕事を EDT に渡しておる。")),
                List.of(
                    t(5, "JVM", "Java 仮想マシン。.class を読み込み、検証し、バイトコードを実行する。メモリの片付け (GC) も受け持つ。"),
                    t(5, "クラスローダー", ".class を探して JVM に読み込む係。起動用・プラットフォーム用・アプリ用の 3 段がある。"),
                    t(5, "リンク", "読み込んだクラスを使える状態にする工程。検証・準備・解決の 3 つ。"),
                    t(5, "<clinit>", "クラスの初期化メソッド。static 変数の初期値や static {} の中身が入り、初めて使う時に 1 度だけ動く。"),
                    t(5, "JIT コンパイル", "よく使われるバイトコードを、実行中に CPU の機械語へ翻訳すること。HotSpot では C1 と C2 の 2 段。"),
                    t(5, "EDT", "Event Dispatch Thread。Swing の画面とイベントを 1 本で受け持つスレッド。"),
                    t(5, "main メソッド", "プログラムの入口。public static void main(String[] args) が最初に呼ばれる。"))),

            new Stage(6, "門番の試練", "ログインの門", Phase.RUN,
                "パスワードを安全に確かめる仕組みを知る",
                List.of(
                    b("s6_form", H, "ログイン画面で ID とパスワードを入れて、ログインを押す。ボタンの処理から AuthService.login が呼ばれる。"),
                    b("s6_fetch", H, "データベースから、その利用者のソルトとハッシュを取り出す。パスワードそのものは、どこにも保存しておらん。"),
                    b("s6_pbkdf2", H, "入力とソルトを PBKDF2-HMAC-SHA256 に通す。それを 10 万回。このPCの Java では約 {pbkdf2ms} ミリ秒かかった。"),
                    b("s6_pbkdf2", H, "わざと遅くしてあるのじゃ。何億通りも試す攻撃者には重い足かせになる。ID が無い時も同じ計算をして時間をそろえる。"),
                    b("s6_compare", H, "できた 32 バイトを保存済みのハッシュと比べる。MessageDigest.isEqual は途中で違っても最後まで比べ、時間差でヒントを与えない。"),
                    b("s6_lock", H, "5 回続けて失敗すると 15 分ロック。成功すれば失敗回数は 0 に戻り、メイン画面が開く。")),
                List.of(
                    q("データベースに保存しているのは？", "ソルトとハッシュ", "パスワードそのもの", "パスワードを逆に並べたもの",
                        "ハッシュからパスワードは戻せない。入力のたびに同じ計算をして、結果が同じかで確かめる。"),
                    q("PBKDF2 の反復回数は？", "100,000 回", "1 回", "5 回",
                        "PasswordHasher.Iterations = 100_000。総当たりを遅くするための回数じゃ。"),
                    q("何回続けて失敗するとロックされる？", "5 回", "3 回", "10 回",
                        "AuthService の MaxFailedAttempts = 5、ロックは 15 分間。")),
                List.of(
                    t(6, "ハッシュ", "データから一方向に計算した固定長の値。元に戻せないので照合に使う。"),
                    t(6, "ソルト", "利用者ごとのランダムな値。同じパスワードでもハッシュが別になり、まとめて解かれるのを防ぐ。"),
                    t(6, "PBKDF2", "ハッシュ計算を何万回も繰り返して、総当たりを遅くするパスワード用の方式。"),
                    t(6, "固定時間比較", "一致しない場所が見つかっても最後まで比べ、処理時間から中身を推測させない比べ方。"),
                    t(6, "アカウントロック", "失敗が続いたらしばらくログインさせない仕組み。ここでは 5 回で 15 分。"))),

            new Stage(7, "申請の旅", "承認の街道", Phase.RUN,
                "申請がルールに沿って承認者を回る仕組みを知る",
                List.of(
                    b("s7_form", H, "メイン画面で経費精算を作る。新幹線 28,600 円とホテル 12,000 円の 2 明細。合計 40,600 円を recalculate が計算する。"),
                    b("s7_validate", H, "提出を押すと submit。まず validate が入力を点検する。日付や金額、インボイス登録番号が T＋13 桁か、などじゃ。"),
                    b("s7_route", H, "次に ApprovalRouteBuilder が承認ルートマスタを金額で絞り込む。40,600 円は 5 万円未満なので、部門長 → 経理の 2 段。"),
                    b("s7_slider", H, "金額が変わればルートも変わる。5 万円以上で役員承認、30 万円以上では経理部長承認も加わる。プログラムはマスタを読むだけじゃ。"),
                    b("s7_tx", H, "承認タスク・申請の状態・履歴・監査ログを inTransaction の中で書く。途中で例外が出たら rollback で全部なかったことになる。"),
                    b("s7_sql", H, "SQL の値は @Amount のような名前で書き、Database が実行直前に ? へ置き換えて PreparedStatement に渡す。文字列はつながない。"),
                    b("s7_approve", H, "部門長が承認すると次のステップ (経理) へ。最後の承認が済むと、申請は承認済みになる。")),
                List.of(
                    q("40,600 円の経費精算の承認ルートは？", "部門長 → 経理", "部門長 → 経理 → 役員", "役員だけ",
                        "5 万円未満は 2 段。5 万円以上で役員、30 万円以上で経理部長も加わる。"),
                    q("SQL の @Amount は実行直前にどうなる？", "? に置き換わり値は別に渡す", "金額の文字がそのままつながる", "消される",
                        "Database.rewrite が @名前 を ? にし、PreparedStatement に値を渡す。SQL インジェクションを防ぐ。"),
                    q("トランザクションの途中で失敗したら？", "すべて取り消される", "書けたところまでは残る", "アプリが再起動する",
                        "rollback で、途中まで書いた分も含めて元に戻る。中途半端な申請が残らない。")),
                List.of(
                    t(7, "ワークフロー", "申請 → 承認 → 次の処理、と決まった順に仕事が流れる仕組み。"),
                    t(7, "承認ルートマスタ", "金額帯ごとの承認者の順番を定めた表 (m_approval_rule)。変えるのはデータで、プログラムは同じ。"),
                    t(7, "トランザクション", "複数の更新を『全部成功 (commit)』か『全部取消 (rollback)』のどちらかにまとめる仕組み。"),
                    t(7, "PreparedStatement", "JDBC で、SQL の値を ? の位置に別に渡す書き方。SQL インジェクションを防ぐ。"),
                    t(7, "監査ログ", "だれが・いつ・何をしたかの記録。あとから追跡できるようにする。"))),

            new Stage(8, "お金になる", "会計の城", Phase.RUN,
                "承認された申請が仕訳と振込になるまでを知る",
                List.of(
                    b("s8_tax", H, "承認済みの申請を仕訳にする。消費税は税込額 × 10/110 を明細ごとに切捨て。28,600 円なら 2,600 円、12,000 円なら 1,090 円。"),
                    b("s8_journal", H, "立替精算の仕訳。借方は旅費交通費と仮払消費税等、貸方は未払金。左右の合計はどちらも 40,600 円じゃ。"),
                    b("s8_bigdecimal", H, "お金の計算は double でなく BigDecimal。0.1 を 3 回足しても 0.30000000000000004 にならず、比べる時は compareTo を使う。"),
                    b("s8_balance", H, "借方と貸方の合計が合わない仕訳は登録できん。てんびんが釣り合って、初めて記帳される。"),
                    b("s8_zengin", H, "支払には全銀協フォーマットの振込ファイル。1 行 120 バイト固定で、Java では windows-31j (Shift_JIS) で書く。"),
                    b("s8_bank", H, "そのファイルを銀行のサービスに取り込めば、立て替えた 40,600 円が社員の口座へ。申請から支払まで、プログラムが運んだ。"),
                    b("s8_recap", H, "ソース生成 → ビルド → 起動 → ログイン → 申請 → 仕訳 → 支払。これがソースコードが『動く』までの全行程じゃ。おつかれさま！")),
                List.of(
                    q("税込 12,000 円 (税率 10%) の消費税は？", "1,090 円", "1,200 円", "1,091 円",
                        "12,000 × 10 ÷ 110 = 1,090.9… を切捨てて 1,090 円。税込額から割り戻すので 1,200 円ではない。"),
                    q("Java でお金を正確に計算する型は？", "BigDecimal", "double", "float",
                        "double は 2 進数なので 0.1 を正確に表せない。BigDecimal は 10 進数のまま計算する。"),
                    q("全銀協 総合振込ファイルの 1 レコードの長さは？", "120 バイト", "80 バイト", "256 バイト",
                        "ZenginWriter の RecordLength = 120。足りなければ空白で埋め、超えれば切る。")),
                List.of(
                    t(8, "仕訳", "取引を借方と貸方に分けて記録したもの。会計の最小単位。"),
                    t(8, "借方・貸方", "仕訳の左側と右側。左右の合計は必ず一致する。"),
                    t(8, "BigDecimal", "10 進数のまま桁を落とさず計算する Java の型。お金の計算に使う。比べる時は compareTo。"),
                    t(8, "税抜経理", "消費税を費用に含めず、仮払消費税等として分けて記録する方式。"),
                    t(8, "全銀協フォーマット", "銀行へ振込を依頼するファイルの標準形式。1 行 120 バイトの固定長。")))
        );
    }
}
