package com.example.quiz.interaction;

import com.example.quiz.domain.AnswerResult;
import com.example.quiz.domain.PracticeMode;
import com.example.quiz.domain.Question;
import com.example.quiz.domain.SessionSummary;
import com.example.quiz.domain.Subject;
import com.example.quiz.domain.SubjectStatistics;

import java.util.List;

/**
 * 核心到展示层的结构化事件。
 * 展示层负责中文排版、颜色和清屏；Android 端可以按事件类型渲染原生界面。
 */
public sealed interface OutputEvent {

    enum MessageLevel {
        INFO,
        WARN,
        ERROR
    }

    /** 启动横幅：题库版本与 AI 服务累计调用次数。 */
    record Banner(String version, int callCount) implements OutputEvent {
        public Banner {
            if (version == null) {
                version = "";
            }
        }
    }

    /** 科目列表。 */
    record SubjectList(List<Subject> subjects) implements OutputEvent {
        public SubjectList {
            subjects = List.copyOf(subjects);
        }
    }

    /** 主菜单选项。 */
    record Menu(List<PracticeMode> modes) implements OutputEvent {
        public Menu {
            modes = List.copyOf(modes);
        }
    }

    /** 需要展示给用户的提示文本，随后由调用方通过 InputSource 读取输入。 */
    record Prompt(String text) implements OutputEvent {
        public Prompt {
            if (text == null) {
                text = "";
            }
        }
    }

    /** 普通状态/错误/WARN 信息。 */
    record Message(MessageLevel level, String text) implements OutputEvent {
        public Message {
            if (level == null) {
                throw new IllegalArgumentException("消息级别不能为空");
            }
            if (text == null) {
                text = "";
            }
        }
    }

    /** 清屏请求；控制台适配器在非交互环境下会忽略 ANSI 转义。 */
    record ClearScreen() implements OutputEvent {
    }

    /** 展示一道题及当前会话进度。 */
    record QuestionShown(int ordinal, int total, Question question) implements OutputEvent {
        public QuestionShown {
            if (ordinal <= 0 || total <= 0 || ordinal > total) {
                throw new IllegalArgumentException("题目进度非法：" + ordinal + "/" + total);
            }
            if (question == null) {
                throw new IllegalArgumentException("题目不能为空");
            }
        }
    }

    /** 展示实际作答结果：选择、对错与正确答案。 */
    record AnswerEvaluated(AnswerResult result) implements OutputEvent {
        public AnswerEvaluated {
            if (result == null) {
                throw new IllegalArgumentException("作答结果不能为空");
            }
        }
    }

    /** 背题模式直接揭示答案，不产生用户作答。 */
    record CorrectAnswerRevealed(String correctAnswer) implements OutputEvent {
        public CorrectAnswerRevealed {
            if (correctAnswer == null) {
                correctAnswer = "";
            }
        }
    }

    /** 会话结算。 */
    record SessionSummaryShown(SessionSummary summary) implements OutputEvent {
        public SessionSummaryShown {
            if (summary == null) {
                throw new IllegalArgumentException("结算数据不能为空");
            }
        }
    }

    /** 当前科目的学习统计。 */
    record StatisticsShown(SubjectStatistics statistics, int callCount) implements OutputEvent {
        public StatisticsShown {
            if (statistics == null) {
                throw new IllegalArgumentException("统计数据不能为空");
            }
        }
    }

    /** AI 解析结果；展示层负责把题目与 Markdown 原文输出。 */
    record AiContent(Question question, String content) implements OutputEvent {
        public AiContent {
            if (question == null) {
                throw new IllegalArgumentException("题目不能为空");
            }
            if (content == null) {
                content = "";
            }
        }
    }
}
