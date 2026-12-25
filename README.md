# quiz-console

由 `source.py` 迁移而来的纯 Java 控制台刷题程序。目标是把原程序的业务规则、数据模型和 SQLite 读写语义保留下来，同时把控制台输入输出抽象为接口，作为后续 Android 化的逻辑基础。

Android 集成版已位于 [`android-ui/`](android-ui/README.md)，可安装 APK 的构建命令与真机验收记录见该目录的 README。
Android 的 Gradle 模块 `:quiz-core` 通过 `sourceSets` 直接编译本目录 `src/main/java` 中的纯 Java 核心包
（`domain`、`core`、`interaction`、新增的 `port`，并排除仅桌面可用的 `OpenAiAnalysisService.java`），
没有复制或改写引擎规则；`QuizRepository`、Room/Android SQLite、Compose/ViewModel 适配层放在 `android-ui/app`。

Android Studio 打开步骤、更新内置题库与修改版本号的维护说明见 [`ANDROID_STUDIO_GUIDE.md`](ANDROID_STUDIO_GUIDE.md)；
同一份可移植工程（含共享 Java 核心，已排除本机路径与用户数据）压缩在
[`dist/quiz-android-studio-v3.6.1.zip`](dist/quiz-android-studio-v3.6.1.zip)，解压后用 Android Studio 打开其中的 `android-ui/`。

## 技术栈

- Java 17（当前 JDK 24 可编译运行）
- Maven + Maven Wrapper（Apache Maven 3.9.9）
- JDBC + `sqlite-jdbc`
- Jackson（题库 JSON 字段和 AI HTTP JSON）
- JUnit 5（仅测试）
- 不引入 Spring、OpenAI SDK、pynput、Rich 或 Fernet 第三方库；AI 调用使用 JDK `HttpClient`，Fernet 兼容层使用 JDK 加密 API。

## 快速开始

在项目根目录执行：

```powershell
.\mvnw.cmd test
.\mvnw.cmd -q -DskipTests package
chcp 65001
java -Dfile.encoding=UTF-8 -jar target\quiz-console.jar
```

`mvnw` 首次运行会从 Maven Central 下载 Apache Maven 和项目依赖；如果机器已安装 Maven，也可以直接使用等价的 `mvn test`、`mvn package`。

本交付工作区在 `.tools/` 中保留了本次验证用到的 Maven 与依赖缓存（已在 `.gitignore` 中忽略，不属于源码）。`mvnw.cmd` 检测到该本地缓存时会优先使用它，因此在本机受限环境中也可以直接执行 `.\mvnw.cmd test`；如果把源码复制到其他目录，不需要携带 `.tools`，Wrapper 会按官方逻辑联网下载。

运行需要 JDK 17 及以上。JDK 24 启动 `sqlite-jdbc` 时会打印一条 native access 警告，不影响功能；可以附加 `--enable-native-access=ALL-UNNAMED` 消除警告。

Windows 控制台建议先执行 `chcp 65001`，并在命令中设置 `-Dfile.encoding=UTF-8`，以保证中文题目和答案正确显示/输入。重定向输入输出时不会启用 ANSI 清屏，也可以显式加 `--no-ansi`。

命令行参数：

```text
--question-db <path>       题库路径，默认 data/database.db
--user-db <path>           用户库路径，默认 data/user_data.db
--analysis-file <path>     AI 解析追加文件，默认 data/analysis.md
--prompt-override <path>   提示词覆盖文件，默认 data/prompt_override.txt
--no-ansi                  禁用清屏和颜色
--help, -h                 显示帮助
```

## 数据文件与兼容性

原始输入文件保持不动：

- 根目录 `database.db`、`user_data.db` 是输入快照；
- 运行默认使用 `data/database.db`、`data/user_data.db` 副本；
- `src/test/resources/legacy/` 保存供兼容性测试使用的不可变副本；
- 测试另外使用 JUnit 临时目录，不修改 `data/` 或根目录数据库。

数据库结构没有增加任何表、字段或索引：

