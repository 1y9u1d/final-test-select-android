package com.example.quiz.config;

import java.nio.file.Path;

/**
 * 运行配置。默认值相对于当前工作目录（项目根目录）：
 * data/database.db、data/user_data.db、data/analysis.md、data/prompt_override.txt。
 * 原始工作区中的 source.py 和两个原始数据库文件不需要移动或改写。
 */
public record AppConfig(
        Path questionDb,
        Path userDb,
        Path analysisFile,
        Path promptOverrideFile,
        boolean noAnsi
) {

    public AppConfig {
        if (questionDb == null || userDb == null || analysisFile == null || promptOverrideFile == null) {
            throw new IllegalArgumentException("数据库与分析文件路径不能为空");
        }
    }

    public static AppConfig defaults() {
        return new AppConfig(
                Path.of("data", "database.db"),
                Path.of("data", "user_data.db"),
                Path.of("data", "analysis.md"),
                Path.of("data", "prompt_override.txt"),
                false
        );
    }

    public static AppConfig parse(String[] args) {
        Path questionDb = Path.of("data", "database.db");
        Path userDb = Path.of("data", "user_data.db");
        Path analysisFile = Path.of("data", "analysis.md");
        Path promptOverrideFile = Path.of("data", "prompt_override.txt");
        boolean noAnsi = false;

        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            switch (arg) {
                case "--question-db" -> questionDb = Path.of(requireValue(args, ++i, arg));
                case "--user-db" -> userDb = Path.of(requireValue(args, ++i, arg));
                case "--analysis-file" -> analysisFile = Path.of(requireValue(args, ++i, arg));
                case "--prompt-override" -> promptOverrideFile = Path.of(requireValue(args, ++i, arg));
                case "--no-ansi" -> noAnsi = true;
                default -> throw new IllegalArgumentException("未知参数：" + arg);
            }
        }
        return new AppConfig(questionDb, userDb, analysisFile, promptOverrideFile, noAnsi);
    }

    private static String requireValue(String[] args, int index, String option) {
        if (index >= args.length || args[index].isEmpty()) {
            throw new IllegalArgumentException("参数缺少取值：" + option);
        }
        return args[index];
    }

    public static String usage() {
        return """
                用法：java -jar target/quiz-console.jar [选项]

                选项：
                  --question-db <path>       题库数据库路径，默认 data/database.db
                  --user-db <path>           用户数据库路径，默认 data/user_data.db
                  --analysis-file <path>     AI 解析追加文件，默认 data/analysis.md
                  --prompt-override <path>   提示词覆盖文件，默认 data/prompt_override.txt
                  --no-ansi                  禁用清屏与颜色（重定向输出时会自动禁用）
                  --help, -h                 显示本帮助并退出
                """;
    }
}
