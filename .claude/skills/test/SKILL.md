---
name: test
description: handball-recorder-android（HandballRecorder の Android 版）のテストを回す。「テストして」「テスト回して」「push 前のテスト」が Android 版に向いているときに使う。
allowed-tools: Bash(nix develop *), Bash(./gradlew *), Bash(python3 scripts/check-readme-versions.py *), Bash(git status *), Bash(git diff *)
---

# テスト実行

回し方はこの skill が唯一の正（`CLAUDE.md` と README には写さない）。

Gradle は `./gradlew` で打つ（版を決めるのは wrapper）。JDK が手元に無ければ `nix develop -c` を前に付ける。
コアの `.aar` が `app/libs/` に無いと組めない（入れ方は README「ビルド」）。

| 段 | いつ | 何を回すか |
|---|---|---|
| 普段 | コードを変えたら | 単体テスト |
| push 前 | PR を出す前 | CI の `check` と同じもの全部 |

```sh
# 普段
./gradlew :app:testDebugUnitTest --console=plain

# push 前（.github/workflows/ci.yml の check と同じ。食い違ったら ci.yml が正）
python3 scripts/check-readme-versions.py --root . README.md
./gradlew :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:lintDebug --console=plain
```

- 単体テストは JVM の上で回り、端末もエミュレータも要らない。見ているのは純関数へ切り出した部分と、画面が描けるか（見た目の良し悪しは見ない）で、
  `WebView`・YouTube の再生は通らない
- 画面を変えるなら、変える**前**に `./gradlew :app:testDebugUnitTest --tests '*ScreenCatalogTest' -PscreenCatalog=before --console=plain`、
  **後**に `-PscreenCatalog=after` で回す。全画面のスクショが `app/build/screen-catalog/<before か after>/` に出る
- 動画と全画面は写らない。変えたら、debug の APK を端末かエミュレータに入れて動かす
- release は R8 を通る。ビルドが通っても reflection 経由の壊れは動かすまで分からない（README「リリースを出すとき」）
