import groovy.json.JsonOutput
import javax.xml.parsers.DocumentBuilderFactory
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.result.ResolvedArtifactResult
import org.gradle.api.artifacts.type.ArtifactTypeDefinition
import org.gradle.maven.MavenModule
import org.gradle.maven.MavenPomArtifact
import org.w3c.dom.Element

plugins {
    // Kotlin は AGP 9 の内蔵サポートが供給するので、`org.jetbrains.kotlin.android` は
    // 宣言しない（宣言するとエラーで止まる。理由はルートの build.gradle.kts）。
    id("com.android.application")
    // 画面は Jetpack Compose。版はルートの build.gradle.kts が持つ（Kotlin と同一）。
    id("org.jetbrains.kotlin.plugin.compose")
    // Room の DAO 実装生成（kapt ではなく KSP）。
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.handplus.handballrecorder"
    // API 37 からプラットフォームは minor 付きで配られる（`platforms;android-37.0` /
    // `37.1` / `37.2`…）。`compileSdk = 37` と書くと minor 無しの `android-37.0` を指すので、
    // minor は `minorApiLevel` で書く。**変えたら CI の setup-android の `platforms;android-37.<minor>`
    // と README の sdkmanager の行も同じ minor にすること**（パッケージが無いと Gradle が落ちる）。
    //
    // minor を上げる契機は依存の AAR メタデータ（`checkDebugAarMetadata`）。Compose などの新しい版が
    // 「compileSdk 37.N 以上」を要求すると、Dependabot の PR がこの task で落ちる（handball-project#843）。
    // compileSdk は使える API を増やすだけで、実行時の挙動（targetSdk）と対応端末（minSdk）は変わらない。
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    // 明示しないと AGP の既定の版を要求され、SDK に無ければ落としに行く。CI の build-tools と揃える。
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "com.handplus.handballrecorder"
        // ADR 0006 決定 2 の暫定値をそのまま確定値として採用する（NDK リンカの
        // API レベルと一致させる）。java.time が API 26 未満で使えない点は
        // coreLibraryDesugaring で解消する（下記）。
        minSdk = 24
        targetSdk = 37
        versionCode = 3
        versionName = "0.3"

        // ADR 0006 決定 5: arm64-v8a 単独。
        ndk { abiFilters += "arm64-v8a" }
    }

    buildTypes {
        release {
            // R8 で minify + リソース削減（handball-project#285）。配布 APK から未使用コードと
            // クラス名・文字列を落とし、露出面を小さくする。
            //
            // **keep ルールが要るものは 2 つあり、どちらも消費側で書かない**:
            //   - JNA（`Native.register` の reflection）と UniFFI 生成コード → コアの `.aar` が
            //     consumer ProGuard ルールとして同梱している（handball-toolkit の
            //     `android/toolkit/consumer-rules.pro`）
            //   - Room の生成 DAO / DB 実装 → room-runtime の同梱ルール
            // アプリ固有の追加ルールは proguard-rules.pro（いまは空。足すときは理由を書く）。
            //
            // **CI は assembleRelease まで回すが、R8 が壊すのは実行時（reflection）なので
            // ビルドが通っても保証にならない。** 版を上げたら release ビルドを実機 /
            // エミュレータに入れて YouTube 再生とデータ取得まで通すこと（README「リリースを出すとき」）。
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // 署名設定は置かない。ここは APK を直配布するリポジトリなので、debug 鍵で
            // 署名された release が「配布できる成果物」に見えてしまうほうが有害
            // （配布用の署名鍵は Releases を出すときに別途用意する）。
        }
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        // 画面を JVM で描くテスト（ScreenCatalogTest）が、アプリのテーマと文言を読む。
        unitTests.isIncludeAndroidResources = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // 生成 Kotlin の API 面に java.time.Instant が出る（UtcDateTime = java.time.Instant）。
        // java.time は API 26 以降の標準ライブラリなので、minSdk 24 では desugaring が要る。
        // 外部シェル実装者向けの注意点として README にも記載している。
        isCoreLibraryDesugaringEnabled = true
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    packaging {
        jniLibs {
            // .aar が同梱してくる .so を strip しない。panic = "abort"（ADR 0006 決定 4）
            // ではコアの panic が Kotlin 例外ではなくネイティブ abort になるため、
            // シンボルが残っているかどうかがそのまま診断可否になる。
            keepDebugSymbols += "**/*.so"
        }
    }
}

