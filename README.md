# ビルドクエスト ～ソースコードが動くまで～ (Java 版)

**ソースコードの生成 → ビルド → ビルドされたプログラムの動作** を、低解像度 (384×216) のドット絵アニメーションで解説するゲーム風アプリケーションです。
C# 版 ([expense-build-quest](../expense-build-quest)) を **Java 25 + Swing** で作り直し、題材を Java の基幹システム
**[ワークフロー型基幹システム (Java版)](../expense-accounting-java)** (`expense-accounting-java`) に替えて、解説を Java の世界
(Maven・javac・class ファイルとバイトコード・JVM・jpackage) に置き換えました。

起動時に題材のフォルダを **読むだけ** で、パッケージ構成・ファイル数・行数・依存 JAR・テーブル数・ビルド済み `.class` のバイトコードを、実物の値として画面に出します。
さらに **公式資料室** で、Oracle / OpenJDK / Maven Central の公式ページから最新の仕様を取得し、解説を補足します。

![タイトル](docs/screenshots/00_title.png)

## 遊び方

| 操作 | 内容 |
| --- | --- |
| Enter / Space / クリック | すすむ・決定 (文字の表示中なら全文を出す) |
| ← / Backspace / 右クリック | 1 コマもどる |
| ↑ ↓ / 数字キー 1〜3 | 選ぶ (メニュー・クイズ・命令) |
| A | 自動再生 ON / OFF |
| Esc | マップ・タイトルへもどる |
| G | 用語ずかん (マップで) |
| O | 公式資料室 (タイトル・マップで) |
| M | 音 ON / OFF |
| + / - | 文字の速さ |
| F11 / F12 / F1 | 全画面 / 画面を「ピクチャ\BuildQuestJava」へ保存 / 操作説明 |

起動はデスクトップ (とスタートメニュー) の **「ビルドクエスト (Java版)」**。
進み具合は `%APPDATA%\BuildQuestJava\progress.json` に保存します。

## 8 つのステージ (61 コマ・クイズ 24 問・用語 46 語)

ワールドマップを進み、各ステージのアニメーションを見たあと 3 問のクイズに答えます。一発正解 150 点・2 回目 50 点で、★ と用語ずかんの解放があります。前のステージをクリアすると次が開きます。

| # | ステージ | 区分 | コマ | 中身 (題材の実装・pom.xml・build.ps1 に合わせてある) |
| --- | --- | --- | --- | --- |
| 1 | ソースコードの誕生 | ソース生成 | 9 | 要件 → AI による生成 (移植の決まり PORTING.md)、エディターで本物の `PasswordHasher.java` を打ち込む、10 パッケージ・556 ファイル・108,575 行、パッケージ = フォルダ、app / core / SQL Server の層、`pom.xml` (release 25・依存・プラグイン)、新しめの書き方 (record 190・テキストブロック 735 …) と JEP |
| 2 | 材料あつめ | ビルド | 5 | `mvn package`、ライフサイクル (validate → generate-resources → compile → test → prepare-package → package) と pom のプラグイン、Maven Central → `.m2`、推移的依存 (target\lib の JAR 13 個 = 直接 6 + 芋づる 7、optional 7 個は取らない)、増分コンパイル (変更があればモジュール全体を翻訳し直す) |
| 3 | 翻訳工場 | ビルド | 11 | 字句解析 (Java 用ミニレキサー)、構文木、意味解析、**この PC の javac に出させた本物の型エラー**、`CAFEBABE`・major 69 (Java SE 25)、**題材の実 .class を自作の読み取り器で逆アセンブルしたバイトコード**、定数の埋め込み (`ldc 100000`)、文字列連結の `invokedynamic` (StringConcatFactory・レシピに 5 が焼き込まれる)、ラムダの `invokedynamic` (LambdaMetafactory・`lambda$login$0`)、`target\classes` の 869 個 ($ 付き 313) と javac が補ったもの |
| 4 | 出荷とインストール | ビルド | 6 | JAR と MANIFEST.MF (Main-Class・Class-Path 13)、jpackage の app-image、**`--add-modules` を書かないと既定 52 部品で jdk.localedata が抜ける (このPCで実測)**、配布フォルダ (EXE・app・runtime)、DB スクリプト 13 本のテーブル 160・ビュー 4 を 1 マスずつ、ショートカット |
| 5 | プログラムの目覚め | 動作 | 10 | EXE (起動係) → .cfg → jli.dll → jvm.dll、クラスローダー 3 段 (このゲームの JVM で確かめた結果)、リンク (検証・準備・解決)、`<clinit>` (AuthService の実物)、インタプリター → C1 → C2、**このゲーム自身の JVM のクラス数・JIT 時間**、`Program.main` と `invokeLater`、`SELECT 1`、EDT、`ShellContext` |
| 6 | 門番の試練 | 動作 | 6 | ログイン、ソルトとハッシュ、**この PC で実測した PBKDF2-HMAC-SHA256 10 万回の時間** (題材と同じく MessageDigest で HMAC を組む)、ID が無くても同じ計算、`MessageDigest.isEqual`、5 回で 15 分ロック |
| 7 | 申請の旅 | 動作 | 7 | 経費精算 40,600 円と `recalculate`、`validate`、承認ルートマスタ (db\02_master_seed.sql の EXPENSE の行)、5 万・30 万の境目、`inTransaction` と rollback、`@名前` → `?` → `PreparedStatement` |
| 8 | お金になる | 動作 | 7 | 税込 × 10/110 の切捨て、立替精算の仕訳と貸借一致、double と BigDecimal (`compareTo`)、全銀協 120 バイト固定長 (windows-31j)、振込、全行程のふり返り |

