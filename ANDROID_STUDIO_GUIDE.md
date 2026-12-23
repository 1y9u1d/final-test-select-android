# Android Studio 工程与维护说明（v3.6.0）

Android Studio 工程位于 **`android-ui/`**，是一个 Gradle 多模块工程：

- `:app`：Compose 界面、ViewModel、Room 用户库、HTTP、文件访问
- `:quiz-core`：Java library，通过 `sourceSets` 直接引用上级 `src/main/java` 中的
  `domain`、`core`、`interaction`、`port` 纯 Java 核心（Maven 控制台共用同一份源码）

## 在 Android Studio 中打开

1. 启动 Android Studio，选择 **File → Open…**。
2. 选择本仓库的 `android-ui` 目录（里面有 `settings.gradle.kts`、`gradlew.bat` 和 `app/`），
   **不是**仓库根目录。
3. 等待 Gradle Sync。Gradle JDK 选 17 或更高；本机 JDK 24 验证通过。若 Android Studio 的 Gradle JDK 不是它，
   可在 **Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK** 切到本机 JDK 24。
   如提示缺少 Android SDK Platform 37 或 Build-Tools，按 Android Studio 的提示安装。
4. `local.properties` 含本机 `sdk.dir`；换电脑时删除它让 Android Studio 重新生成即可（已被 git 忽略）。
5. **保留仓库结构**：`:quiz-core` 需要上一层的 `src/main/java`。如果只把 `android-ui` 单独拷走，
   会找不到共享 Java 核心。需要移动时请把 `android-ui/` 与 `src/main/java/` 一起带上。

打开后用 Android Studio 的 Run 按钮运行 `app`，或：

```powershell
cd android-ui
.\gradlew.bat :app:assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

## 更新 APK 内置 database.db

APK 中唯一的内置题库资产：

```text
android-ui/app/src/main/assets/databases/question_bank.db
```

### 一键同步（从仓库根目录的 data/database.db）

```powershell
cd android-ui
.\gradlew.bat :app:syncBundledQuestionBank
.\gradlew.bat :app:assembleDebug
```

`syncBundledQuestionBank` 会把上级 `data/database.db` 复制为
`app/src/main/assets/databases/question_bank.db`，不会改变数据库结构。

> 当前状态备注：打包资产已是 6 个科目 / 2101 道题（`metadata.system_version=v3.5_build261222_24`），
> 根目录 `data/database.db` 仍是旧的 13 科目 / 3477 道题副本。现在运行一键同步会用旧副本覆盖打包资产；
> 如果要换入自己的新 `database.db`，请先把它放到 `data/database.db` 或直接覆盖资产。

### 手动替换

直接用自己的新 SQLite 题库覆盖
`android-ui/app/src/main/assets/databases/question_bank.db`，然后重新构建 APK。

新库必须符合原 app 的题库结构：包含 `metadata`、`table_headers` 以及
`table_headers.title` 指向的科目表；科目表列包含
`index, chapter, type, title, a, b, c, d, e, answer`。

### 升级后谁会使用新题库

- 默认情况（没有在设置页“导入题库”）：重新安装并启动后，
  `QuestionBankAssetInstaller` 比较内置资产的 SHA-256，发现改变会自动替换 App 私有题库副本。
- 如果设备上在设置页导入过自定义题库，该题库优先于内置资产，**不会**自动被新打包的
  `database.db` 覆盖。到设置页点“清除所有数据”，或执行
  `adb shell pm clear com.example.quiz`，即可恢复到新版内置题库。
- `done`/`wrong` 按科目 id 和题目位置记录。新题库若改动科目或题目顺序，旧进度可能错位；
  发布题库变更时建议同时清除学习数据。设置页的“导入题库”会自动清除学习进度。
- 设置页的“题库版本 v3.5_build261222_24”来自题库的 `metadata.system_version`，和 App 的 `versionName` 无关；
  如需要改题库版本，用 SQLite 工具更新 `metadata.system_version`。

## 更改版本号

只改 [`android-ui/app/build.gradle.kts`](android-ui/app/build.gradle.kts) 的 `defaultConfig`：

```kotlin
defaultConfig {
    applicationId = "com.example.quiz"
    minSdk = 24
    targetSdk = 37
    versionCode = 37       // 每次发版必须递增的整数
    versionName = "3.7.0"  // 设置页/关于页自动显示“应用版本 3.7.0”
}
```

首页和设置页读取 `BuildConfig.VERSION_NAME`（`buildFeatures.buildConfig = true`），
不需要再改 `strings.xml`；原 `app_version_short` 资源已移除。

改完后在 Android Studio 中 **Build → Build APK(s)**，或执行
`.\gradlew.bat :app:assembleDebug`。确认包信息：

```powershell
adb shell dumpsys package com.example.quiz | Select-String "versionCode=|versionName="
```

当前交付为 `versionCode = 36`、`versionName = "3.6.0"`。首页显示题库版本（来自题库 `metadata.system_version`），
设置页底部/关于页显示应用版本 `3.6.0`。

最新版本的新增功能（多选方形框、答对自动下一题、拖拽滑动、设置页用户数据导入导出、关于页、删除题库修复）
见 [`android-ui/README.md`](android-ui/README.md) 的“v3.6.0 修复与优化”和“验证记录”。

更完整的架构、数据层、设置页与真机验收说明见 [`android-ui/README.md`](android-ui/README.md)。
