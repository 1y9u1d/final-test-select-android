# 刷题 Android 集成版 v3.6.1（Jetpack Compose）

`android-ui/` 是可安装的离线刷题 App，已接入共享 Java 核心。控制台入口仍在上级目录的 Maven 工程中。
App 版本 `versionName = "3.6.1"`（`versionCode = 37`）；只有关于页显示应用版本 3.6.1。
当前打包的内置题库资产是 9 个科目 / 1380 道题，`metadata.system_version = "build261223"`；
首页显示的是该“题库版本”，与 App 版本独立，不要混用。

## 构建与安装

环境：Android Gradle Plugin 9.4.0（内置 Kotlin 2.2.10）、Gradle Wrapper 9.6.0、Compose BOM 2025.10.01、
`compileSdk = targetSdk = 37`、`minSdk = 24`、JDK 17+（本机用 JDK 24 验证）。

```powershell
# 在 android-ui/ 目录
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:lintDebug

# 在仓库根目录，可安装产物：
# android-ui/app/build/outputs/apk/debug/app-debug.apk
adb install -r android-ui\app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.example.quiz/.MainActivity
```

`local.properties` 是机器相关的（SDK 路径），已在 `.gitignore` 中忽略。上级 `.tools/` 中保存了受限环境
使用的 Gradle/Android 缓存和 debug keystore；正常联网环境不需要它。

## 用 Android Studio 打开

`android-ui/` 本身就是 Android Studio 的 Gradle 工程（不是只供命令行构建的脚本）。

1. Android Studio → **File → Open…** → 选择 `android-ui` 目录（里面有
   `settings.gradle.kts` 的目录），不要选仓库根目录。工程包含两个 Gradle module：`:app` 与 `:quiz-core`。
2. 等待 Gradle Sync。Gradle JDK 选 17 或更高，本机用 JDK 24 验证。若 Android Studio 的 Gradle JDK 指向
   其他版本（例如内置 JBR），可在 **Settings → Build, Execution, Deployment → Build Tools → Gradle** 改为本机 JDK 24。
   首次打开时按提示安装 Android SDK Platform 37、Build-Tools 等；Android Studio 会自动生成 `.idea/`。
3. `local.properties` 是机器相关文件（`sdk.dir`）；换电脑时删除它让 Android Studio 重新生成，或改成该机 SDK 路径。
4. `:quiz-core` 通过 `sourceSets` 引用上级的 `src/main/java` 纯 Java 核心。**请保留仓库结构**
   （`android-ui/` 和它上一层的 `src/main/java/` 一起），不要把 `android-ui` 单独拷到别处；
   否则 Gradle 会找不到 `com.example.quiz.domain` 等类。
5. 运行：Android Studio 顶部选择 `app` 与已连接设备后点 Run；构建：**Build → Build APK(s)**，或
   Gradle 工具窗 `app → Tasks → build → assembleDebug`。命令行等价：

   ```powershell
   cd android-ui
   .\gradlew.bat :app:assembleDebug
   # 生成 app/build/outputs/apk/debug/app-debug.apk
   ```

`.idea/`、`.gradle/`、`build/`、`local.properties` 均已忽略，由 Android Studio/Gradle 在本地生成，不需要提交。
项目使用 AGP 9.4.0、Gradle Wrapper 9.6.0、Kotlin 2.2.10 与 Compose BOM 2025.10.01。

## 模块结构

```text
android-ui/
├─ app/        Android Application：Compose、ViewModel、Room、SQLite、HTTP、文件
├─ quiz-core/  java-library：以 sourceSets 引用 ../../src/main/java 的同一份纯 Java 核心
└─ gradle/     Version Catalog
```

`:quiz-core` 引用并编译根 Maven 工程的以下源码，不复制业务规则：

- `com/example/quiz/domain/**`
- `com/example/quiz/core/**`，但排除只在桌面 JVM 可用的 `OpenAiAnalysisService.java`
- `com/example/quiz/interaction/**`
- `com/example/quiz/port/**`
- `com/example/quiz/persistence/DataAccessException.java`

共享类包括 `AnswerEvaluator`、`StatisticsService`、`QuestionBankLoader`、`QuestionShuffler`、
`UserProgress`、`FernetCipher`、`AiAnalysisEngine`、`QuizSessionPlanner` 和 `QuizSessionNavigator`。
`QuizEngine` 仍供控制台使用；Android 刷题使用新加的 `QuizSessionNavigator`，它复用相同的判分器、
组题 planner 和进度语义。桌面 JDBC 与 `OpenAiAnalysisService` 不进入 Android 依赖。

## 可导航刷题会话

旧 `QuizEngine.run` 是单向阻塞循环，不能回跳。本次新增纯 Java `QuizSessionNavigator`：

- `QuizSessionPlanner` 从原 `QuizEngine` 抽出了组题规则，两者共用：顺序/背题→未完成题，乱序→打乱未完成题，
  错题集→`wrong` 的 1 基位置，考试→按题型从 `!done` 池抽取并计算实际满分；
- 导航器以会话 index 保存每题 `AnswerResult`、背题已读状态；
- `submitSingleOrJudge` / `submitMultiple` / `submitFillBlank` 只在显式提交该 index 时调用
  `AnswerEvaluator`、`UserProgress.markCorrect/markWrong` 和 `ProgressStore.save`；
- `score`、三类错误计数、用时、`fullScore/passed` 生成同结构的 `SessionSummary`；
- 背题 `visit(index)` 首次浏览某题才写入错题并保存，重复进入不改动；导航到其它题不会改任何题状态；
- 空队列会直接进入结算；提前点顶部“完成”/返回也按当前已提交答卷结算。顶部“完成”是新的显式结束入口。

### 答题卡跳题与左右滑动

- 答题卡题号来自当前会话的 `session size`。点击题号：关闭答题卡并把 `currentIndex` 设置为 `number - 1`，
  该题已答则显示原答案反馈，未答则回到可作答页面。所有题目的答案状态和草稿都保留。
- 在题目滚动区域**向左滑（手指从右到左）→ 下一题；向右滑 → 上一题**。到达边界时不改变页面。
- 导航不会改变任何题的已答/未答状态、得分或保存进度；多选已勾选集合与填空已输入文本也按题保留。
  已验证：Q5 先勾选两项→滑到 Q6→滑回→再补选一项并提交可判正确；已答 Q1 跳转到 Q5 后再跳回 Q1 仍为已答反馈。