- `database.db`：`metadata`、`table_headers`、13 张科目表；科目表名来自 `table_headers.title`；
- `user_data.db`：`user_data(subject_id, done, wrong)` 与 `misc(id, call_count, api_key, url, model)`；
- 题库以只读方式打开，用户库每次作答/清除后立即提交。

（以上为共享 Java / 控制台数据库结构的原始约定。Android v3.5 在 Room `user_data` 中新增
`favorite` 列并按 v1→v2 迁移；控制台数据库未增加字段。）

`done` 保存 **0 基题目位置**，`wrong` 保存 **1 基题目位置**，二者仍是 JSON 数组文本，与原程序完全一致。当前工作的 `data/user_data.db` 保留了输入的初始状态（科目 4 有一条错题记录）。

## 业务口径

以下四个缺陷在迁移时按确认后的口径修复：

1. **位置语义统一**：`done`/`wrong` 始终以题目在科目表中的 0 基/1 基位置记录。`习概` 有 338 行但原始 `index` 最大 384，旧代码部分路径用原始 `index`、部分路径用行位置；现在统一使用位置，`index` 只显示。连续编号的科目行为与旧版完全一致。
2. **填空题答案解析**：`answer` 中的 JSON 字符串数组被解析为可接受答案集合；用户输入裁剪首尾空白后与任一可接受答案精确匹配。旧代码直接与原始 JSON 字符串比较，无法正常作答。
3. **模拟考试缺题**：仍按题型从“未完成”题池抽题，缺题时输出提示；满分改为“实际抽到的各题型数量 × 对应题型分值”，90% 及格线不变。
4. **多选题判定**：输入先统一为 A–E 选项编号，接受大小写、数字 1–5 以及空白/逗号分隔；重复选项判为无效，要求选项集合与正确答案集合完全相等。

以下旧行为有意保留：

- 背题模式把每题记入 `wrong`、不记入 `done`，不加分，也不增加错误计数；
- 答对时从 `wrong` 移除该位置的 1 基记录，并在不重复的前提下把 0 基位置加入 `done`；
- 一次运行只执行一个模式；
- 清除数据不带二次确认，且只清除当前科目；
- 选项每次加载时只在内存中乱序，按原选项索引成对移动再重映射答案，不修改题库文件。

菜单新增只读项 `7.学习统计`，显示当前科目的总题数、已完成数、错题数、未完成数和完成率；不新增历史表。成绩/用时/考试合格判定仍在会话结算中输出。

## 交互约定

pynput 的物理按键在控制台由按行输入模拟：

- 菜单、多选、填空、API Key：输入整行后回车；
- 单选题/判断题：输入 `A`–`E`（或 `1`–`5`）后回车；
- 多选题：可输入 `AB`、`A,B` 或 `1,2` 后回车；
- 任意键继续：直接回车；
- `F1` + 回车：错题后的 AI 解析；
- `F5` + 回车：把 AI 解析追加到 `analysis.md`；
- 任意提示下输入 `ESC` + 回车：中断当前会话并进入结算（已作答记录已落盘）；
- 输入流结束（EOF）按受控中断处理。

原程序的修饰键过滤和 msvcrt 键盘缓冲清理没有迁移；它们属于控制台物理输入细节，全部收敛在 `InputSource` 之后。

已知控制台差异：原程序在 AI 请求阻塞期间可以用 Ctrl+C 跳过；Java 端该 HTTP 调用是同步的，Ctrl+C 会结束进程而不会返回菜单。已完成的作答每次都会立即提交，因此不会丢失进度。网络失败和接口返回失败仍会按旧流程提示并继续。

## 架构与包

```text
com.example.quiz
├─ Main                     入口；仅在此处和 console 适配器访问 System.in/out/err
├─ config/AppConfig         路径与运行参数
├─ domain/                  题型、科目、题目、答案解析、进度、会话结算、统计 DTO
├─ persistence/             SQLite 连接、初始化、题库/进度/misc 仓储
├─ port/                    ProgressStore / QuestionBankGateway / MiscStore / AiTransport / AnalysisArchive / PromptSource
├─ core/                    题库加载与乱序、判分、组题 planner、控制台引擎、可导航会话、统计、纯 Java AiAnalysisEngine、桌面 AI 适配器、Fernet
├─ interaction/             InputSource / InputKey / OutputSink / OutputEvent(结构化事件)
└─ console/                 BufferedReader 输入、UTF-8 输出、ANSI 清屏与流程编排
```

