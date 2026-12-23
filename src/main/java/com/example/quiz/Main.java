package com.example.quiz;

import com.example.quiz.config.AppConfig;
import com.example.quiz.console.ConsoleApplication;
import com.example.quiz.console.ConsoleInputSource;
import com.example.quiz.console.ConsoleOutputSink;
import com.example.quiz.core.FernetCipher;
import com.example.quiz.core.OpenAiAnalysisService;
import com.example.quiz.core.QuestionBankLoader;
import com.example.quiz.persistence.DataAccessException;
import com.example.quiz.persistence.DatabaseManager;
import com.example.quiz.persistence.MiscRepository;
import com.example.quiz.persistence.ProgressRepository;
import com.example.quiz.persistence.QuestionBankRepository;
import com.example.quiz.persistence.UserDatabaseInitializer;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.Console;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.lang.reflect.Method;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Random;

/**
 * 桌面 JVM 入口。所有对 System.in/System.out/System.err 的访问都集中在入口和
 * console 适配器中，核心业务与交互接口不依赖标准流。
 */
public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        System.exit(run(args));
    }

    /**
     * 便于自动化调用而不强制退出 JVM；main 只负责把返回值转换为进程退出码。
     */
    static int run(String[] args) {
        PrintWriter errorWriter = new PrintWriter(
                new OutputStreamWriter(System.err, StandardCharsets.UTF_8), true);
        for (String arg : args) {
            if ("--help".equals(arg) || "-h".equals(arg)) {
                PrintWriter helpWriter = new PrintWriter(
                        new OutputStreamWriter(System.out, StandardCharsets.UTF_8), true);
                helpWriter.print(AppConfig.usage());
                helpWriter.flush();
                return 0;
            }
        }

        AppConfig config;
        try {
            config = AppConfig.parse(args);
        } catch (IllegalArgumentException e) {
            errorWriter.println("参数错误：" + e.getMessage());
            errorWriter.println(AppConfig.usage());
            return 2;
        }

        boolean ansi = !config.noAnsi() && isInteractiveTerminal();
        ConsoleOutputSink outputSink = new ConsoleOutputSink(System.out, ansi);
        ConsoleInputSource inputSource = new ConsoleInputSource(
                new InputStreamReader(System.in, StandardCharsets.UTF_8));

        try (DatabaseManager databaseManager = DatabaseManager.open(config.questionDb(), config.userDb())) {
            new UserDatabaseInitializer(databaseManager.userConnection()).initialize();

            ObjectMapper objectMapper = new ObjectMapper();
            QuestionBankRepository questionBankRepository =
                    new QuestionBankRepository(databaseManager.questionConnection());
            QuestionBankLoader questionBankLoader =
                    new QuestionBankLoader(questionBankRepository, objectMapper);
            ProgressRepository progressRepository =
                    new ProgressRepository(databaseManager.userConnection(), objectMapper);
            MiscRepository miscRepository = new MiscRepository(databaseManager.userConnection());

            HttpClient httpClient = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(15))
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .build();
            OpenAiAnalysisService aiAnalysisService = new OpenAiAnalysisService(
                    miscRepository,
                    objectMapper,
                    new FernetCipher(FernetCipher.DEFAULT_KEY),
                    config.analysisFile(),
                    config.promptOverrideFile(),
                    httpClient
            );

            ConsoleApplication application = new ConsoleApplication(
                    questionBankLoader,
                    progressRepository,
                    miscRepository,
                    aiAnalysisService,
                    inputSource,
                    outputSink,
                    new Random()
            );
            return application.run();
        } catch (DataAccessException e) {
            errorWriter.println("数据库错误：" + e.getMessage());
            return 1;
        } catch (RuntimeException e) {
            errorWriter.println("运行失败：" + e);
            return 1;
        }
    }

    /**
     * JDK 22+ 的 Console.isTerminal() 能判断标准流是否真的连接终端；更早的 JDK 没有该方法，
     * 只能退回到 System.console() != null 的近似判断。重定向验收时可显式加 --no-ansi。
     */
    private static boolean isInteractiveTerminal() {
        Console console = System.console();
        if (console == null) {
            return false;
        }
        try {
            Method isTerminal = Console.class.getMethod("isTerminal");
            return Boolean.TRUE.equals(isTerminal.invoke(console));
        } catch (NoSuchMethodException e) {
            return true;
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }
}