// ── 依存の OSS ライセンス本文を APK に同梱する（handball-project#654）──
// コアの .aar は Rust 側の依存の一覧（assets/handball_toolkit/third-party-licenses.json）を
// 同梱してくるが、Android 側の依存（AndroidX / Kotlin / kotlinx-coroutines / JNA /
// desugar_jdk_libs）は入っていない。APK に入る依存を POM から起こし、本文と合わせて
// assets/third-party-licenses.json に書き出す。**一覧を手で書かない**（依存が変わると古くなる）。
//
// 利用者へは hand-plus.com の案内ページ（一覧画面の ⋮ →「OSS ライセンス」）が届ける。
// GPL / MPL の「ソースの入手方法を知らせる」はそのページが担う。

// POM の `<license><name>` → SPDX の名前。**ここに無い名前が出たらビルドを止める**（新しい種類の
// ライセンスを黙って配らない）。足すときは先にその依存を入れてよいかを判断し、本文
// （app/third-party-licenses/）と hand-plus.com の案内ページも合わせて直す。
val pomLicenseIds = mapOf(
    "Apache-2.0" to "Apache-2.0",
    "The Apache Software License, Version 2.0" to "Apache-2.0",
    "The Apache License, Version 2.0" to "Apache-2.0",
    "BSD-3-Clause" to "BSD-3-Clause",
    "GNU General Public License, version 2, with the Classpath Exception" to
        "GPL-2.0-only WITH Classpath-exception-2.0",
    "LGPL-2.1-or-later" to "LGPL-2.1-or-later",
)

// POM が複数のライセンスを挙げる依存のうち、1 つを選んで受けるもの。POM の形からは選択（OR）か
// 併用（AND）かが分からないので、ここに無い依存が複数を挙げたらビルドを止める。
val chosenLicensesByModule = mapOf(
    // JNA は Apache-2.0 と LGPL-2.1 の選択。LGPL は利用者が差し替えて再リンクできる形での配布を
    // 求めるので、Apache-2.0 で受ける。
    "net.java.dev.jna:jna" to "Apache-2.0",
)

androidComponents {
    onVariants { variant ->
        // APK に dex として入る依存だけを数える。BOM（compose-bom など）は版を決めるだけで
        // classes jar を持たないので外れる。コアの .aar はファイル参照で Maven のモジュール
        // ではないので外れる（コアの一覧は .aar 自身が同梱している）。
        val runtimeArtifacts = variant.runtimeConfiguration.incoming.artifactView {
            attributes { attribute(ArtifactTypeDefinition.ARTIFACT_TYPE_ATTRIBUTE, "android-classes-jar") }
        }.artifacts.resolvedArtifacts
        // desugar_jdk_libs は実行時クラスパスに居ない。L8 が別の dex にして APK へ入れる。
        val desugarArtifacts = configurations.named("coreLibraryDesugaring")
            .flatMap { it.incoming.artifacts.resolvedArtifacts }
        val task = tasks.register<GenerateThirdPartyLicenses>(
            "generate${variant.name.replaceFirstChar(Char::titlecase)}ThirdPartyLicenses",
        ) {
            pomLicenses.set(
                runtimeArtifacts.zip(desugarArtifacts) { runtime, desugar ->
                    pomLicenseNames(
                        (runtime + desugar)
                            .mapNotNull { (it.id.componentIdentifier as? ModuleComponentIdentifier)?.displayName }
                            .toSortedSet(),
                    )
                },
            )
            licenseIds.set(pomLicenseIds)
            chosenLicenses.set(chosenLicensesByModule)
            licenseTextDir.set(layout.projectDirectory.dir("third-party-licenses"))
        }
        variant.sources.assets?.addGeneratedSourceDirectory(task, GenerateThirdPartyLicenses::outputDir)
    }
}