- `SUBMITTING`（答案保存中）和 AI `LOADING / AWAITING_KEY` 时会忽略切题以避免状态交叉；AI 内容已生成后
  可以滑动，滑走等同“继续”，旧题的内容保留为只读，再回来仍能看到。
- 答题卡状态：绿=答对、红=答错、当前题描边=未答且当前；背题已浏览的题用浅蓝 `REVEALED`。
  答题卡只读演示进度与跳转，不提供修改答案或重新判分。

### 顶栏与模式

- 顶部“答题模式 / 背题模式”分段选项卡已移除（`QuizTopBar` 不再包含 `ModeSegmentedControl`）。
  顶栏现在是返回、标题“刷题”、右侧“完成”。
- 背题模式只能从功能选择页的入口进入；会话中不存在切换模式的操作。
- 作答反馈：`下一题`→当前 index+1（若所有题已完成则入口文字为“完成练习”并进入结算）；
  在最后一题但仍有未做题时会跳到第一个未完成题。

## v3.5 新增功能

### AI 解析扩展到答对与背题

- 答对反馈现在也构建 `DetailedExplanationUi`（答案行 + 详解区），因此 `生成解析` 和 `报错` 都显示；
  答错反馈一直有的 `生成解析` 继续保留；背题 `RECITE_REVEALED` 也显示 `生成解析`。
- `onGenerateExplanationClick` 对 `FEEDBACK_CORRECT / FEEDBACK_WRONG / RECITE_REVEALED` 均可发起；
  AI 仍走共享 `AiAnalysisEngine`（per-index AiEntry + Channel），生成中/等 Key 时不可切题，滑动离开时内容保留只读。
- 真机以本地 Mock 验证：答对界面与背题界面点击 `生成解析` 均收到 `/chat/completions` POST 并显示 `AI 解析` 内容。

### 报错纠错（覆盖题库 answer）

- 答对/答错反馈的 `报错` 按钮已恢复（`QuizScreen` 只在两个反馈阶段也显示 `showReportButton`）。
  点击 `onReportClick`：清空该题草稿，`correctingIndex=index`，当前题重新显示为可作答（`isCorrectionMode=true`），
  顶部提示“纠错模式：提交答案后将覆盖题库原答案”，可点“取消纠错”或顶部返回取消。
- 单选/判断点选后、多选/填空按“确认答案”后先弹“确认覆盖题库答案？”；取消不写库并留在纠错态；
  确认后调用 `QuizRepository.updateQuestionAnswer` 把答案写入活动题库该题 `answer` 列，然后重新计算当前题的结果与统计
  （`QuizSessionNavigator.applyQuestionCorrection`，旧结果对分数/错误分类/进度的影响先回滚再应用新结果）。
- 写回时按题型编码原题库约定：单选/判断为原始选项序号字符串（如 `2`），多选为原始选项序号 JSON 整数数组
  （如 `[1, 4]`），填空为可接受答案 JSON 字符串数组。`Question.optionOrigin`（由 `QuestionShuffler` 维护）
  把乱序后的展示选项映射回原始选项编号；**不按选项文本匹配**，重复文本也能正确写入。
- 单纯点击“报错”不改库；必须经过确认覆盖。真机已验证：正确反馈报错→选“错”→确认→成功提示“题库答案已更新”，
  反馈“答案：B”“回答正确”，数据库 `基本级执法资格考试 index=1` 的 `answer` 从 `'1'` 变 `'2'`。
  取消确认仍停留在纠错态、取消纠错回到原反馈，均未写库；答错反馈也显示报错与生成解析。

### 收藏与收藏题库

- `QuizBottomBar` 恢复左下角“收藏”星形按钮（空心星+“收藏”，收藏后实心星+“已收藏”）。
  点击切换当前题的收藏状态，只改变 favorite，不改 answer/done/wrong/得分。
- `user_data.favorite` 为 JSON 整数数组，存 **1 基题号**（与 wrong 相同）。真实库从 v1 升 v2 的迁移是
  `ALTER TABLE user_data ADD COLUMN favorite TEXT NOT NULL DEFAULT '[]'`，不丢原 done/wrong；`favorite` 默认 `[]`。
- 功能选择页新增“收藏题库”：`QuizSessionNavigator.favoriteReview(...)` 按 favorite 题号生成会话队列，
  其它导航/判分/进度语义同普通会话；空收藏可进入空结果页（与错题集同样的既有路径），结算 `modeLabel="收藏题库"`。
  收藏/取消收藏不影响当前收藏题库队列（会话开始时的快照）。
- 真机已验证：收藏 Q1 后 `favorite` 为 `[1]`，收藏题库显示 1/1，能正常作答并以“收藏题库”标签结算；
  收藏按钮可切换回“收藏”，选中的 JSON 列会随切换更新。

### 首页长按：隐藏/删除题库

- 首页列表项改用 `combinedClickable(onClick, onLongClick)`；长按弹出 DropdownMenu：“隐藏题库 / 删除题库”。
- “隐藏”只写入 `SharedPreferences("quiz_home_visibility")` 的 `hidden_subject_ids`，首页过滤掉它；列表底部出现
  “已隐藏题库（N）· 点击查看”，展开后可长按“取消隐藏”或“删除题库”。隐藏与取消隐藏提示通过 `AppDialog.Message` 显示。
- “删除题库”先弹确认框；v3.5 曾是物理删除题目表并 DROP TABLE；v3.6.0 已改为持久删除标记（见下），不再改题库表。
- `clearAllData` 会移除隐藏/删除 prefs 并重建用户库。

## v3.6.0 引入的内容（v3.6.1 的调整见下节）

### 删除题库不再触发“加载失败”

- 根因处理：v3.5 的删除在题库副本上执行 `DELETE`/`DROP TABLE`，本地库状态不一致时下一次 `loadBootstrap()` 会抛错，
  `QuizViewModel` 进入“题库加载失败”。v3.6.0 改用 `SharedPreferences("quiz_home_visibility")` 的
  `deleted_subject_ids` 持久保存删除标记，同时删除该 `user_data` 行的 done/wrong/favorite；**不再对
  `question_bank.db` 做任何删表操作**，因此不会再破坏活动题库。
