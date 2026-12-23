package com.example.quiz.console;

import com.example.quiz.core.AiAnalysisService;
import com.example.quiz.core.QuestionBankLoader;
import com.example.quiz.core.QuizEngine;
import com.example.quiz.core.StatisticsService;
import com.example.quiz.domain.PracticeMode;
import com.example.quiz.domain.Subject;
import com.example.quiz.domain.SubjectStatistics;
import com.example.quiz.domain.UserProgress;
import com.example.quiz.interaction.InputAbortedException;
import com.example.quiz.interaction.InputSource;
import com.example.quiz.interaction.OutputEvent;
import com.example.quiz.interaction.OutputSink;
import com.example.quiz.persistence.MiscRepository;
import com.example.quiz.persistence.ProgressRepository;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * 控制台流程编排：初始化后展示横幅与科目列表，读取科目/模式选择，
 * 把答题流程交给 QuizEngine，把纯文本输入输出留给 ConsoleInputSource/OutputSink。
 */
public final class ConsoleApplication {
    private final QuestionBankLoader questionBankLoader;
    private final ProgressRepository progressRepository;
    private final MiscRepository miscRepository;
    private final AiAnalysisService aiAnalysisService;
    private final InputSource input;
    private final OutputSink output;
    private final Random random;
    private final StatisticsService statisticsService = new StatisticsService();

    public ConsoleApplication(
            QuestionBankLoader questionBankLoader,
            ProgressRepository progressRepository,
            MiscRepository miscRepository,
            AiAnalysisService aiAnalysisService,
            InputSource input,
            OutputSink output,
            Random random
    ) {
        this.questionBankLoader = Objects.requireNonNull(questionBankLoader, "questionBankLoader");
        this.progressRepository = Objects.requireNonNull(progressRepository, "progressRepository");
        this.miscRepository = Objects.requireNonNull(miscRepository, "miscRepository");
        this.aiAnalysisService = Objects.requireNonNull(aiAnalysisService, "aiAnalysisService");
        this.input = Objects.requireNonNull(input, "input");
        this.output = Objects.requireNonNull(output, "output");
        this.random = Objects.requireNonNull(random, "random");
    }

    /**
     * @return 进程退出码：0 正常完成，1 无效选择/用户中断。
     * 原程序一次运行只执行一个模式，这里保持同样的单次流程。
     */
    public int run() {
        try {
            String version = questionBankLoader.loadSystemVersion();
            int callCount = miscRepository.load().callCount();
            output.emit(new OutputEvent.Banner(version, callCount));

            List<Subject> subjects = questionBankLoader.loadSubjects();
            output.emit(new OutputEvent.SubjectList(subjects));
            output.emit(new OutputEvent.Prompt("请输入科目编号（输入后回车）："));
            Subject subject = selectSubject(subjects, input.readText());
            if (subject == null) {
                output.emit(new OutputEvent.Message(OutputEvent.MessageLevel.ERROR, "无效的科目编号"));
                return 1;
            }

            QuestionBankLoader.LoadedSubject loaded = questionBankLoader.load(subject, random);
            UserProgress progress = progressRepository.loadOrCreate(subject.id());

            output.emit(new OutputEvent.Menu(Arrays.asList(PracticeMode.values())));
            output.emit(new OutputEvent.Prompt("请选择模式编号（输入后回车）："));
            PracticeMode mode = selectMode(input.readText());
            if (mode == null) {
                output.emit(new OutputEvent.Message(OutputEvent.MessageLevel.ERROR, "无效的模式编号"));
                return 1;
            }

            if (mode == PracticeMode.CLEAR) {
                progress.clear();
                progressRepository.clear(subject.id());
                output.emit(new OutputEvent.Message(OutputEvent.MessageLevel.INFO, "已清除"));
                return 0;
            }
            if (mode == PracticeMode.STATISTICS) {
                SubjectStatistics statistics = statisticsService.compute(
                        subject, loaded.questions().size(), progress);
                output.emit(new OutputEvent.StatisticsShown(statistics, callCount));
                return 0;
            }

            QuizEngine engine = new QuizEngine(progressRepository, aiAnalysisService);
            engine.run(mode, subject, loaded.questions(), progress, input, output, random);
            return 0;
        } catch (InputAbortedException e) {
            output.emit(new OutputEvent.Message(OutputEvent.MessageLevel.WARN, "已取消。"));
            return 1;
        }
    }

    private static Subject selectSubject(List<Subject> subjects, String rawText) {
        Integer id = parseInt(rawText);
        if (id == null) {
            return null;
        }
        for (Subject subject : subjects) {
            if (subject.id() == id) {
                return subject;
            }
        }
        return null;
    }

    private static PracticeMode selectMode(String rawText) {
        Integer number = parseInt(rawText);
        if (number == null) {
            return null;
        }
        return PracticeMode.fromMenuNumber(number).orElse(null);
    }

    private static Integer parseInt(String rawText) {
        if (rawText == null) {
            return null;
        }
        try {
            return Integer.valueOf(rawText.strip());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
