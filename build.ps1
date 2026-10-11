# ビルドクエスト (Java版) : ビルド → EXE (実行環境同梱) → 配置 → デスクトップのショートカット
#
#   pwsh -File build.ps1              … テストを飛ばして作る
#   pwsh -File build.ps1 -RunTests    … mvn のテストも流す (本物の mvn compile を含むので 2〜3 分)
#
# 配置先 : %LOCALAPPDATA%\Programs\BuildQuestJava (管理者権限は不要)
# 手本   : 題材 expense-accounting-java の build.ps1
param([switch]$RunTests)
$ErrorActionPreference = 'Stop'
$proj = $PSScriptRoot

if (-not $env:JAVA_HOME) { $env:JAVA_HOME = [Environment]::GetEnvironmentVariable('JAVA_HOME', 'Machine') }
$mvn = if ($env:MAVEN_HOME) { "$env:MAVEN_HOME\bin\mvn.cmd" } else { 'mvn.cmd' }
$jpackage = Join-Path $env:JAVA_HOME 'bin\jpackage.exe'
$name = 'BuildQuestJava'

# 1) JAR
# jpackage が作った EXE は読み取り専用になり mvn clean が消せないので、先に強制削除しておく
foreach ($d in 'target\dist', 'target\jpackage-input') {
    $p = Join-Path $proj $d
    if (Test-Path $p) { Remove-Item $p -Recurse -Force }
}
$mvnArgs = @('-B', '-q', '-f', "$proj\pom.xml", 'clean', 'package')
if (-not $RunTests) { $mvnArgs += '-DskipTests' }
& $mvn @mvnArgs
if ($LASTEXITCODE -ne 0) { throw 'Maven のビルドに失敗しました' }

# 2) jpackage に渡すフォルダ : JAR だけ (外部ライブラリは使っていない)
$stage = Join-Path $proj 'target\jpackage-input'
New-Item -ItemType Directory -Force $stage | Out-Null
Copy-Item "$proj\target\build-quest-java.jar" $stage

$out = Join-Path $proj 'target\dist'
$jpArgs = @('--type', 'app-image', '--name', $name, '--app-version', '1.0.0',
    '--input', $stage, '--main-jar', 'build-quest-java.jar', '--main-class', 'buildquest.Main',
    '--icon', "$proj\src\main\resources\buildquest\app.ico", '--vendor', 'local',
    '--description', 'ビルドクエスト ～ソースコードが動くまで～ (Java版)',
    '--dest', $out)
# ドット絵を自分で整数倍に拡大するので、Windows の表示スケールによる拡大は止める
foreach ($o in '-Dfile.encoding=UTF-8', '-Dsun.java2d.uiScale=1') { $jpArgs += @('--java-options', $o) }
# 実行環境に入れる部品 (モジュール) を明示する。--add-modules を書かないと既定の組になり、
# jdk.localedata (日本語の曜日・数の書式) や jdk.charsets が入らない (このPCで 52 部品になるのを確認済み)。
#   java.desktop   : Swing の画面と javax.sound (効果音)
#   java.net.http  : 公式資料室の取得
#   java.management: ステージ 5 の「いまの JVM」の値
#   java.compiler / jdk.compiler : ステージ 3 で javac に本物のエラーを出させる (javax.tools)
#   java.sql       : ステージ 5 のクラスローダーの例 (java.sql.Connection)
#   jdk.localedata / jdk.charsets : 日本語の書式、Shift_JIS 以外の文字コード
$jpArgs += @('--add-modules', 'java.base,java.desktop,java.xml,java.net.http,java.management,java.compiler,jdk.compiler,java.sql,jdk.localedata,jdk.charsets')
& $jpackage @jpArgs
if ($LASTEXITCODE -ne 0) { throw 'jpackage に失敗しました' }

# 3) 消えない場所へ配置 (前の版は消して入れ替える)
$installDir = Join-Path $env:LOCALAPPDATA "Programs\$name"
Get-Process $name -ErrorAction SilentlyContinue | Stop-Process -Force
if (Test-Path $installDir) { Remove-Item $installDir -Recurse -Force }
Copy-Item "$out\$name" $installDir -Recurse
$exe = Join-Path $installDir "$name.exe"

# 4) デスクトップとスタートメニューにショートカット
$shell = New-Object -ComObject WScript.Shell
$targets = @(
    (Join-Path ([Environment]::GetFolderPath('Desktop')) 'ビルドクエスト (Java版).lnk'),
    (Join-Path ([Environment]::GetFolderPath('Programs')) 'ビルドクエスト (Java版).lnk')
)
foreach ($t in $targets) {
    $lnk = $shell.CreateShortcut($t)
    $lnk.TargetPath = $exe
    $lnk.WorkingDirectory = $installDir
    $lnk.IconLocation = "$exe,0"
    $lnk.Description = 'ビルドクエスト ～ソースコードが動くまで～ (Java版)'
    $lnk.Save()
}

Write-Host "配置先: $exe"
Write-Host "ショートカット: $($targets[0])"