- `loadBootstrap()` 过滤 `deletedSubjectIds`，并对每个科目 `countQuestions()` 的 `DataAccessException` 容错跳过
  （兼容旧版物理删除可能留下的缺表表头），剩余题库仍能正常进入首页。隐藏 `hidden_subject_ids` 与删除集合独立。
- 删除后首页立即刷新且显示“已删除题库：…”；隐藏/删除状态跨 force-stop 持久；`clearAllData` 和导入题库会清除
  deleted 标记；用户数据导出/导入也会携带这两个集合。
- 真机 v3.6.0：删除“治安学”后首页 5→4 科、提示成功、无加载失败；force-stop 重启仍是 4 科；
  `question_bank.db` 的 `table_headers` 仍为 6 行、6 张科目表均存在；删除标记为 `[1]`。测试后已用备份恢复。

### 多选题方形选项框

- `OptionRow` 依据 `role == Role.Checkbox` 选 `RoundedCornerShape(4.dp)` 正方形框；单选/判断仍为 `CircleShape`。
  正确/错误/选中状态的颜色与图标逻辑不变。真机多选题截图确认五个选项均为方形边框。

### 答对后自动跳到下一题

- **v3.6.1 已改为即时前进**：下面的 900ms 反馈停留与计时器已经被移除；保留此段仅记录 v3.6.0 的引入过程。
- `submitCurrentAnswer` 在判分为正确后调用 `scheduleCorrectAutoAdvance`：先正常显示 `FEEDBACK_CORRECT`
  （“回答正确”+ 报错/生成解析），延迟 `900ms` 自动 `afterAnswerNext()`；连续答对/答到最后会继续或自动结算。
  背题、未答/答错不触发；做题中的任何切题/打开答题卡/收藏/生成解析/报错/点下一题都会取消该计时。
- 自动前进后仍可左右滑回上一题看“答对反馈”并点生成解析或报错（只在提交正确的那一次调度，不会再次自动跳走）。
- 真机：点击正确项后立即截屏为“回答正确，1/60”，约 1.6s 后 dump 已是第 2 题（2/60），没有点“下一题”。

### 左右滑动拖拽效果

- `QuizScreen` 用 `horizontalDrag` Compose 状态记录横向累计位移，通过 `graphicsLayer { translationX;
  alpha = 1 - progress * 0.18f }` 让题目内容跟手横移并轻微淡出；`onDragEnd` 横移达到 64dp 阈值才调用
  `onSwipeNext/Previous`，未达阈值/取消时回弹到 0。`remember(state.bottomBar.currentNumber)` 在换题后
  自动归零；纵向滚动仍由 `verticalScroll` 处理。真机慢滑中间截图可见内容左移，结束时到 3/60。

### 版本显示与“关于”

- 以下版本/设置页展示为 v3.6.0 形态；v3.6.1 已移除设置页重复版本号，官网也已变为可点击链接（见下节）。
- `versionName = "3.6.0"`、`versionCode = 36`。**首页显示 `题库版本 {HomeUiState.version}`**
  （来自 `loadBootstrap().systemVersion`，当前 `v3.5_build261222_24`），不再用 BuildConfig；
  **设置页底部/关于入口显示 `应用版本 3.6.0`**（`BuildConfig.VERSION_NAME`，无 v 前缀）。
- 设置页新增“关于本应用”行（应用图标 + 应用版本）→ `AppDestination.ABOUT` → `AboutScreen`：
  程序矢量图标（`ic_launcher`，88dp）、应用名“刷题”、应用版本 3.6.0、简介“本地离线刷题 · 学习数据仅保存在本机”、
  “官方网站”边框占位符“待补充（官方网站占位符）”、176dp 正方形“赞赏码占位”框及说明。
  占位文本在 `strings.xml` 的 `about_website_placeholder` / `about_donation_placeholder`，后续可直接替换为链接/图片。
- 真机：首页文本为“题库版本 v3.5_build261222_24”；设置底部与关于行均为“应用版本 3.6.0”；
  关于页文本与图标 contentDescription“应用图标”均可见。

### 用户数据导出/导入与覆盖安装保留

- 设置页“数据管理”新增并排按钮“导出用户数据 / 导入用户数据”：
  - 导出：`ActivityResultContracts.CreateDocument("application/json")` 选择保存位置，默认文件名
    `quiz-user-data-yyyyMMdd-HHmmss.json`。内容为 UTF-8 美观 JSON：
    `schemaVersion=1, appVersion, exportedAt, hiddenSubjectIds, deletedSubjectIds, subjects[{subjectId,done,wrong,favorite}]`。
    done 为 0 基，wrong/favorite 为 1 基；**不包含 API Key、URL、模型、提示词等 AI 配置**。
  - 导入：`OpenDocument()` 选 JSON，先弹“确认导入用户数据？”（会覆盖当前 done/wrong/favorite/hidden/deleted，
    AI 配置保持不变）；确认后 `UserDataBackupCodec` 校验 schemaVersion/整数数组/重复项，
    Room 事务内清空并重灌 `user_data`，随后写回隐藏/删除 prefs 并通过 `loadHome` 刷新首页。
- 真机 v3.6.0：导出 5 条科目记录 + hidden `[6]` + deleted `[]`，626 字节；答对一题后导入该 JSON →
  提示“已导入用户数据：5 个科目记录”，原 done/wrong/favorite/hidden 恢复（JSON 空格规范化）。
- 覆盖安装：`adb install -r` v3.6.0 覆盖已安装 v3.5 后，versionCode 35→36、versionName 3.6.0，原有 5 行用户数据、
  隐藏科目 6、学习进度均保留；Room v2 无需迁移，不因升级清数据。后续仅通过 `adb install -r`/
  Android 正常覆盖安装，不卸载即可保留；导出 JSON 可作为额外的备份/搬机手段。

## v3.6.1 优化（当前版本）

- **版本号**：`versionName = "3.6.1"`、`versionCode = 37`，`about`/更新页读取 `BuildConfig.VERSION_NAME`。
- **设置页版本号去重**：删除了设置页题库卡片右侧的“题库版本 …”和页面底部“应用版本 …”两处文本，
  “关于本应用”副标题改为“应用介绍 · 官方网站 · 赞赏码”，不再包含版本。应用版本只在 **关于页**显示；
  首页仍保留“题库版本 build261223”（来自题库 `metadata.system_version`，与 App 版本独立）。