关键接口：

```java
public interface InputSource {
    String readText();
    InputKey readKey();
}

public interface OutputSink {
    void emit(OutputEvent event);
}
```

- 核心包不引用 `System.in`、`System.out`，不依赖 pynput，也不依赖具体控制台类；
- `OutputEvent` 传递结构化事件（题目、作答结果、结算、统计、AI 内容等），中文排版和颜色只在 `ConsoleOutputSink` 中；
- Android 端（`android-ui/app`）新增了可导航会话 `QuizSessionNavigator`：它与 `QuizEngine` 共用
  `QuizSessionPlanner` 的组题规则、`AnswerEvaluator` 的判分、`UserProgress` 的 position 语义和
  `ProgressStore.save`，但每题只在用户显式提交时才判分保存。答题卡点击题号可跳到任意 index，
  左右滑动切换上一/下一题且不改变其它题状态（v3.3 新功能）。
- 原阻塞式 `QuizEngine.run` 仍供控制台使用，Maven 测试覆盖不变。Android 的 `AndroidInputSource` /
  `AndroidOutputSink` 现在用于共享 `AiAnalysisEngine` 的 API Key/F5/OTHER 阻塞提示与事件；
  SQLite/JDBC、`HttpClient` 和文件仍属于桌面端适配层，Android 用 Room/Android SQLite、
  `HttpURLConnection` 与 `filesDir` 实现同一组端口。根目录的 `ProgressRepository`、`QuestionBankRepository`
  实现新增端口；`MiscStore` 由 Android 与桌面 AI wrapper 各自适配，不改既有
  `MiscRepository.MiscConfig` 测试 API。

## AI 解析（F1）

- 触发方式与原程序一致：错题后输入 `F1`；
- 若 `misc` 中没有有效配置，会提示输入 API Key，默认模型为 `deepseek-v4-flash`、默认地址为 `https://api.deepseek.com`；
- 成功拿到解析后才把 `call_count` 加 1；网络/HTTP 失败显示“网络连接错误，已跳过生成！”并等待按键，不增加次数；
- `misc.api_key` 仍使用原程序的 Fernet 密钥与格式，已有密文可被 Java 端读取，新写入的密文保持兼容；
- `analysis.md` 仍按原 Markdown 片段格式追加，只是默认路径改为 `data/analysis.md`；
- 富文本 Markdown 渲染未迁移，控制台直接输出 Markdown 原文；`api-key.json` 在原程序中实际上未被使用，因此未迁移；
- 自动化测试使用本机回环 HTTP 服务，不访问真实 AI 接口。实际运行 F1 前请确认网络和 API Key 使用符合你的预期。

## 测试

执行 `.\mvnw.cmd test`，当前共 12 个测试类、35 个测试（原 24 个测试的断言与构造签名未改）：

- `DatabaseInitializerTest`：空库建表、默认 `misc` 行、主键/CHECK、重复初始化幂等、已有配置保留；
- `QuizFlowTest`：顺序流程四种题型、得分与错题计数、错题后 F1、背题模式、模拟考试缺题满分、多选/填空判定细则；
- `ProgressPersistenceTest`：答题后关闭重开验证 `done`/`wrong`，错题纠正后的移除与追加顺序；
- `QuestionShufflingTest`：选项乱序后答案映射、E 选项、重复选项、判断/填空不打乱；
- `LegacyDatabaseCompatibilityTest`：真实旧题库 13 个科目全部可加载、`习概` 行位置与 `index` 不一致场景、旧进度与旧密文可读、题库只读；
- `ConsoleInputSourceTest`：文本、字母/数字、F1/F5、任意键、Esc/EOF 的语义映射；
- `FernetCipherTest`：加解密往返、无 padding 密文、篡改/错误密钥拒绝、旧 API Key 兼容；
- `ConsoleApplicationTest`：统计菜单、清除当前科目、无效科目/模式退出码；
- `OpenAiAnalysisServiceTest`：用本地 HTTP 服务验证请求协议、Bearer Key、调用次数、F5 追加以及失败不计次。
- `AiAnalysisEngineTest`（新增）：Android 也复用的纯 Java 引擎经 `MiscStore` / `AiTransport` / `AnalysisArchive` /
  `PromptSource` 内存 fake 验证成功/失败/缺 Key 三条路径，不访问网络或文件系统。