### 本物のビルドを見る

タイトルの **「本物のビルドを見る」** では、題材の `pom.xml` と `src\main` を `%TEMP%\BuildQuestJava\work` に写し、そこでこの PC の Maven を
`mvn -o -B compile` で実際に動かします (オフラインで失敗したらオンラインでもう一度)。**題材のフォルダには何も書き込みません** (テストで確認)。
写すときは中身が同じファイルを触らないので、2 回目は Maven の `Nothing to compile - all classes are up to date.` が見られます。
成功したら Tab で、できたての `PasswordHasher.class` を自作の読み取り器で逆アセンブルした命令が出て、↑↓ で選んだ命令に **JVMS 第 6 章の公式の説明** が重なります。

### 公式資料室

タイトル (またはマップで O) から入ります。Enter で公式サイトから取得し、結果を `%APPDATA%\BuildQuestJava\official\official.json`
(1 つ前は `official.prev.json`、取ったページそのものは `raw\`) に保存して、**前回との差分** を出します。取得できない時は同梱の控え
(`src/main/resources/buildquest/official.json`、2026-10-11 19:57 取得) で動きます。ゲーム中の補足 (ステージ 1 の JEP、ステージ 3 と本物のビルドの命令の説明、
ステージ 3 の major と Java SE の対応、ステージ 4・5 の java コマンドのオプション) にも使います。

| 取得元 | 読むもの | 2026-10-11 の取得結果 |
| --- | --- | --- |
| https://docs.oracle.com/javase/specs/ | JLS / JVMS の版の一覧 | JVMS se7〜se27 (21 版) |
| https://docs.oracle.com/javase/specs/jvms/se27/html/jvms-6.html | 命令ごとの Operation / Forms / Description と節の URL | 命令 202 個 (自作の命令表 0〜201 番と番号・名前が全部一致することをテストで確認) |
| https://docs.oracle.com/javase/specs/jvms/se27/html/jvms-4.html | major_version の範囲 | 45〜71 |
| https://docs.oracle.com/javase/specs/jvms/se27/html/jvms-1.html | 表 1.2-A (Java SE と major) | 28 行 (Java SE 25 = 69) |
| https://openjdk.org/projects/jdk/ | リリース一覧 | 19 件 (GA は 27、開発中は 28) |
| https://openjdk.org/projects/jdk/{N}/ (10・14・15・16・21・27・28) | JEP 一覧 | 7 リリース分・JEP 93 件。題材の書き方 6 種の JEP (286 / 361 / 378 / 395 / 394 / 441) を番号と題名で確認 |
| https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/maven-metadata.xml | Maven 本体の最新版 | 90 版 (最新 4.0.0-rc-7、安定版 3.10.0) |
| 題材の依存 7 件の maven-metadata.xml | 最新版 (同じ系統 .jre11 / .x64 の中で) | 7 / 7 件。angus-mail (2.0.4 → 2.0.5) と slf4j-nop (2.0.17 → 2.0.20) に新版あり、ほかは最新 |
| https://docs.oracle.com/en/java/javase/27/docs/specs/man/java.html | `--add-modules` `--enable-native-access` `-verbose:class` `-Xint` `-XX:-TieredCompilation` `-Xshare:` | 6 項目 |

同梱の控えを作り直すときは `java -cp target\classes buildquest.Main --fetch-official src\main\resources\buildquest\official.json --raw <フォルダ>`。

## 題材との連携

- 題材フォルダの探し方: 環境変数 `BUILDQUEST_JAVA_SOURCE` → 実行ファイルの場所から上へたどった先の `expense-accounting-java` → `デスクトップ\Calude\expense-accounting-java`。起動引数 `--source <フォルダ>` でも指定できます。
- 読むもの: `pom.xml` (版・依存・プラグイン。`${mssql.version}` も解決)、`src\main\java` のパッケージごとのファイル数と行数、書き方の数 (コメントと文字列を除いてから数える)、`src\test\java`、
  `PasswordHasher.java` / `AuthService.java` の該当行、`target\lib` の JAR と `.m2` の各依存の pom (依存の木と optional の数)、`target\classes` の全 .class (自作の読み取り器で解析)、
  `target\workflow-kikan.jar` の MANIFEST、`db\*.sql` の CREATE TABLE / VIEW、配置済みの app-image (`%LOCALAPPDATA%\Programs\WorkflowKikanJava` の `runtime\release` と `.cfg`)。
- 見つからない PC では同梱の控え (`src/main/resources/buildquest/snapshot.json`、2026-10-11 時点) で動きます。控えの作り直しは
  `java -cp target\classes buildquest.Main --dump-snapshot src\main\resources\buildquest\snapshot.json`。

### 題材から読んだ実数 (2026-10-11)

| 項目 | 値 |
| --- | --- |
| ソース | 10 パッケージ・556 ファイル・108,575 行 (テスト 87 ファイル・26,592 行) |
| 書き方 | ラムダ 2,922 / var 8,160 / switch の矢印 1,468 / テキストブロック 735 / instanceof のパターン 504 / record 190 / switch のパターン 4 |
| 依存 | pom の依存 8 (実行時 6・provided の DLL 1・テスト 1)、target\lib の JAR 13、mssql-jdbc の optional 7 |
| class ファイル | 869 個 ($ 付き 313)・テスト用 177、major 69 / minor 0、PasswordHasher の定数プール 264 枠 |
| javac が補ったもの | lambda$ メソッド 2,953 / 文字列連結の indy 1,834 / ラムダの indy 3,354 / record の ObjectMethods 190 / `<clinit>` 83 |
| JAR | workflow-kikan.jar 896 件、Main-Class kikan.app.Program、Class-Path 13 |
| DB | SQL 13 本・テーブル 160・ビュー 4 |
| 配置済み app-image | モジュール 40 (jdk.localedata あり) |
| PBKDF2 10 万回 | この PC で約 190 ミリ秒 (起動のたびに測る) |

### 実物ではなく「イメージ」の部分 (画面にも表示)

- ステージ 2 の `mvn package` の端末は、本物の Maven の形 (プラグインの版は題材の pom の値) で組み立てた **抜粋** です。本物の出力は「本物のビルドを見る」で見られます。
- ステージ 2 の増分コンパイルの 2 行は、この PC の maven-compiler-plugin 3.14.0 が実際に出した文言です (1 ファイルを変えると 556 ファイル全部を翻訳し直すことも確認) が、画面の流れは説明用です。
- ステージ 5 の JIT の段階 (呼ばれた回数と段の境目) はイメージです。C1 / C2 の仕組みと JVM の値 (クラス数・JIT 時間) は本物です。
- ステージ 5 の EDT のイベントの流れ、ステージ 7 の rollback の場面は説明用の再現です (イベント名・SQL・メソッド名は本物)。
- ロックの残り時間 (ステージ 6) は早送り表示です。
- 全銀ファイルの銀行名・口座・受取人は架空の値です (項目の並びと桁数は ZenginWriter と同じであることを、テストで題材のクラスを読み込んで確認)。
- ステージ 4 の「--add-modules なしで 52 部品・曜日が (Sun)」は 2026-10-11 にこの PC (Microsoft OpenJDK 25.0.4.1) で jpackage / jlink して確かめた値です (起動のたびには測らない)。
  なお全銀で使う windows-31j は java.base だけでも使えました (EUC-JP・ISO-2022-JP などは jdk.charsets が必要)。
- ステージ 3 の型エラーは javax.tools でこの PC の javac に出させた本物です。API 経由のため `java.lang.String` と完全名で出ます (コマンドの javac は `String`)。

### 題材と照らし合わせて確かめたこと (テスト)

承認ルート (seed の SQL と 9 行が一致)、消費税 (題材の `TaxCalculator.calculate` と 6 通りの金額で一致)、全銀 (題材の `ZenginWriter.build` と 4 レコードが一致)、
PBKDF2 (題材の `PasswordHasher.derive` と JCE の `PBKDF2WithHmacSHA256` の両方と一致)。題材のクラスはテストの中で読み込むだけで、題材のフォルダには書き込みません。

## 構成

```
expense-build-quest-java
├ pom.xml / build.ps1
├ src/main/java/buildquest
│ ├ Main.java / IconMaker.java   起動 (--shots / --source / --dump-snapshot / --fetch-official / --make-icon)
│ ├ core                         画面に依存しない部分
│ │ ├ content     台本 (8 ステージ・61 コマ・クイズ 24・用語 46)
│ │ ├ facts       題材の読み取り (ProjectScanner)・控え・本物のビルド (RealBuild)
│ │ ├ classfile   自作の class ファイル読み取り器・逆アセンブラ・命令表 (202 命令)・命令の一言説明
│ │ ├ lang        Java 用ミニレキサー・書き方の数え方・javac の呼び出し (JavacProbe)
│ │ ├ official    公式ページの取得・パーサー・保存と差分
│ │ ├ sim         業務の再現 (承認ルート・消費税・仕訳・全銀・PBKDF2・ロック)
│ │ ├ game / json 進み具合・小さな JSON
│ │ └ pixel       16 色パレットとドット絵
│ └ app
│   ├ engine      384×216 のキャンバス (ＭＳ ゴシックをアンチエイリアスなしで 1 文字ずつ置く)・会話窓・効果音 (矩形波を javax.sound で)・画面切替
│   ├ art         57 種類の場面のアニメーション (t 秒だけで絵が決まる)
│   ├ scenes      タイトル / マップ / ステージ / クイズ / 結果 / 用語ずかん / 本物のビルド / 公式資料室
│   └ GameFrame / Shots   Swing の窓 (整数倍に拡大)・自動撮影
├ src/main/resources/buildquest   snapshot.json (題材の控え)・official.json (公式資料の控え)・app.ico
├ src/test/java                   JUnit 5 (12 クラス)
├ src/test/resources/official     2026-10-11 に取得した公式ページそのもの (パーサーのテスト用、21 ファイル)
└ docs/screenshots                全 79 画面 (--shots で自動撮影)
```

- Java 25 / Maven。実行時の外部ライブラリはなし (JDK 標準だけ)。テストだけ JUnit 5.13.4。
- 約 10,700 行 (本体 48 ファイル 9,105 行 + テスト 12 ファイル 1,621 行)。

## ビルド・配置

```
pwsh -File build.ps1            # JAR → jpackage で EXE → %LOCALAPPDATA%\Programs\BuildQuestJava へ配置 → ショートカット
pwsh -File build.ps1 -RunTests  # テストも流す
```

- jpackage の `--add-modules` は明示しています (java.base, java.desktop, java.xml, java.net.http, java.management, java.compiler, jdk.compiler, java.sql, jdk.localedata, jdk.charsets)。
- jpackage が作った EXE は読み取り専用になり `mvn clean` が消せないので、build.ps1 は先に `target\dist` を強制削除します。
- jpackage の EXE は起動すると子プロセスを作り、窓はその子プロセスが持ちます (窓のハンドルは起動直後のプロセスとは別)。
- 表示スケールによる拡大は止め (`-Dsun.java2d.uiScale=1`)、ゲームが自分で整数倍に拡大します。

## テスト

```
mvn -o -B test
mvn -o -B test -Dtest=OfficialTest      # 絞り込み
```

JUnit の実行数 **158 件** (テストメソッド 101 個 + 全 57 場面のパラメーター化 57 件)、すべて合格。
台本の整合 (全台詞が会話窓 3 行に収まる・差し込みが解決される・問題文と選択肢と用語が枠に収まる)、題材の読み取り (書き込まないことも)、
class ファイルの読み取り (JDK 自身のクラス 5 つで java.lang.classfile API と命令数・定数プール数が一致、その場で javac に翻訳させた class のレシピとラムダ、題材の実 .class)、
レキサーと書き方の数え方、javac の本物のエラー、承認ルート・消費税・仕訳・全銀 (Shift_JIS で 120 バイト)・PBKDF2 (題材のクラスとも照合)、採点と保存、
公式ページのパーサー (控えのページで。ネットにつながれば索引の取得も)、差分と保存、
全 57 場面を 7 つの時刻 × 題材の実物と控えの 2 通りで描いて例外が無く会話窓へはみ出さないこと、全 61 コマの画面、画面遷移、自動撮影、
そして **本物の `mvn compile` を一時フォルダで実行して成功し、できた .class を読めること・2 回目が増分で飛ばされること・題材のフォルダが変わらないこと** を確かめます。

## スクリーンショット

```
java -cp target\classes buildquest.Main --shots docs\screenshots --realbuild
```

| | |
| --- | --- |
| ![マップ](docs/screenshots/01_map.png) | ![エディター](docs/screenshots/s1_03_s1_editor.png) |
| ![ライフサイクル](docs/screenshots/s2_02_s2_lifecycle.png) | ![バイトコード](docs/screenshots/s3_06_s3_bytecode.png) |
| ![invokedynamic](docs/screenshots/s3_09_s3_indy.png) | ![モジュール](docs/screenshots/s4_03_s4_modules.png) |
| ![クラスローダー](docs/screenshots/s5_02_s5_classload.png) | ![PBKDF2](docs/screenshots/s6_03_s6_pbkdf2.png) |
| ![承認ルート](docs/screenshots/s7_03_s7_route.png) | ![全銀](docs/screenshots/s8_05_s8_zengin.png) |
| ![本物のビルド](docs/screenshots/97_realbuild_done.png) | ![できたてのバイトコード](docs/screenshots/98_realbuild_bytecode.png) |
| ![公式資料室 取得元](docs/screenshots/99_library_0.png) | ![公式資料室 命令](docs/screenshots/99_library_2.png) |

## 未確認・既知の制約

- 効果音は javax.sound の Clip を用意して鳴らしますが、実際に音が聞こえることは耳では確かめていません (音が出せない PC でも落ちないことはテストで確認)。
- 起動時に題材を読む (全 .class の解析を含む) ので、起動に約 5 秒かかります (初回はもっと長いことがあります)。
- 「本物のビルドを見る」は、この PC に JDK 25 と Maven があること (JAVA_HOME・MAVEN_HOME または PATH) が前提です。
- 題材のデータベース (SQL Server) にはつなぎません。DB 周りの解説は題材のソースを読んで書いたものです。
- 公式ページの形が変わると、その項目は「取得できませんでした」になり、ほかの取得元と同梱の控えで動きます。