- **答对立即下一题**：移除 `autoAdvanceJob`、`AUTO_ADVANCE_DELAY_MS`（900ms）及所有计时取消逻辑。
  `submitCurrentAnswer` 判对后在主线程直接 `afterAnswerNext()`：普通题直接到下一题，最后一题直接结算；
  不再先显示正确答案停留页。答错仍停留反馈页；手动滑回/答题卡跳回已答对题仍可看反馈并操作解析/报错；
  背题模式仍按原规则浏览，不参与自动跳题。
- **解析文件位置可配置**：新增 `data/AnalysisArchiveSettings.kt`，默认路径
  `/sdcard/Script/analyze.md`，路径存于 `SharedPreferences("quiz_analysis_archive")` 的 `analysis_archive_path`。
  AppContainer 改为传入动态 `fileProvider = { AnalysisArchiveSettings.file(appContext) }`，
  `PrivateAnalysisArchive.append` 每次取当前路径、创建父目录并追加 UTF-8 Markdown。
  设置页新增“AI 解析文件位置”卡片：显示当前路径、“更改位置”弹窗（绝对路径输入、恢复默认路径、保存路径）、
  未授权提示及“授予文件访问权限”。Android 11+ 使用 `Environment.isExternalStorageManager()` 检测所有文件访问权限，
  点击授权打开 `Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION`；Android 10 及以下申请
  `WRITE_EXTERNAL_STORAGE`。`saveAnalysisArchivePath` 校验非空/绝对路径/非目录，创建父目录并试写文件后持久化；
  `clearAllData` 删除当前解析文件并重置回默认路径。`MANAGE_EXTERNAL_STORAGE` 为特殊权限，首次在设置页授权即可。
- **拖拽时渲染上一题/下一题**：`QuizUiState` 新增 `previousQuestion` / `nextQuestion: QuizNeighborUi?`；
  `buildQuizState()` 用 `buildNeighborUi(nav, index±1)` 提供相邻题的题型、题干、选项与填空草稿。
  `QuizScreen` 把内容放进 `Box(Modifier.clipToBounds())`：左拖时把下一题页从 `translationX = 屏宽 + drag`
  滑入，右拖时把上一题页从 `drag - 屏宽` 滑入；当前页随 `horizontalDrag` 位移并淡出 18%，松手达 64dp 才切换。
  邻题页由同版 `QuestionCard` 禁用作答（无确认按钮）渲染；首末题没有相邻页时不凭空显示。
- **官网可点击**：关于页的网站行改为可点击（`LocalUriHandler.openUri`），下划线主色 URL 和右侧箭头；
  当前链接为 `https://github.com/1y9u1d/final-test-select-android`。
- **检查更新页**：设置页“关于”组新增“检查更新”入口 → `AppDestination.UPDATE` → `UpdateScreen`。
  `GitHubReleaseClient` 请求公开 API
  `https://api.github.com/repos/1y9u1d/final-test-select-android/releases/latest`
  （`Accept: application/vnd.github+json`、`User-Agent`），404 显示“暂无 GitHub Release”。
  `AppVersionComparator` 解析 `vX.Y.Z` 数值逐段比较当前 `versionName`；相等/更旧显示“已是最新版本”；
  有新版则在 IO 线程自动下载 Release 的首个 `.apk` asset 到 `cacheDir/updates/quiz-<tag>.apk`
  （`.part` 临时文件，进度回调更新 UI，最大 200MB）。`PackageManager.getPackageArchiveInfo` 校验 APK
  有效、包名一致且 versionCode 大于当前 `BuildConfig.VERSION_CODE`。校验通过自动用
  `androidx.core.content.FileProvider`（authority `${applicationId}.fileprovider`，`@xml/update_file_paths`
  cache-path `updates/`）调起系统安装器（`application/vnd.android.package-archive`）。若未允许安装未知应用，
  自动打开 `ACTION_MANAGE_UNKNOWN_APP_SOURCES` 授权页并提示返回点“安装更新”；清单新增
  `REQUEST_INSTALL_PACKAGES`。Android 不允许应用无用户交互静默安装，因此“静默”在下载阶段完成，
  最终安装确认仍由系统 PackageInstaller 弹出，这是系统安全边界。更新页显示当前版本、最新 tag、Release 说明、
  下载百分比/安装按钮/重试/浏览器查看 Release。

### v3.6.1 真机验证（PKT110 / Android 17）

- `mvnw test` 35 tests 0 failure；`:app:assembleDebug :app:lintDebug` 成功，0 error、3 条原有依赖升级提示。
  真机安装 `versionCode=37 / versionName=3.6.1`，首页 9 个科目、1380 题、`题库版本 build261223`。
- 设置页滚动到底仅有“关于/检查更新”等文字，无“题库版本/应用版本”；关于页显示“应用版本 3.6.1”，
  官网链接点击后 `mCurrentFocus` 切到 Chrome 并打开 GitHub 仓库页；返回仍回设置。
- 解析位置：未授权时显示“写入共享存储需要‘所有文件访问权限’”；点“授予文件访问权限”打开系统所有文件访问页，
  开启返回后警告消失。保存默认路径会创建 `/sdcard/Script` 与 `analyze.md`；改到 `/sdcard/Script/custom-361.md`
  后 prefs 改为新路径并创建文件；弹窗“恢复默认路径”→“保存路径”回到默认。测试后测试文件/偏好已清理。
- 答对：在“计算机网络”顺序刷题 Q1 选“高层对低层提供的服务与低层如何完成无关”，随后截图与 UI dump
  已是 Q2（`2/100`，正确计数 1），未出现“回答正确”停留页，未点击“下一题”。
- 拖拽：长按拖（4.5s）中截屏，Q4 页左移时右侧已露出 Q5“在OSI参考模型中…”的题干和选项，底栏仍显示 4/100；
  松手到 Q5。反向慢拖时左侧露出 Q4 内容，松手回到 Q4。
