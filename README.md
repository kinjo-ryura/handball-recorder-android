# handball-recorder-android

ハンドボール試合記録アプリ **HandballRecorder** の Android 版。**MIT ライセンスの public repo** で、
Play ストアには出さず **APK を直接配布**する。

YouTube の動画を見ながら、得点・シュートミス・メモ・カードを選手と時刻つきで記録し、端末に保存して見返せる。
**記録した後の直しはまだできない**（作っている途中。今は [iOS 版](https://apps.apple.com/jp/app/id6762165079) でできる）。
配信中のサンプル試合とハイライトも、動画と一緒に見られる。

今の作りはコードとコメントが正。ここに書くのは、使う人への案内と、コードを読んでも分からない決まりだけ。

## インストール（利用者向け）

Android 7.0 以上・arm64-v8a の端末で動く。APK は [Releases](https://github.com/kinjo-ryura/handball-recorder-android/releases) で配布する。

Play ストア経由ではないので、「提供元不明のアプリ」の許可と、Play プロテクトの警告を通す操作が要る。
手順は [hand-plus.com](https://hand-plus.com/handball-recorder/android/)。

### 本物かどうかを確かめる

ストアを通さない配布では、「配布元がいつもと同じか」を誰も保証しない。
**基準は署名証明書のフィンガープリント**（APK のハッシュはリリースのたびに変わるが、証明書は鍵を替えるまで変わらない）。

| | 値 |
|---|---|
| 証明書 SHA-256 | `58eb75be3bcbbf7d2c6d58567e024db455738911743164a5da093777e1c5e20d` |
| 所有者 / 発行者 | `CN=kinjo-ryura, O=hand-plus, C=JP` |
| 鍵 | RSA 4096 / SHA384withRSA |
| 有効期限 | 2054-01-17 |

JDK があれば、追加のインストールなしで確かめられる:

```sh
keytool -printcert -jarfile handball-recorder-android.apk
```

`SHA256:` の行が上の値と一致すれば、同じ鍵で署名されている。keytool は `58:EB:75:…` と大文字・コロン区切りで表示する（値は同じ）。
**改ざんされた APK では、フィンガープリントを表示せずエラーで止まる。**

Android SDK の build-tools があるなら、署名方式まで出るこちらでもよい（配布中の APK は v2 + v3 方式で、v1 は付いていない）:

```sh
apksigner verify --verbose --print-certs handball-recorder-android.apk
```

ファイルが配布物と同一かは、**各 Release の本文に載せた APK の SHA-256** で確かめる:

```sh
shasum -a 256 handball-recorder-android.apk               # macOS / Linux
certutil -hashfile handball-recorder-android.apk SHA256   # Windows
```

## 何ができるか（MVP のスコープ）

| 含む | 含まない |
|---|---|
| YouTube の動画に合わせた、得点・シュートミス・メモ・カードと、前後半・タイムアウト・中断の記録 | **記録の直し**（前後半・タイムアウト・中断を消すことはできる） |
| チーム・選手の登録と、YouTube の動画を付けた試合の作成（端末に保存する） | 動画を付けない試合の作成・記録 |
| 配信中のサンプル試合 / ハイライトの取得（開くたびに取得する） | 選手の写真 |
| タイムライン / スタッツ表示 | 試合ファイルの読み込み |
| 端末に保存したデータの、Google の自動バックアップ | アプリの中からのバックアップ / 書き出し |
| YouTube 再生とシーク・ハイライトの通し再生 | ローカル動画 / 2 台同期録画 / Play ストア公開 |

試合データは [handball-match-data](https://github.com/kinjo-ryura/handball-match-data) が配信する JSON（形は同リポの `SCHEMA.md`）。
同じ内容は web でも見られる（[hand-plus.com/handball-recorder/demo/](https://hand-plus.com/handball-recorder/demo/)）。

## 現状（入れていないもの・決まっていないこと）

- **次に足すのは、記録と試合の情報の直し。** `RoomWriteRepositories.kt` の `updateFact` と `RoomImportWriteRepository` は、
  呼び出し側がまだ無い
- **バックアップに入れるのは記録の DB だけ**（`res/xml/`）。再生で端末に残る YouTube のデータは入れない
- **DB の形（`app/schemas/`）は、配った版から先は変えるたびに migration が要る。** 無いと、更新した端末でアプリが開けなくなる
- **iOS のサマリにある「共有カード」**（スタッツ画像を作って共有する）は入れていない。画像の生成が要る

## コアとシェルの境界

検証・参照整合の判定・保存順序の計画・スコアやスタッツの集計・動画時刻と試合時刻の変換は、すべて
iOS 版と共有する [handball-toolkit](https://github.com/kinjo-ryura/handball-toolkit) の `.aar`（コア）が持ち、**ここには書かない**。
このリポジトリ（シェル）が持つのは、DB とトランザクション境界・素朴な CRUD・ID と時刻の発行・画面・ユーザー向けの文言
（コアはコードとパラメータだけを返す）。

境界の正典は toolkit の
[ADR 0005](https://github.com/kinjo-ryura/handball-toolkit/blob/main/docs/adr/0005-core-write-orchestration.md)（write orchestration）と
[ADR 0002](https://github.com/kinjo-ryura/handball-toolkit/blob/main/docs/adr/0002-error-model.md)（エラー体系）。
シェルが実装する契約の最小の例は [`examples/android`](https://github.com/kinjo-ryura/handball-toolkit/tree/main/examples/android)。

**コアの panic は Kotlin 側で捕まえられない。** コアは `panic = "abort"` でビルドされていて
（[ADR 0004](https://github.com/kinjo-ryura/handball-toolkit/blob/main/docs/adr/0004-ios-full-boundary.md) /
[ADR 0006](https://github.com/kinjo-ryura/handball-toolkit/blob/main/docs/adr/0006-android-distribution.md)）、
panic はプロセスごと落とす。`try / catch` を増やしても変わらない。`catch` を `Throwable` まで広げると、
`OutOfMemoryError` のような環境側の故障を「壊れた試合」として隠す。

## YouTube 連携（RMF）

動画は、`WebView` に読み込んだローカル HTML から、公式の
[IFrame Player API](https://developers.google.com/youtube/iframe_api_reference?hl=ja)（`YT.Player`）で制御する。
[RMF（Required Minimum Functionality）](https://developers.google.com/youtube/terms/required-minimum-functionality?hl=ja)
が案内する形で、YouTube の Android ライブラリは使わない。

fork して手を入れるときも、次は YouTube の規約で禁じられている:

1. プレーヤーのコントロールを隠す
2. YouTube の UI・attribution を覆うものを乗せる
3. 広告やリンクをブロックする
4. 音声だけを抜き出して再生する
5. `YT.Player` の公式メソッドとイベント以外（内部 DOM へのアクセス・低レベルの `postMessage`）で操作する

出典: [RMF](https://developers.google.com/youtube/terms/required-minimum-functionality?hl=ja) ・
[IFrame Player API](https://developers.google.com/youtube/iframe_api_reference?hl=ja) ・
[Player Parameters](https://developers.google.com/youtube/player_parameters?hl=ja) ・
[Developer Policies](https://developers.google.com/youtube/terms/developer-policies?hl=ja)

このコードで守っている細かい決まり（全画面・origin・iOS 版や web デモと揃える動き）は [CLAUDE.md](CLAUDE.md)。

## ビルド

- **JDK 21**
- **Android SDK**。この repo は SDK を持たない（toolkit の [ADR 0006](https://github.com/kinjo-ryura/handball-toolkit/blob/main/docs/adr/0006-android-distribution.md) 決定 1）。
  場所は `ANDROID_HOME` か `local.properties`（コミットしない）で渡す
- ABI は **arm64-v8a 単独**（ADR 0006 決定 5）。エミュレータも同 ABI の AVD が要る
- Rust / NDK は要らない（コアの `.so` は `.aar` に入っている）

```sh
echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties
sdkmanager "platforms;android-37.2" "build-tools;37.0.0"

# コアの .aar を Releases から落とす（app/libs/ はコミットしない）。版は app/build.gradle.kts から読む
ver=$(sed -n 's/.*files("libs\/handball-toolkit-\(.*\)\.aar").*/\1/p' app/build.gradle.kts)
mkdir -p app/libs
gh release download "v$ver" --repo kinjo-ryura/handball-toolkit --pattern '*.aar' --dir app/libs

./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### nix を使う場合（任意）

`nix develop`（direnv なら `direnv allow`）で JDK が入る。その中でも **`./gradlew` を使う**。
Gradle の版を決めるのは wrapper で、flake の `gradle` を直接叩くと fork 先と違う版で回りうる。

### バージョンの対応関係

**README とビルド定義のコメントに、依存の版を書かない。** 依存を上げるのは Dependabot で、書き換えるのはビルド定義だけなので、
写した版は古いまま残る。CI の `scripts/check-readme-versions.py` が落とす
（手元では `python3 scripts/check-readme-versions.py --root . README.md`）。
SDK のレベル（compileSdk / targetSdk / minSdk / build-tools）は Dependabot が上げず、検査も見ないので書いてよい。

| | どこで決まるか | 上げるときに見ること |
|---|---|---|
| Gradle | `gradle/wrapper/gradle-wrapper.properties` | AGP ごとに要求する最低版がある（AGP のリリースノート）。配布物の SHA-256 も同じファイルで固定 |
| Kotlin | ルートの `build.gradle.kts` の `org.jetbrains.kotlin.plugin.compose` | Kotlin の版を書く場所は無く、Compose コンパイラプラグインの版がそのまま Kotlin の版になる（下記） |
| KSP | ルートの `build.gradle.kts` の `com.google.devtools.ksp` | 版は Kotlin と別系列。対応する Kotlin の範囲は KSP のリリースノート |
| handball-toolkit | `app/build.gradle.kts` の `files("libs/…")` と `toolkitAarSha256` | Dependabot からは見えない。手で上げる（「変更の出し方」） |
| compileSdk | `app/build.gradle.kts` | minor まで書く（下記） |
| minSdk | `app/build.gradle.kts`（24） | コアの API に `java.time` が出るので、26 未満では `coreLibraryDesugaring` が要る |

ほかの依存は `app/build.gradle.kts` の行とコメント。

**Kotlin プラグイン（`org.jetbrains.kotlin.android`）は宣言しない。** AGP 9.0 から Kotlin サポートが
[AGP に内蔵され](https://kotl.in/gradle/agp-built-in-kotlin)、宣言しているとビルドが止まる。今の Kotlin の版を見るには:

```sh
./gradlew buildEnvironment | grep kotlin-gradle-plugin   # <AGP の既定の版> -> <Compose コンパイラプラグインの版>
```

**compileSdk の minor を上げるときは 3 か所を揃える**: `app/build.gradle.kts` の `minorApiLevel`・`ci.yml` の
`platforms;android-37.N`・上の `sdkmanager` の行。API 37 からプラットフォームは minor 付きで配られ、`android-37` というパッケージは無い。
上げる契機は、Dependabot の PR が `:app:checkDebugAarMetadata` で落ちたとき（依存が「compileSdk 37.N 以上」を要求している）。

## アイコン

意匠は iOS 版と同じ。唯一の出どころは `res/drawable/ic_launcher_foreground.xml` と `ic_launcher_background.xml`（色と形の根拠は冒頭のコメント）。

**PNG（API 24/25 用）は手で編集しない。** ベクター XML を直してから作り直す:

```sh
scripts/generate-launcher-icons.sh   # macOS + Google Chrome
```

テーマアイコンの `ic_launcher_monochrome.xml` は、形を変えたら手で前景に合わせる。

## 変更の出し方

**`main` へは直接 push できない**（ruleset `protect-main`: PR 必須 + CI の `check` 必須。オーナーも bypass できない）。
ブランチを切って PR を出す。

- **CI のジョブ名 `check` は ruleset の required status check と一致させる。** 片方だけ変えると、PR が永久に merge できなくなる
- **CI の Action は完全な commit SHA で書く。** リポジトリの設定で必須にしてあり、タグ参照に戻すと CI が起動しない。追随は Dependabot。
  手で引くときの落とし穴は `ci.yml` のコメント
- **コアの `.aar` を上げるときは `app/build.gradle.kts` の 2 行**（`files("libs/…")` と `toolkitAarSha256`）を一緒に直す。
  CI が Release から落とした `.aar` を照合する（Release のアセットは後から差し替えられるため）

### リリースを出すとき

1. **配布する APK を実機かエミュレータに入れて通す**: 一覧の取得 → 動画つきの試合を開く（YouTube 再生）→ 行タップのシーク。
   release は R8 で minify していて、reflection 経由の参照の壊れはビルドが通っても動かすまで分からない。
   logcat に `UnsatisfiedLinkError` / `ClassNotFoundException` が出たら、`app/proguard-rules.pro` に keep を足し、何が壊れたかを 1 行添える
2. **署名した APK の SHA-256**（`shasum -a 256 handball-recorder-android.apk`）を Release 本文に書く。
   前の回の値を残さない（合わない値は、確かめた人に偽の警告を出す）
3. **Release 本文の「ライセンス」節に案内ページを書く**:

   ```
   このアプリに含まれるオープンソースソフトウェアのライセンス表示: https://hand-plus.com/handball-recorder/licenses/
   ```

- **`.sha256` を Release 資産に同梱しない。** APK を差し替えられる者は、同じ場所のチェックサムも差し替えられる。
  基準値は、差し替えに痕跡が残る所（この README の履歴）に置く
- **署名証明書のフィンガープリントを直すのは、鍵を替えたときだけ。** この README の表と
  https://hand-plus.com/handball-recorder/android/ の両方を直す。鍵を替えるのは `applicationId` を変えるときと同時になる

## セキュリティ上の問題を見つけたら

公開 Issue ではなく、[SECURITY.md](SECURITY.md) の手順（GitHub の Private vulnerability reporting）で報告してください。

## ライセンスと fork について

**MIT**（コアの handball-toolkit も MIT）。fork して自分の名前で公開すること、課金することを含めて自由に使ってよい。
ランチャーアイコンも同じ扱いで、別名で公開するときに差し替える義務はない。

### 依存の OSS ライセンス表示

APK に入る依存のライセンスの一覧と本文を、APK に同梱している（Android 側はビルドのたびに POM から起こし、コアの Rust 側は `.aar` が持ってくる）。
利用者へは [hand-plus.com の案内ページ](https://hand-plus.com/handball-recorder/licenses/)（一覧画面の右上 ⋮ →「OSS ライセンス」）が届ける。

- **案内ページの URL を変えない。** MPL-2.0（コアの依存）と GPL（desugar_jdk_libs）の「ソースの入手方法を知らせる」をこのページが担い、
  配った APK が開き続ける
- **一覧を手で書かない。** 依存を足しても引いても、次のビルドで変わる
- **ライセンスでビルドが止まったら、名前を足して通す前に、その依存を入れてよいかを判断する。** 入れるなら、本文
  （`app/third-party-licenses/`）と案内ページも直す。POM が複数を挙げる依存は、選択か併用かを確かめてから `chosenLicensesByModule` に足す
- **desugar_jdk_libs**（`java.time` を Android 7 で動かすためのもの）は GPLv2 + Classpath Exception。本文は
  [google/desugar_jdk_libs](https://github.com/google/desugar_jdk_libs) の `LICENSE` に、`java.time` のソースに添えられた
  JSR-310 の表示を足したもの