// DB の形を版ごとに残す（migration は前の版の形から書く）。
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    // ── コア ──
    // 配布された .aar を app/libs/ に置いて参照する（入れ方は README「ビルド」）。
    implementation(files("libs/handball-toolkit-0.23.0.aar"))
    // 上の .aar の SHA-256（handball-project#285）。CI は Release から落とした .aar をこれと照合する
    // （Release のアセットはタグと違って後から差し替えられるので、版だけでは真正性を担保できない。
    // Gradle wrapper の distributionSha256Sum と同じ思想）。**版を上げるときは 2 行セットで直す**:
    //   shasum -a 256 app/libs/handball-toolkit-<版>.aar
    // 手元でコアを直して build_aar.sh の出力を置いたときは一致しないが、照合は CI だけで行うので
    // ローカルビルドは止まらない。
    // toolkitAarSha256 = 29ef241887587d8bd8efdccaf1974ad21aedb59699e1b8db006e8e369b8dbd6b

    // .aar ファイル単体は依存情報を運ばない（運ぶのは Maven の POM で、ローカルファイル
    // 参照では POM が介在しない）。そのため利用側がこの 2 つを自分で宣言する必要がある。
    // 生成コードが Native.register で .so を dlopen するのに JNA、suspend 関数に coroutines。
    implementation("net.java.dev.jna:jna:5.19.1@aar")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")

    // ── 画面（Jetpack Compose / Material 3）──
    // BOM が版をまとめて決めるのは **androidx.compose.* だけ**。activity / lifecycle /
    // navigation は BOM の管轄外なので個別に版を書く（README「バージョンの対応関係」。版は README に写さない）。
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    // @Preview のレンダラは debug ビルドにだけ入れる（release へ持ち込むと無駄に太る）。
    debugImplementation("androidx.compose.ui:ui-tooling")

    // 全画面のシステムバー制御（WindowInsetsControllerCompat）で直接使う。activity /
    // lifecycle が推移的に持ち込んでもいるが、**使うものは自分で宣言する**（推移で
    // 手に入るかどうかは相手の都合で変わる）。版は現状の解決結果に合わせてある。
    implementation("androidx.core:core-ktx:1.20.0")

    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    implementation("androidx.navigation:navigation-compose:2.10.2")

    // ── 永続化（シェルの責務。コアは DB を所有しない）──
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")

    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")

    // ── 単体テスト（JVM 上で回る。Android 実機 / エミュレータは要らない）──
    // CI の `check` が `:app:testDebugUnitTest` を回すので、テストが 0 件のままにならないよう
    // ここで実行系を宣言する。**アプリ本体の依存は増やさない**（testImplementation は APK に入らない）。
    testImplementation("junit:junit:4.13.2")
    // `factLog` の ORDER BY をコアと共有する fixture と突き合わせる（FactPersistenceOrderTest。
    // handball-project#405）。JVM には Android の SQLite が無いので sqlite-jdbc で同じ SQL を実行する。
    testImplementation("org.xerial:sqlite-jdbc:3.55.0.0")
    // 画面のスクショを端末なしで撮る（ScreenCatalogTest）。
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.test:monitor:1.8.0")
    testImplementation("org.robolectric:robolectric:4.18.1")
}

// ScreenCatalogTest が撮った画面の置き場。`-PscreenCatalog=before` のように名前を付けた分は、ほかの回が消さない。
// 出力として宣言しないと、ビルドキャッシュが効いた回に画像が残らない。
val screenCatalogDir = layout.buildDirectory.dir("screen-catalog/${providers.gradleProperty("screenCatalog").getOrElse("latest")}")
tasks.withType<Test>().configureEach {
    outputs.dir(screenCatalogDir)
    val dir = screenCatalogDir.get().asFile
    systemProperty("screenCatalogDir", dir.path)
    systemProperty("robolectric.pixelCopyRenderMode", "hardware")
    environment("ANDROID_LOG_TAGS", "*:e")
    // 消した画面の画像を残さない。
    doFirst { dir.deleteRecursively() }
    // テストが落ちるとここへ来ない。この印が無い画像は、落ちたテストの画面が欠けている。
    // ScreenCatalogTest を外して回したときは、撮っていないので置き場も無い。
    doLast { if (dir.isDirectory) dir.resolve("complete").createNewFile() }
}

/**
 * 依存（`group:artifact:version`）ごとに、POM の `<licenses>` が挙げるライセンス名を返す。
 * 自分の POM に無ければ親 POM（`<parent>`）をたどる（Guava の listenablefuture など）。
 */
