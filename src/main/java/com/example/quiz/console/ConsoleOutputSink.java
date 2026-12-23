package com.example.quiz.console;

import com.example.quiz.domain.AnswerResult;
import com.example.quiz.domain.PracticeMode;
import com.example.quiz.domain.Question;
import com.example.quiz.domain.QuestionType;
import com.example.quiz.domain.SessionSummary;
import com.example.quiz.domain.Subject;
import com.example.quiz.domain.SubjectStatistics;
import com.example.quiz.interaction.OutputEvent;
import com.example.quiz.interaction.OutputSink;

import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/**
 * 终端展示实现。ANSI 清屏和颜色只存在于这一适配器中，核心只发送 OutputEvent。
 */
public final class ConsoleOutputSink implements OutputSink {
    private static final String RESET = "\u001b[0m";
    private static final String RED = "\u001b[1;31m";
    private static final String GREEN = "\u001b[1;32m";
    private static final String YELLOW = "\u001b[1;33m";
    private static final String BLUE = "\u001b[1;34m";
    private static final String MAGENTA = "\u001b[1;35m";
    private static final String BOLD_YELLOW_BLINK = "\u001b[1;6;33m";

    private final PrintWriter writer;
    private final boolean ansi;

    public ConsoleOutputSink(OutputStream outputStream, boolean ansi) {
        this.writer = new PrintWriter(
                new OutputStreamWriter(outputStream, StandardCharsets.UTF_8), true);
        this.ansi = ansi;
    }

    @Override
    public void emit(OutputEvent event) {
        if (event instanceof OutputEvent.Banner banner) {
            showBanner(banner);
        } else if (event instanceof OutputEvent.SubjectList subjectList) {
            showSubjects(subjectList.subjects());
        } else if (event instanceof OutputEvent.Menu menu) {
            showMenu(menu.modes());
        } else if (event instanceof OutputEvent.Prompt prompt) {
            println(prompt.text());
        } else if (event instanceof OutputEvent.Message message) {
            showMessage(message);
        } else if (event instanceof OutputEvent.ClearScreen) {
            clearScreen();
        } else if (event instanceof OutputEvent.QuestionShown questionShown) {
            showQuestionProgress(questionShown);
        } else if (event instanceof OutputEvent.AnswerEvaluated evaluated) {
            showAnswer(evaluated.result());
        } else if (event instanceof OutputEvent.CorrectAnswerRevealed revealed) {
            println(color(RED, "答案[" + revealed.correctAnswer() + "]"));
        } else if (event instanceof OutputEvent.SessionSummaryShown summaryShown) {
            showSummary(summaryShown.summary());
        } else if (event instanceof OutputEvent.StatisticsShown statisticsShown) {
            showStatistics(statisticsShown.statistics(), statisticsShown.callCount());
        } else if (event instanceof OutputEvent.AiContent aiContent) {
            showAiContent(aiContent.question(), aiContent.content());
        } else {
            throw new IllegalArgumentException("不支持的输出事件：" + event.getClass().getName());
        }
    }

    private void showBanner(OutputEvent.Banner banner) {
        println("------" + banner.version() + "------");
        println("################################");
        println("# 大模型解析服务已为您服务" + banner.callCount() + "次 #");
        println("################################");
    }

    private void showSubjects(List<Subject> subjects) {
        for (Subject subject : subjects) {
            println(subject.id() + "." + subject.title());
        }
    }

    private void showMenu(List<PracticeMode> modes) {
        for (PracticeMode mode : modes) {
            println(mode.menuNumber() + "." + mode.label());
        }
    }

    private void showMessage(OutputEvent.Message message) {
        String text = message.text();
        switch (message.level()) {
            case ERROR -> println(color(RED, text));
            case WARN -> println(color(YELLOW, text));
            case INFO -> println(text);
        }
    }

    private void clearScreen() {
        if (ansi) {
            writer.print("\u001b[2J\u001b[3J\u001b[H");
            writer.flush();
        }
    }

    private void showQuestionProgress(OutputEvent.QuestionShown shown) {
        Question question = shown.question();
        println(shown.ordinal() + "/" + shown.total()
                + "   序号：" + question.rawIndex()
                + "  章节：" + question.chapter());
        println(coloredTypeLabel(question.type()));
        println(question.title());
        printOptions(question);
    }

    private void showAnswer(AnswerResult result) {
        if (result.questionType() != QuestionType.FILL_BLANK) {
            println(color(YELLOW, "您的选择：" + result.userAnswer()));
        }
        if (result.correct()) {
            println(color(GREEN, "正确"));
        } else {
            println(color(RED, "答案[" + result.correctAnswer() + "]"));
        }
    }

    private void showSummary(SessionSummary summary) {
        if (summary.isExam()) {
            if (Boolean.TRUE.equals(summary.passed())) {
                println(color(GREEN, "恭喜您，考试合格"));
            } else {
                println(color(RED, "很遗憾，考试不合格"));
            }
        }
        long totalSeconds = summary.elapsedSeconds();
        long minutes = totalSeconds / 60;
        long seconds = totalSeconds % 60;
        String time = String.format(Locale.ROOT, "%02d分%02d秒", minutes, seconds);
        println("您的最终得分：" + summary.score()
                + ",其中错" + summary.singleJudgeWrong() + "道单选，"
                + summary.multipleWrong() + "道多选，"
                + summary.fillBlankWrong() + "道填空，用时" + time);
    }

    private void showStatistics(SubjectStatistics statistics, int callCount) {
        println("科目：" + statistics.subject().title());
        println("题目总数：" + statistics.totalQuestions());
        println("已完成：" + statistics.doneCount()
                + String.format(Locale.ROOT, "（%.1f%%）", statistics.completionPercent()));
        println("错题数：" + statistics.wrongCount());
        println("未完成：" + statistics.remainingCount());
        println("AI 服务累计调用次数：" + callCount);
    }

    private void showAiContent(Question question, String content) {
        println(coloredTypeLabel(question.type()));
        println(question.title());
        printOptions(question);
        println();
        println("AI解析如下:");
        println(content);
    }

    private void printOptions(Question question) {
        QuestionType type = question.type();
        if (type == QuestionType.SINGLE || type == QuestionType.MULTIPLE) {
            int count = question.hasOptionE() ? 5 : 4;
            for (int i = 1; i <= count; i++) {
                println(com.example.quiz.core.AnswerEvaluator.letter(i)
                        + ":" + question.optionText(i));
            }
        } else if (type == QuestionType.JUDGE) {
            println("A:" + question.optionText(1));
            println("B:" + question.optionText(2));
        }
    }

    private String coloredTypeLabel(QuestionType type) {
        String label = "[" + type.label() + "]";
        return switch (type) {
            case SINGLE -> label;
            case MULTIPLE -> color(BOLD_YELLOW_BLINK, label);
            case JUDGE -> color(BLUE, label);
            case FILL_BLANK -> color(MAGENTA, label);
        };
    }

    private String color(String code, String text) {
        if (!ansi) {
            return text;
        }
        return code + text + RESET;
    }

    private void println() {
        writer.println();
    }

    private void println(String text) {
        writer.println(text);
    }
}
