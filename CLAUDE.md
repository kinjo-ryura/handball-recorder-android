# CLAUDE.md

HandballRecorder の Android 版。使う人と fork する人への案内は [README.md](README.md)。
今の作りはコードとコメントが正で、ここに書くのは、コードを読んでも分からない決まりだけ。

## 触る前に — 壊すと高くつくもの

### YouTube の規約（RMF）

破ると、YouTube の API を使う資格を失いうる。出典は README「YouTube 連携（RMF）」。

1. **プレーヤーのコントロールを隠さない。** `initPlayer` の `minimalControls` は iOS から形だけ持ち込んだもので、
   ネイティブ側は常に `false` を渡す。通し再生でも、全画面ボタンが効かないときでも、隠して解決しない
2. **YouTube の UI・attribution を覆うものを乗せない。** 再生できないときの注記も枠の下に出す。全画面の上にも何も重ねない
3. **広告やリンクをブロックしない。**
4. **音声だけを抜き出して再生しない。**
5. **`YT.Player` の公式メソッドとイベントだけを使う。** `document.querySelector('video')` のような内部 DOM アクセスや、
   低レベルの `postMessage` は規約違反

### baseUrl と origin は app-origin にする

`loadDataWithBaseURL` の baseUrl と `playerVars.origin` には、applicationId から組んだ
**`https://com.handplus.handballrecorder`** を渡す。動作確認のためでも書き換えない。
`http://127.0.0.1` や `file://` にすると、公開 URL でなら再生できる動画が `onError` 150 で弾かれ、
「投稿者が埋め込みを無効にしている」ように見える。

### 全画面

`YT.Player` の全画面ボタンは要求を出すだけで、応えるのはホスト側（`WebChromeClient.onShowCustomView` / `onHideCustomView`）。

- **`MainActivity` の `configChanges` を外さない。** 向きが変わるたびに Activity が作り直され、動画が頭に戻る。
  全画面は入るときに横へ固定するので、入った瞬間に再生成が走って成立しない
- **抜ける経路（プレーヤーの縮小ボタン・戻るキー・画面を離れる）は、すべて `WebViewFullscreenHost.hide()` を通す。**
  漏れると、一覧へ戻った後も横向き固定・システムバー非表示のままになる
- 渡された view は `window.decorView` へ直接 add し、Compose のツリーに載せない（寿命と付け外しの順序は Chromium が決める）

### iOS・web と揃える規則

動画の見せ方は、iOS 版・web デモと同じにする。**片方だけ変えない**（同じ試合が、開く場所で違う動きになる）。

- **行タップは 3 秒手前、通し再生の 1 クリップは 4 秒前〜2 秒後。** 用途が違う別の定数で、1 つにまとめない
- **重なっているクリップへはシークしない。** 6 秒未満の間隔の 2 件は重なるので、頭へ飛ぶと巻き戻って同じ映像を 2 度流す
- **通し再生に載せるのは得点・シュートミス・メモの 3 種で、カード類は載せない。** 正は iOS。web デモは今は全種を載せていて、ここだけ揃っていない
- **シーン一覧には全部の記録を出す**（落とすと「取りこぼした」ように見える）。だから行数とクリップ数は一致しない。
  行とクリップの対応は `factId` で取る（行番号で取ると、カードの数だけずれる）
- **行タップだけは web デモと意図的に違う。** 止まっているときはその場面へのシーク、通し再生中はそのシーンからの再開
- **得点差の推移の向きは iOS と同じ**（左がホームのリード・右がアウェイのリード・上が試合の開始）

## 画面を変えるとき

- **画面が変わる変更は、変える前と後のスクショを PR に貼り、人が見てから merge する。** ブランチは `screen/<Issue 番号>` にする
- 画面を足した・消したら、画面の一覧 `docs/screens.json` と `ScreenCatalogTest` も同じ commit で直す。
  撮れない画面は、一覧の `unshot` に理由を書く
- 画面の composable は、状態だけを受け取る形を残す（`ViewModel` を渡す形しか無いと、試しのデータで描けず撮れない）

## テスト

**回し方は `/test` skill（`.claude/skills/test/`）が唯一の正。** ここには写さない。