fun pomLicenseNames(modules: Set<String>): Map<String, List<String>> {
    val found = sortedMapOf<String, List<String>>()
    // 読む POM → その答えを待っている依存
    var pending: Map<String, List<String>> = modules.associateWith { listOf(it) }
    repeat(5) {
        if (pending.isEmpty()) return found
        val poms = resolvePoms(pending.keys)
        val next = mutableMapOf<String, MutableList<String>>()
        for ((coordinates, owners) in pending) {
            val pom = poms[coordinates] ?: throw GradleException("$coordinates の POM を取得できませんでした。")
            val root = DocumentBuilderFactory.newInstance()
                .apply { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                .newDocumentBuilder().parse(pom).documentElement
            val names = root.child("licenses")?.children("license")
                ?.mapNotNull { it.child("name")?.textContent?.trim() }
                .orEmpty()
            if (names.isNotEmpty()) {
                owners.forEach { found[it] = names }
            } else {
                val parent = root.child("parent")
                    ?: throw GradleException("${owners.joinToString()} の POM（親を含む）にライセンスがありません。")
                val parentCoordinates = listOf("groupId", "artifactId", "version")
                    .joinToString(":") { parent.child(it)?.textContent?.trim().orEmpty() }
                next.getOrPut(parentCoordinates) { mutableListOf() } += owners
            }
        }
        pending = next
    }
    throw GradleException("親 POM を 5 段たどってもライセンスが見つかりません: ${pending.values.flatten()}")
}

fun resolvePoms(modules: Collection<String>): Map<String, File> {
    val query = dependencies.createArtifactResolutionQuery()
    modules.forEach { coordinates ->
        val (group, name, version) = coordinates.split(":")
        query.forModule(group, name, version)
    }
    return query.withArtifacts(MavenModule::class.java, MavenPomArtifact::class.java).execute()
        .resolvedComponents
        .associate { component ->
            component.id.displayName to component.getArtifacts(MavenPomArtifact::class.java)
                .filterIsInstance<ResolvedArtifactResult>().single().file
        }
}

fun Element.children(tag: String): List<Element> =
    (0 until childNodes.length).map(childNodes::item).filterIsInstance<Element>().filter { it.tagName == tag }

fun Element.child(tag: String): Element? = children(tag).firstOrNull()

/**
 * 依存のライセンス一覧と本文を `third-party-licenses.json` に書き出す。形はコアの
 * `handball_toolkit/third-party-licenses.json` に揃える（`licenses[]` に本文、`libraries[]` が
 * `licenseIndexes` で参照する。同じ本文は 1 件にまとめる）。
 */
abstract class GenerateThirdPartyLicenses : DefaultTask() {
    /** 依存（`group:artifact:version`）→ POM が挙げるライセンス名。 */
    @get:Input
    abstract val pomLicenses: MapProperty<String, List<String>>

    /** POM のライセンス名 → SPDX の名前。 */
    @get:Input
    abstract val licenseIds: MapProperty<String, String>

    /** `group:artifact` → 複数のライセンスから選んで受けるもの。 */
    @get:Input
    abstract val chosenLicenses: MapProperty<String, String>

    /**
     * 本文。`<group>/<artifact>/<SPDX>.txt` があればそれを、無ければ `<SPDX>.txt` を使う
     * （SPDX の空白は `-`）。BSD のように著作権表示が本文の一部になるものは依存ごとに置く。
     */
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val licenseTextDir: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val textDir = licenseTextDir.get().asFile
        val licenses = mutableListOf<Map<String, String>>()
        val licenseIndexes = mutableMapOf<File, Int>()
        val libraries = pomLicenses.get().toSortedMap().map { (coordinates, names) ->
            val (group, artifact, version) = coordinates.split(":")
            val module = "$group:$artifact"
            val ids = names.map { name ->
                licenseIds.get()[name] ?: throw GradleException(
                    "$coordinates のライセンス「$name」は、受け入れる一覧（app/build.gradle.kts の pomLicenseIds）にありません。",
                )
            }.distinct()
            val chosen = chosenLicenses.get()[module]
            val applied = when {
                chosen != null -> {
                    if (chosen !in ids) throw GradleException("$coordinates で選んだ $chosen が POM にありません（POM: $ids）。")
                    listOf(chosen)
                }
                ids.size > 1 -> throw GradleException(
                    "$coordinates の POM は複数のライセンスを挙げています（$ids）。選択か併用かを確かめ、" +
                        "選択なら app/build.gradle.kts の chosenLicensesByModule に足してください。",
                )
                else -> ids
            }
            val indexes = applied.map { id ->
                val fileName = "${id.replace(' ', '-')}.txt"
                val text = listOf(textDir.resolve("$group/$artifact/$fileName"), textDir.resolve(fileName))
                    .firstOrNull(File::isFile)
                    ?: throw GradleException(
                        "$coordinates の $id の本文がありません（app/third-party-licenses/$fileName か " +
                            "app/third-party-licenses/$group/$artifact/$fileName）。",
                    )
                licenseIndexes.getOrPut(text) {
                    licenses += mapOf("id" to id, "text" to text.readText())
                    licenses.lastIndex
                }
            }
            mapOf("name" to module, "version" to version, "licenseIndexes" to indexes)
        }
        val json = JsonOutput.toJson(mapOf("schemaVersion" to 1, "licenses" to licenses, "libraries" to libraries))
        outputDir.get().asFile.resolve("third-party-licenses.json").writeText(JsonOutput.prettyPrint(json) + "\n")
    }
}
