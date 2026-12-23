package com.example.quiz.core;

import com.example.quiz.domain.AnswerResult;
import com.example.quiz.domain.PracticeMode;
import com.example.quiz.domain.Question;
import com.example.quiz.domain.QuestionType;
import com.example.quiz.domain.SessionSummary;
import com.example.quiz.domain.Subject;
import com.example.quiz.domain.UserProgress;
import com.example.quiz.interaction.InputAbortedException;
import com.example.quiz.interaction.InputKey;
import com.example.quiz.interaction.InputSource;
import com.example.quiz.interaction.OutputEvent;
import com.example.quiz.interaction.OutputSink;
import com.example.quiz.port.ProgressStore;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * 刷题/考试会话引擎：组题、逐题作答、错题处理、保存进度、结算。
 * 只通过 InputSource/OutputSink 与外部交互，不依赖控制台或 System.in/out。
 */
public final class QuizEngine {
    private final ProgressStore progressRepository;
    private final AiAnalysisService aiAnalysisService;
    private final AnswerEvaluator evaluator = new AnswerEvaluator();

    public QuizEngine(ProgressStore progressRepository, AiAnalysisService aiAnalysisService) {
        this.progressRepository = progressRepository;
        this.aiAnalysisService = aiAnalysisService;
    }

    /**
     * 执行一个模式。Esc/EOF 导致的中断在内部被收拢为正常结算，
     * 已作答的题目在作答当时已经写入 SQLite。
     */
    public SessionSummary run(
            PracticeMode mode,
            Subject subject,
            List<Question> questions,
            UserProgress progress,
            InputSource input,
            OutputSink output,
            Random random
    ) {
        if (mode == null || !mode.isQuizMode()) {
            throw new IllegalArgumentException("QuizEngine 只处理刷题/考试模式：" + mode);
        }
        QuizSessionPlanner.validateQuestions(questions);

        PreparedSession prepared = prepare(mode, subject, questions, progress, random, output);
        List<Integer> queue = prepared.queue();
        int score = 0;
        int singleJudgeWrong = 0;
        int multipleWrong = 0;
        int fillBlankWrong = 0;
        Instant start = Instant.now();

        try {
            int ordinal = 0;
            for (int position : queue) {
                ordinal++;
                Question question = questions.get(position);
                output.emit(new OutputEvent.QuestionShown(ordinal, queue.size(), question));

                if (mode == PracticeMode.RECITE) {
                    // 背题模式复用原程序的错题处理：显示答案并加入 wrong，不加入 done、
                    // 不加分，也不增加任何错误计数。
                    output.emit(new OutputEvent.CorrectAnswerRevealed(evaluator.revealCorrectAnswer(question)));
                    progress.markWrong(position);
                    progressRepository.save(progress);
                    output.emit(new OutputEvent.Prompt("按Esc以退出"));
                    input.readKey();
                    output.emit(new OutputEvent.ClearScreen());
                    continue;
                }

                AnswerResult result = askAndEvaluate(question, subject, input, output);
                if (result.correct()) {
                    score += result.scoreDelta();
                    progress.markCorrect(position);
                    progressRepository.save(progress);
                    output.emit(new OutputEvent.AnswerEvaluated(result));
                } else {
                    switch (result.category()) {
                        case SINGLE_OR_JUDGE -> singleJudgeWrong++;
                        case MULTIPLE -> multipleWrong++;
                        case FILL_BLANK -> fillBlankWrong++;
                        case NONE -> throw new IllegalStateException("错误结果缺少错误分类");
                    }
                    progress.markWrong(position);
                    progressRepository.save(progress);
                    output.emit(new OutputEvent.AnswerEvaluated(result));

                    output.emit(new OutputEvent.Prompt(
                            "按F1查看AI解析\n按Esc键退出\n按其他键开始下一道"));
                    InputKey command = input.readKey();
                    if (command == InputKey.F1) {
                        aiAnalysisService.analyze(question, subject.title(), input, output);
                    }
                }
                output.emit(new OutputEvent.ClearScreen());
            }
        } catch (InputAbortedException ignored) {
            // 与原程序 KeyboardInterrupt 行为对应：保留已完成题目的进度，仍然进行结算。
        }

        Duration elapsed = Duration.between(start, Instant.now());
        Integer fullScore = prepared.examFullScore();
        Boolean passed = null;
        if (mode == PracticeMode.EXAM) {
            // 整数比较，等价于原逻辑 score < fullScore * 0.9 为不合格；90% 整好及格。
            passed = score * 10 >= fullScore * 9;
        }
        SessionSummary summary = new SessionSummary(
                mode,
                score,
                singleJudgeWrong,
                multipleWrong,
                fillBlankWrong,
                queue.size(),
                elapsed,
                fullScore,
                passed
        );
        output.emit(new OutputEvent.SessionSummaryShown(summary));
        output.emit(new OutputEvent.Prompt("按任意键继续...（直接回车）"));
        try {
            input.readKey();
        } catch (InputAbortedException ignored) {
            // 结算页面的 Esc/EOF 只结束等待，不影响已经生成的结算数据。
        }
        return summary;
    }

    private AnswerResult askAndEvaluate(
            Question question,
            Subject subject,
            InputSource input,
            OutputSink output
    ) {
        return switch (question.type()) {
            case SINGLE, JUDGE -> {
                output.emit(new OutputEvent.Prompt("按Esc退出\n请输入选项（按 A-E 或 1-5，输入后回车）："));
                InputKey key = input.readKey();
                yield evaluator.evaluateSingleOrJudge(question, subject, key);
            }
            case MULTIPLE -> {
                output.emit(new OutputEvent.Prompt("请输入选项（如 AB、A,B 或 1,2，输入后回车）："));
                yield evaluator.evaluateMultiple(question, subject, input.readText());
            }
            case FILL_BLANK -> {
                output.emit(new OutputEvent.Prompt("请输入答案，多个空用空格隔开（输入后回车）："));
                yield evaluator.evaluateFillBlank(question, subject, input.readText());
            }
        };
    }

    private PreparedSession prepare(
            PracticeMode mode,
            Subject subject,
            List<Question> questions,
            UserProgress progress,
            Random random,
            OutputSink output
    ) {
        QuizSessionPlanner.Plan plan = new QuizSessionPlanner()
                .plan(mode, subject, questions, progress, random);
        for (String warning : plan.warnings()) {
            output.emit(new OutputEvent.Message(OutputEvent.MessageLevel.WARN, warning));
        }
        return new PreparedSession(plan.queue(), plan.examFullScore());
    }

    private record PreparedSession(List<Integer> queue, Integer examFullScore) {
    }
}