- 更新页：真实 GitHub API 目前该仓库没有 Release，页面显示“暂无 GitHub Release”，当前版本 3.6.1。
  额外用本地 Mock Release `v3.6.2`（只用于临时测试构建，未提交）验证：发现新版→自动下载
  `cache/updates/quiz-v3.6.2.apk`（14,163,153 字节）→ 包名校验通过 → 自动调起 OEM PackageInstaller。
  OEM 的“个人信息收集提醒/未验证开发者”各需一次用户确认，继续后进入系统锁屏密码确认；无法也不需要绕过。
  这验证了应用自身到系统安装器为止的链路；最终安装确认由系统负责。测试后已恢复正式 GitHub endpoint 的
  3.6.1 构建，`REQUEST_INSTALL_PACKAGES` appop 也恢复默认；未实际安装 mock 3.6.2。

## 设置页

首页右上角有“设置”按钮。设置页只从首页进入，返回仍回首页。

### 题库导入

- “导入题库（database.db）”调用系统 `ACTION_OPEN_DOCUMENT` 文件选择器（`*/*`），不申请存储权限。
- 导入前会复制到私有临时文件并验证：`PRAGMA quick_check`、`metadata`、`table_headers`、所有科目加载及题目解析
  （`QuestionBankLoader`）。验证失败保留原题库并显示“导入题库失败”。
- 成功后把该文件安装为活动题库并写 `question_bank.sha256 = imported:<sha256>` 标记，之后启动优先使用导入题库，
  不被内置资产覆盖。设置页显示“已导入题库”。
- 导入成功会清除全部科目的 `user_data` 学习进度（新题库的题号可能不同），**API Key/URL/模型等 AI 配置保留**。
- `importQuestionBank(Uri)` 与 `QuestionBankLocalProvider.importDatabase(InputStream)` 在 IO 线程执行。

### AI 服务配置与模型选择

- 设置页可重写 API Key：输入非空即用原 `FernetCipher` 加密后覆盖 `misc.api_key`；留空保持原 Key。
  界面不回显旧 Key，只显示“已配置/未配置”的占位提示。
- 服务 URL 可修改（必须为有效 `http/https` 地址，末尾 `/` 会规范化）；模型默认 `deepseek-v4-flash`，默认 URL 为
  `https://api.deepseek.com`。
- “大模型提示词（hint）”是多行输入框：保存后写入 `filesDir/prompt_override.txt`（首尾空白会自动去除），
  `PrivatePromptSource` 每次生成解析时读取它并插入系统提示词模板：
  `你是{subject}科目备考导师，当用户给出相关题目时，务必解释该题目每个选项的对错、并给出解题思路。{hint}使用Markdown格式输出，但不要输出表格。`
  留空即 `hint=""`（不添加额外提示）。修改后点“保存 AI 配置”生效；之后重新打开设置仍显示已保存内容。
- “保存 AI 配置”一次保存当前 URL、hint 及（若填写的）新 API Key。
- “拉取可用模型”会先保存当前输入，然后 `GET {url}/models`（有 Key 时带 `Authorization: Bearer ...`），
  读取 OpenAI 兼容响应 `data[].id`（也容忍 `models[]`）。失败弹出错误对话框；成功后显示可用模型列表。
  点击某个模型会写回 `misc.model` 并更新“当前模型”。
- 成功后 `AiAnalysisEngine` 读取同一 Room `misc` 行，所以后续 F1 解析/保存/计次沿用新配置，无需重启。
- 相关类：`ModelCatalogClient`（GET models）、`AndroidAiTransport`（POST chat/completions）、
  `PrivatePromptSource`（读取 `prompt_override.txt` 作为 hint）。

### 清除所有数据

- 设置页“清除所有数据”先弹确认框；确认后：清空 Room `user_data` 与 `misc` 所有行并重新 seed 默认 misc，
  删除已导入题库覆盖（恢复内置资产题库），删除当前配置的解析 Markdown（v3.6.1 默认 `/sdcard/Script/analyze.md`）
  并重置解析路径到默认，删除 `files/prompt_override.txt`、隐藏/删除 prefs，
  回到首页并提示“已清除所有数据，已恢复内置题库”。
- 清零后：当前题库=内置题库、URL=默认、模型=`deepseek-v4-flash`、已练 0、错题 0、AI 调用 0 次、
  当前解析文件已删并回到默认路径、marker 恢复内置 SHA-256。
- 单科目的“清除数据”入口仍保留：只清该科目 `done/wrong`，不清 favorite、设置。

## 维护：更新 APK 内置的 `database.db`

APK 打包的内置题库只有一个位置：

```text
android-ui/app/src/main/assets/databases/question_bank.db
```

仓库根目录的 `data/database.db` 是控制台题库副本。两种更新方式任选其一：

**方式 A：Gradle 一键同步**（从 `data/database.db` 复制并改名）

```powershell
cd android-ui
.\gradlew.bat :app:syncBundledQuestionBank
.\gradlew.bat :app:assembleDebug
```

**方式 B：直接替换资产**

用新的题库文件覆盖 `android-ui/app/src/main/assets/databases/question_bank.db`（文件名必须是这个）；
或用 PowerShell：

```powershell
Copy-Item -LiteralPath data\database.db `
  -Destination android-ui\app\src\main\assets\databases\question_bank.db -Force