- `QuizSessionNavigatorTest`（v3.3 新增）：任意下标导航不改其它题状态、提交只影响目标题并立即保存、
  背题首次浏览只写该题 wrong、题号倒序提交仍按共同组题 planner 计分并算考试满分。
- `AnswerBankCodecTest`（v3.5 新增）：乱序后单选/多选/填空的纠错答案按 `Question.optionOrigin`
  编码回题库 `answer` 列原始约定，并验证重复选项文本也不依赖文本反查。

## Android 真机验收（摘要）

在 JDK 24、Android SDK 37 与真机 `PKT110`（Android 17 / API 37）上用 adb 完成：

- `.\mvnw.cmd test`：35 个测试全部通过；
- `android-ui\gradlew.bat -p android-ui :app:assembleDebug` 与 `:app:lintDebug`：成功，lint 仅余 3 条依赖可升级的
  信息性警告；
- 冷启动真实加载题库（当前打包资产为 9 个科目 / 1380 道题，`system_version=build261223`）；
  顺序/乱序/错题集/收藏题库/模拟考试/背题模式全部进入，题量来自打包题库；
- 单选、判断、多选（勾选+确认）、填空（输入+确认）均完成真机作答，对错态/答案详解/结算正常；
- v3.3：答题卡点题号直接跳题；左滑下一题/右滑上一题；已答题反馈、多选勾选草稿、填空输入在切题后保持；
- v3.3：首页设置按钮打开设置页；API Key 掩码保存、URL 修改、Mock `/models` 拉取与模型选择成功；
  合法题库导入成功并显示“已导入题库”，非法文件失败保留原题库；清除所有数据后恢复内置题库和默认设置；
- v3.3：设置页新增“大模型提示词（hint）”多行输入，保存到 `filesDir/prompt_override.txt` 并由
  `AiAnalysisEngine` 原样插入到系统提示词 `解题思路。` 与 `使用Markdown格式输出` 之间（精确模板单元测试通过）。
- v3.3：顶栏“答题模式/背题模式”选项卡已移除，显示“刷题”和“完成”；首页/设置/构建 version v3.3；
- v3.5：背题模式与答对反馈恢复“生成解析”，并实际通过本地 Mock 取得 AI 内容；答对/答错反馈恢复“报错”；
  报错后回到同题纠错作答，提交时弹“确认覆盖题库答案？”→ 确认后把答案写入该题 `answer` 列并重新计算本题结果；
- v3.5：底栏“收藏/已收藏”按钮切换当前题收藏，1 基题号 JSON 写入 `user_data.favorite`；
  模式选择页新增“收藏题库”，按收藏题号集合组题、可答可导航；
- v3.5：首页长按科目弹出“隐藏题库/删除题库”菜单；隐藏可在“已隐藏题库”中查看并取消隐藏；隐藏与删除均跨
  force-stop 持久（v3.6.0 起删除改为持久删除标记并清该科目进度/收藏，不再破坏题库表）；
- v3.5：Room `user_data` 版本 1→2 的显式迁移已用设备原库验证：原有 4 行 done/wrong 完整保留，新 `favorite` 列默认 `[]`；
- v3.5：设备经过测试后已恢复原用户进度与题库备份（favorite 为空、学习数据与测试前逐字节一致），
  `misc.url` 恢复为原值，未打包或泄露 API Key；