```

注意事项：

- 新库必须是同结构的 SQLite 题库：`metadata`、`table_headers`、以及 `table_headers.title` 指向的科目表，
  列包含 `index, chapter, type, title, a, b, c, d, e, answer`；题号 `index` 按升序读取。
  应用启动时的 `QuestionBankLoader` 会按原规则解析，格式错误会导致加载失败。
- 不要覆盖 `android-ui/app/src/main/assets/...` 之外的任何 `user_data.db`；`user_data.db` 不入 APK。
- 重新装 APK 并启动后，`QuestionBankAssetInstaller` 会比较打包资产的 SHA-256；发生变化时自动用新题库替换
  App 私有目录的内置题库副本。**但如果设备当前使用过设置页的“导入题库”，则以导入题库为准，不会自动被新资产覆盖；
  要在设置页点“清除所有数据”（或用 `adb shell pm clear com.example.quiz`）恢复内置新题库。**
- `done`/`wrong` 是按科目 id 和题目位置存储的。新题库若调整了科目/题目顺序，旧进度可能错位；发布带题库更改的版本时，
  建议提示用户清除学习数据（设置页“清除所有数据”或 `pm clear`）。设置页的导入题库功能会主动清除学习进度。
- 设置页显示的“题库版本 vX”来自题库的 `metadata.system_version`，与 App 的 `versionName` 是两件事；
  需要改题库版本时用 SQLite 工具更新 `metadata.system_version`（例如改为 `v3.4`）即可。
- 验证 APK 中实际打包的题库：

  ```powershell
  python -c "import zipfile; z=zipfile.ZipFile(r'android-ui/app/build/outputs/apk/debug/app-debug.apk'); print(z.getinfo('assets/databases/question_bank.db').file_size)"
  ```

## 维护：更改版本号

只改 [`app/build.gradle.kts`](app/build.gradle.kts) 的 `defaultConfig`，例如从 3.6.1 升到 3.7.0：

```kotlin
defaultConfig {
    applicationId = "com.example.quiz"
    minSdk = 24
    targetSdk = 37
    versionCode = 38       // 每次发版必须比上次大（整数）
    versionName = "3.7.0"  // 关于页会自动显示应用版本 3.7.0
}
```

- 关于页与更新页读取生成的 `BuildConfig.VERSION_NAME`；设置页不显示 App 版本；
  **不需要改 `strings.xml`**（原 `app_version_short` 已删除）。`buildConfig = true` 已开启。
- `versionCode` 是 Android 判断升级的整数，必须递增；`versionName` 是展示字符串。
  “题库版本”来自数据库 `metadata.system_version`，不受这里的改动影响。
- 改完执行 `.\gradlew.bat :app:assembleDebug`（或 Android Studio → Build → Build APK(s)）。
  可用以下命令确认包内版本：

  ```powershell
  adb shell dumpsys package com.example.quiz | Select-String "versionCode=|versionName="
  ```

  本交付为 `versionCode=37`、`versionName=3.6.1`，仅关于页显示“应用版本 3.6.1”。

## 数据层

### 题库资产与导入覆盖

- 打包资产：`app/src/main/assets/databases/question_bank.db`。当前打包资产为 9 科目/1380 题，
  `metadata.system_version=build261223`；根目录 `data/database.db` 是旧控制台副本（13 科目/3477 题），
  两者已不再相同，运行 `syncBundledQuestionBank` 会用根副本覆盖当前资产，请确认是否真要降级。
- 默认安装到 `noBackupFilesDir/question_bank.db`，通过 SHA-256 标记 + `PRAGMA quick_check` + 临时文件验证替换。
- 导入成功后 marker 写成 `imported:<sha>`，`installIfNeeded()` 直接使用导入文件；
  `resetToBundled()` 会关闭旧题库连接、删除导入文件与 marker，下一次 `getGateway()` 重新复制内置资产。
- `QuestionBankGatewayImpl` 使用 Android `SQLiteDatabase` 打开活动题库副本（v3.5 起 `OPEN_READWRITE`），
  读取动态科目表时按原始 `index` 排序生成 0 基 `position`，与 JDBC `QuestionBankRepository` 语义一致；
  v3.5 新增 `updateAnswer`（按 `index` 写 answer 列）；v3.6.0 的 UI“删除题库”改为 deleted 标记，不再调用删表方法。

### 用户库（Room）

`QuizUserDatabase` 是用户库唯一入口，数据库文件名 `user_data.db`，位于 App 私有 `databases/` 目录。

| 表 | Room 映射 | 说明 |
|---|---|---|
| `user_data` | `UserDataEntity` + `UserDataDao` | `subject_id`、`done`、`wrong`、`favorite`（v3.5 新增） |
| `misc` | `MiscEntity` + `MiscDao` | 只用 `id=1`；`call_count`、`api_key`、`url`、`model` |

- `done` 是 **0 基位置**，`wrong` 与 `favorite` 都是 **1 基题号** 的 JSON 整数数组；favorite 默认 `'[]'`。
- 新装是空用户库；`onCreate` seed `misc(id=1, call_count=0, api_key='', url='', model='')`。
- 版本 2：`MIGRATION_1_2` 只执行 `ALTER TABLE user_data ADD COLUMN favorite TEXT NOT NULL DEFAULT '[]'`；
  无 destructive fallback。真机用 v1 的 4 行用户库升级后，原 done/wrong 完全一致、favorite 全为 `[]`。
- 不打包桌面 `data/user_data.db`（其中有真实加密 API Key）、不预置进度或 API 配置。
- `android:allowBackup="false"` 且有 `backup_rules.xml` / `data_extraction_rules.xml` 的备份排除规则。

### 密码与文件

- API Key 继续用原 `FernetCipher.DEFAULT_KEY` 的 Fernet 格式，加密后写 `misc.api_key`；不写入日志/题库。
- AI 解析追加到 `AnalysisArchiveSettings.file(appContext)`：v3.6.1 默认 `/sdcard/Script/analyze.md`，
  可在设置页改路径（SharedPreferences `quiz_analysis_archive` → `analysis_archive_path`）；
  提示词覆盖 `filesDir/prompt_override.txt`（不存在→空串）。
- 只有成功取得模型内容才 `call_count += 1`；失败显示“网络连接错误，已跳过生成！”且不计次；
  F5 保存、API Key 的 `readText`、OTHER 继续仍然交给共享 `AiAnalysisEngine` 的 InputSource/OutputSink 行为。

## 线程与状态流

```text
Compose (main) ──Intent 方法──▶ QuizViewModel
                                  │  StateFlow<QuizAppUiState> → Compose 只读
                                  ├─ 导航：currentIndex、草稿 map、AiEntry map（主线程 reducer）
                                  ├─ viewModelScope + Dispatchers.IO：题库/进度/设置/统计/导入/模型筛选
                                  └─ QuizSessionNavigator.submit/visit：IO 线程调用判分器 + Room save
AI 解析：
  onGenerateExplanationClick → AndroidInputSource/OutputSink → 后台调 AiAnalysisEngine
        → Channel<AiSignal(id,index,event)> → 主线程 handleAiSignal → per-index AiEntry → StateFlow