- v3.6.0：版本名 `3.6.0` / versionCode 36；首页显示题库版本（来自 `metadata.system_version`）；
  当时设置页底部还显示应用版本，v3.6.1 起应用版本仅在关于页显示；
- v3.6.0：修复删除题库后的题库加载失败；删除改为 `deleted_subject_ids` 持久删除标记，首页不会加载被删科目，
  旧版物理删表遗留的缺表表头会在首页加载时被容错跳过；
- v3.6.0：多选题选项框为圆角正方形（单选/判断仍为圆形）；答对后短暂显示反馈，约 0.9 秒自动下一题；
  左右滑动时内容跟手拖动并轻微淡出，松手达阈值才切换；
- v3.6.0：设置页新增“导出用户数据 / 导入用户数据”，格式 JSON（schemaVersion=1，含 done/wrong/favorite、
  hidden/deleted 状态，不含 API Key/URL）；真机验证导出 5 条记录、导入确认后恢复；覆盖安装/升级保留原用户数据；
- v3.6.0：设置页新增“关于”入口与关于页，含应用图标、应用版本、官方网站与赞赏码；
- v3.6.1：版本 `3.6.1` / versionCode 37；首页保留题库版本，设置页不再重复显示版本号，
  应用版本只在关于页显示；
- v3.6.1：答对后取消 900ms 停留，立即进入下一题/自动结算；左右拖拽时同时渲染相邻的上一题/下一题页面；
  多选方形框保留；
- v3.6.1：AI 解析默认保存到 `/sdcard/Script/analyze.md`，设置页可查看、授权所有文件访问、修改路径或恢复默认；
- v3.6.1：关于页官方网站改为可点击链接（GitHub 仓库）；设置页新增“检查更新”页，读取 GitHub Releases 最新正式版、
  比较版本，有新版自动下载 APK 并调起系统安装器；
- `清除数据` 提示“已清除”并让统计归零；AI 缺 Key 弹窗、错误 Key 的网络失败提示不计次；
- 用本地 `adb reverse` Mock 验证 AI 成功路径：Markdown 展示、F5 写入 `files/analysis.md`、成功调用才把
  `misc.call_count` 加 1；
- 验收后执行 `pm clear com.example.quiz`，设备首启回到全新空用户库；未打包或泄露 `data/user_data.db` 的真实 API Key。

详细的数据层、导航/设置页、线程模型、交互映射与 35 个测试的说明见 [`android-ui/README.md`](android-ui/README.md)。

## 手工验收步骤

1. `.\mvnw.cmd test`，确认全部测试通过。
2. `.\mvnw.cmd -q -DskipTests package`，生成 `target/quiz-console.jar`。
3. 在 Windows 终端执行 `chcp 65001`，运行 `java -Dfile.encoding=UTF-8 -jar target\quiz-console.jar`。
4. 选科目 `4`（治安学），选 `7` 查看初始统计：`已完成 0、错题 1、未完成 195`。
5. 重新运行，选科目 `4`、模式 `3`，此时只有 `user_data.db` 中 `wrong=[1]` 对应的那道题。选择文本为“作为核查线索，进一步审查必要维修费用、价值减损及因果关系”的选项，答对后进入结算。
6. 再次运行，选科目 `4`、模式 `7`：应显示 `已完成 1、错题 0、未完成 194`，证明记录已落盘且跨进程保留。
7. 可选：在模式 `1` 中答错一题，重启后进入模式 `3` 应能再次看到该题；模式 `4` 可在交卷后查看是否合格；模式 `6` 只清除当前科目。
8. 检查根目录 `database.db`、`user_data.db` 和 `data/` 中被验收修改的副本：原始输入文件不应发生变化。若想恢复默认运行数据，把根目录两个原始 `.db` 重新复制到 `data/` 即可。

`data/user_data.db` 初始副本中有 `misc` 的真实加密 API Key；不要在公开日志或提交记录中输出它。旧 AI 解析示例所在的根目录 `analysis.md` 保持不动，Java 端默认写入 `data/analysis.md`。