```

- 普通题目提交：主线程把 phase 置 `SUBMITTING` → IO 线程 `QuizSessionNavigator.submit...`（含判分、进度保存）
  → 回主线程发布真实反馈。主线程不写 Room、不做网络、不做文件/题库导入。
- 不再需要旧的“正确路径 UI 门控缓冲”；导航器不会在提交正确后自动翻页，反馈完全由用户点击“下一题”或滑动决定。
- AI 是按题 index 保存的 `AiEntry`；Channel 消息带 `id` 与 index，可丢弃已结束会话的迟到消息。
  生成中/等待 API Key 禁止切题；有内容时通过导航离开会自动发送 OTHER（内容保留只读）；错误通过“继续”释放。
- `onCleared()` 发送 abort 释放 AI 阻塞输入；每道已提交答案已逐题 save，无未提交草稿的依赖。
- 强停后重新打开会回首页；从首页重新进入科目时 `ProgressStore.loadOrCreate` 读取 Room 已提交进度。

## 功能映射

| 入口 | 规则 | Android 行为 |
|---|---|---|
| 顺序刷题 | `PracticeMode.SEQUENTIAL` | 未完成队列；可跳题/滑动；每题显式提交时保存 |
| 乱序刷题 | `PracticeMode.RANDOM` | 同上，队列随机 |
| 错题集 | `PracticeMode.WRONG_REVIEW` | 从 `wrong` 1 基记录恢复；仍可跳题/滑动 |
| 收藏题库 | `QuizSessionNavigator.favoriteReview(...)`（内部沿用 `WRONG_REVIEW` 结算结构） | 从 `favorite` 1 基题号组题；结果标签“收藏题库”；可跳题/滑动/正常判分 |
| 模拟考试 | `PracticeMode.EXAM` | 按题型抽题；结算显示实际满分、得分、合格/不合格 |
| 背题模式 | `PracticeMode.RECITE` | 进入即显示答案；首次浏览写 wrong 不计分；无答题选项 |
| 清除数据 | `CLEAR` | 清当前科目 `done/wrong` 并提示“已清除” |
| 学习统计 | `StatisticsService.compute` + `misc.call_count` | 总题量/已练/错题/剩余/完成率/AI 调用次数 |
| 设置 | 新增 | 导入题库、API Key/URL/hint、拉取选择模型、清除所有数据、用户数据导入导出、解析路径、关于/检查更新 |

四种题型全部接入：单选/判断点击选项即提交；多选可切换选中后点“确认答案”；填空 `OutlinedTextField` + 确认。
结果页映射：正确率=本会话答对数/已作答数；错误率= `wrong / (done ∪ wrong)`；用时来自
`SessionSummary.elapsedSeconds()`；错题分类来自 `singleJudgeWrong/multipleWrong/fillBlankWrong`。
结果页的返回/回顾错题、学习统计、题库空状态、加载/错误重试均保留。

题库没有“官方解读/常见错误选项”字段：没有内容就不显示该小节；AI 内容才显示为独立 Markdown 区。
v3.5 起报错（纠错）与收藏均有真实本地功能；同步/后台仍是未接入口，不在运行时显示；题库源为内置/导入由设置页显示。

## 关键源码

| 文件 | 职责 |
|---|---|
| `QuizApplication.kt` | AppContainer：ObjectMapper、Room、Repository、纯 Java AI 引擎、Android 适配器、ModelCatalogClient |
| `data/QuestionBankLocal.kt` | 资产安装、导入验证/切换/恢复、`QuestionBankGatewayImpl`；v3.6.0 起 UI 删除科目不调用底层删表 |
| `data/AnalysisArchiveSettings.kt` | 解析 Markdown 路径偏好、默认 `/sdcard/Script/analyze.md`、存储权限检测 |
| `data/GitHubReleaseClient.kt` | GitHub Releases latest 查询、APK 流式下载、`AppVersionComparator` |
| `data/ModelCatalogClient.kt` | GET `{baseUrl}/models`，解析模型 ID |
| `data/ProgressStoreImpl.kt` / `MiscStoreImpl.kt` | Room ↔ Java 端口，JSON 文本换算 |
| `data/QuizRepository.kt` | bootstrap/加载科目/统计/clear/navigator/AI 入口/`SettingsData`/导入/清空/收藏/隐藏/删除/纠错写库 |
| `../../src/main/java/com/example/quiz/core/AnswerBankCodec.java` | 把纠错答案按 `optionOrigin` 编码回题库 answer 列（单/多/填空） |
| `bridge/QuizSessionBridge.kt` | `AndroidInputSource`/`OutputSink`、AI 信号类型（旧 QuizSessionRunner 已删除） |
| `presentation/QuizViewModel.kt` | Intent、可导航状态 reducer、AI per-index 状态、设置操作 |
| `presentation/QuizAppUiState.kt` | 目的地（含 ABOUT/UPDATE）、对话框、Settings/Update 展示状态 |
| `ui/QuizAppRoot.kt` | 运行时根：loading/error/home/mode/quiz/result/statistics/settings/about/update + 对话框 + 返回键 |
| `ui/screens/HomeScreen.kt` | 首页 + 设置按钮 + 题库版本 + 长按隐藏/删除菜单 + 已隐藏题库展开 |
| `ui/screens/SettingsScreen.kt` | 设置页（文件选择器、输入框、模型列表、解析路径与授权、清除确认、检查更新入口） |
| `ui/screens/AboutScreen.kt` | 关于页：图标、应用版本、可点击官网、赞赏码占位 |
| `ui/screens/UpdateScreen.kt` | 检查更新页：检查/下载进度/已下载/安装/失败状态 |
| `ui/screens/QuizScreen.kt` | 水平滑动切题、拖拽相邻题预览、顶栏（无模式选项卡）、填空/反馈/AI |
| `ui/components/QuizTopBar.kt` | 返回 / “刷题” / “完成”，没有任何模式分段 |
| `ui/components/RuntimeQuizExtras.kt` | 反馈按钮、AI 生成中/错误/Markdown、保存与只读内容继续 |
| `ui/components/QuizBottomBar.kt` | 底栏：v3.5 恢复左侧收藏按钮 + 中心统计 + 右侧答题卡入口；SHEET 布局不显示收藏 |
| `ui/components/MarkdownContent.kt` | 无网络依赖的 Markdown 展示解析器 |
| `ui/screens/StatisticsScreen.kt` | 统计页 |
| `ui/model/*.kt` | Preview 模型 + 运行时 `QuizSessionPhase` / `fillBlankText` / `aiContent` / `aiActionsAvailable` / `aiSaved` / `allQuestionsDone` |

原 21 个 `@Preview` 与视觉令牌仍保留在设计参考目录；实际运行入口不使用 Preview 假数据。
`ModeSegmentedControl` 组件和它的设计预览还保留，但不再被 `QuizTopBar` 或实际刷题页引用。
`docs/previews/` 是之前 UI 阶段的历史布局图，不代表当前 v3.6.1 的导航与设置页。

## 历史验证记录（v3.5 基线，真机 adb）

环境：Windows、JDK 24、Android SDK 37；真机 `PKT110`，Android 17（SDK 37）。Debug APK 用 adb 安装启动。

- `.\mvnw.cmd test`：12 个测试类、**35 tests, failures=0, errors=0**
  （原 24 个测试保持通过，新增 `QuizSessionNavigatorTest`、`AnswerBankCodecTest`（3 个）等；
  `QuestionShufflingTest` 另加了 optionOrigin 映射断言）。
- `android-ui\gradlew.bat -p android-ui :app:assembleDebug`：成功。
- `:app:lintDebug`：**0 errors, 3 warnings**，均为 Kotlin/coroutines/Jackson 版本可升级提示。
- 设置页“大模型提示词（hint）”多行输入保存到 `filesDir/prompt_override.txt`；
  `AiAnalysisEngineTest` 断言实际发给 `/chat/completions` 的 system message 为
  `你是{subject}科目备考导师，当用户给出相关题目时，务必解释该题目每个选项的对错、并给出解题思路。{hint}使用Markdown格式输出，但不要输出表格。`
  （单元测试 hint=`PROMPT-HINT`，精确字符串断言通过）。
  该模板断言通过；v3.5 设置页打开时仍读取到既有 hint，保存 URL 时也保留 hint。
- **v3.5 真机验收（PKT110，Android 17，adb）**：
  - 首页显示“版本 v3.5”、15 个科目与 3879 道题；功能选择页出现“收藏题库”；
  - 答对 Q1 后的反馈同时出现“报错 / 生成解析 / 回答正确 / 下一题 / 收藏”；点击生成解析经 Mock 返回 AI 内容；
  - 背题模式（644 题队列，剩 Q2 起）显示“生成解析”，点击同样收到 POST 并显示 AI 内容；
  - 答错反馈也显示“报错 / 生成解析”；报错进入纠错模式时显示可作答选项与“取消纠错”提示；
  - 答对反馈报错→选“错”→弹“确认覆盖题库答案？”→取消仍留在纠错态且不写库；再提交→“确定覆盖”→
    “题库答案已更新，已将本题题库答案覆盖为：B”，反馈显示“答案：B / 回答正确”，
    设备 `基本级执法资格考试 index=1` 的 `answer` 从 `'1'` 变为 `'2'`（备份后可恢复）；
  - 收藏 Q1 后按钮变“已收藏”，`user_data.favorite` 为 `[1]`；收藏题库显示 1/1，答对后结果页模式为“收藏题库”；
    再在背题 Q2 上测试收藏↔已收藏切换，确认可取消；
  - 首页长按 Q1 弹出“隐藏题库 / 删除题库”：隐藏后首页 15→14 科并出现“已隐藏题库（1）· 点击查看”；
    force-stop 重启仍隐藏；展开→已隐藏徽标→长按“取消隐藏”后恢复 15 科；
  - 删除测试目标：确认框后列表 15→14，提示“已删除题库：…(学习通版)”，force-stop 重启仍无该科目；
  - **迁移**：测试前设备是 Room v1（4 行，无 favorite 列）→ v3.5 选择科目触发后为 v2，列
    `subject_id,done,wrong,favorite`，4 行仍在，done/wrong 与备份逐项一致，favorite 全为 `[]`；
  - 测试结束已把用户原进度与题库备份恢复（15 科/3879 题、Q1 answer 原为 1、4 行进度原值、misc 原 URL 和
    `call_count=8`），并删除隐藏 prefs；重新打开后再次自动迁移成功，favorite 全空。
- **v3.3 基线真机验收仍成立**（此前已完成，本轮回归未删除功能）：
  - 首页：右上设置按钮可点；当时原有 7 模式完整（v3.5 新增收藏题库后共 8 个入口）；题量来自真实题库；
  - 刷题页顶端不再有“答题模式/背题模式”；显示“刷题 + 完成”；
  - 顺序作答 Q1 正确后：左滑到第 2 题（计数仍“答对 1”），右滑回第 1 题仍显示“回答正确/答对 1/0”；
  - Q5 多选：选两项→左滑到 Q6→右滑回 Q5→补选第三项→“确认答案”判正确（2 对/0 错）；
    再次打开答题卡，1、5 均为绿色；点题号 1 跳回 Q1，原反馈与计数不变；
  - 顶部“完成” → 结果页显示 100%、本次答题数 2、我的错题 0、已练题 2/645、错误率 0%；
  - 结果页“回顾错题”只含已错 Q2（1/1）；重新答错后生成 AI，滑走再返回时内容以只读保留；再次“完成”回结果；
    重进顺序练习会从未完成题继续（本次先答对 Q1、Q5，随后从 Q2 开始）；
  - 设置页：全部段落可滚动，API Key 掩码输入/保存成功、URL 改为 `http://127.0.0.1:18080`、模型拉取得到
    `deepseek-v4-flash, mock-model-a, mock-model-b`，点 mock-model-a 后显示当前模型=mock-model-a；
  - 合法导入 `testbank-valid.db`：成功提示“13 个科目，共 3477 道题”，返回首页并显示“已导入题库”，
    URL/模型保留；导入非法文本文件：弹出“导入题库失败”且原“已导入题库”仍在；
  - “清除所有数据”确认后：提示已恢复内置题库，`analysis.md` 被删、marker 回到内置 SHA-256、
    URL=默认、模型=deepseek-v4-flash、已完成 0、错题 0、AI 调用 0 次；
  - 用本地 Mock `GET /models` 与 `POST /chat/completions`（adb reverse）验证：设置拉取模型成功，
    将测试库的 `call_count` 置回 0 后，单次成功解析显示 1 次（控制变量重测）；Markdown 按标题/列表/代码块渲染，
    “保存解析”发送 F5 追加 `files/analysis.md`（最终 2 个 ## 题目 block）并结算；
  - 设备测试完成后执行 `pm clear com.example.quiz`，首启回到全新空用户库（无测试进度/密文/URL）。

测试用本地 mock、临时数据库副本、日志与真机截图在 `.tools/`（workspace 验证缓存，已在 `.gitignore` 忽略）；
未将任何真实 API Key 写入源码或日志。
