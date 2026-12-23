package com.example.quiz;

import com.example.quiz.core.AnswerEvaluator;
import com.example.quiz.core.QuizSessionNavigator;
import com.example.quiz.domain.AnswerKey;
import com.example.quiz.domain.AnswerResult;
import com.example.quiz.domain.PracticeMode;
import com.example.quiz.domain.Question;
import com.example.quiz.domain.QuestionType;
import com.example.quiz.domain.SessionSummary;
import com.example.quiz.domain.Subject;
import com.example.quiz.domain.UserProgress;
import com.example.quiz.interaction.InputKey;
import com.example.quiz.port.ProgressStore;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 可导航会话的核心规则：任意下标跳转不改变其它题状态；提交只影响该题进度；
 * 计分、错误分类、背题 wrong 语义与 QuizEngine 一致，summary 结构可直接复用。
 */
class QuizSessionNavigatorTest {

    @Test
    void navigationKeepsStateAndSubmissionOnlyChangesTheTargetQuestion() {
        Subject subject = new Subject(1, "测试科目", List.of(2, 1, 1, 1), List.of(1, 2, 3, 4));
        List<Question> questions = List.of(
                single(0, 2),
                multiple(1, List.of(2, 3)),
                fill(2, "答案"),
                judge(3, 1)
        );
        UserProgress progress = new UserProgress(1, List.of(), List.of());
        CapturingProgressStore store = new CapturingProgressStore();
        QuizSessionNavigator navigator = new QuizSessionNavigator(
                PracticeMode.SEQUENTIAL, subject, questions, progress, store, new Random(7));

        assertEquals(4, navigator.size());
        assertEquals("题 2", navigator.questionAt(2).title());
        assertNull(navigator.resultAt(2));
        assertNull(navigator.visit(2));
        assertEquals(0, store.saves);
        assertEquals(0, navigator.answeredCount());
        assertEquals(0, navigator.score());

        // 任意走到 index 2 并作答：其余题保持未作答，保存一次。
        AnswerResult fillResult = navigator.submitFillBlank(2, " 答案 ");
        assertTrue(fillResult.correct());
        assertEquals(4, navigator.score());
        assertEquals(1, store.saves);
        assertEquals(Set.of(2), progress.doneSet());
        assertEquals(Set.of(), progress.wrongSet());
        assertNull(navigator.resultAt(0));
        assertNull(navigator.resultAt(1));
        assertNull(navigator.resultAt(3));

        AnswerResult wrong = navigator.submitSingleOrJudge(0, InputKey.A);
        assertFalse(wrong.correct());
        assertEquals(AnswerResult.ErrorCategory.SINGLE_OR_JUDGE, wrong.category());
        assertEquals(1, navigator.wrongAnswerCount());
        assertEquals(Set.of(1), progress.wrongSet());
        assertEquals(2, store.saves);
        assertEquals("A", navigator.resultAt(0).userAnswer());
        assertEquals(4, navigator.score());

        AnswerResult multipleResult = navigator.submitMultiple(1, "B,C");
        assertTrue(multipleResult.correct());
        assertEquals(6, navigator.score());
        assertEquals(2, navigator.correctAnswerCount());
        assertEquals(3, navigator.answeredCount());
        assertFalse(navigator.allDone());
        assertFalse(navigator.isRevealed(2));

        // 回到已作答题：结果与分数不变；重复提交被拒绝，且不会写入进度。
        assertEquals(fillResult, navigator.resultAt(2));
        assertEquals(wrong, navigator.resultAt(0));
        int savesBefore = store.saves;
        assertThrows(IllegalStateException.class,
                () -> navigator.submitSingleOrJudge(0, InputKey.B));
        assertEquals(savesBefore, store.saves);

        AnswerResult judgeResult = navigator.submitSingleOrJudge(3, InputKey.A);
        assertTrue(judgeResult.correct());
        assertTrue(navigator.allDone());
        assertEquals(9, navigator.score());
        assertEquals(4, navigator.answeredCount());
        assertEquals(Set.of(1, 2, 3), progress.doneSet());
        assertEquals(Set.of(1), progress.wrongSet());

        SessionSummary summary = navigator.summary();
        assertEquals(PracticeMode.SEQUENTIAL, summary.mode());
        assertEquals(9, summary.score());
        assertEquals(1, summary.singleJudgeWrong());
        assertEquals(0, summary.multipleWrong());
        assertEquals(0, summary.fillBlankWrong());
        assertEquals(4, summary.totalQuestions());
        assertEquals(4, store.saves);
        assertFalse(summary.isExam());
        assertNull(summary.fullScore());
        assertTrue(summary.elapsedSeconds() >= 0);
    }

    @Test
    void reciteMarksOnlyTheVisitedQuestionAndAllowsReversibleNavigation() {
        Subject subject = new Subject(1, "测试科目", List.of(1, 1, 1, 1), List.of(1, 1, 1, 1));
        List<Question> questions = List.of(
                single(0, 1),
                judge(1, 2),
                fill(2, "甲")
        );
        UserProgress progress = new UserProgress(1, List.of(), List.of());
        CapturingProgressStore store = new CapturingProgressStore();
        QuizSessionNavigator navigator = new QuizSessionNavigator(
                PracticeMode.RECITE, subject, questions, progress, store, new Random(1));

        assertThrows(IllegalStateException.class,
                () -> navigator.submitSingleOrJudge(0, InputKey.A));
        assertEquals("B", navigator.visit(1));
        assertTrue(navigator.isRevealed(1));
        assertEquals(Set.of(2), progress.wrongSet());
        assertEquals(Set.of(), progress.doneSet());
        assertEquals(1, store.saves);
        assertFalse(navigator.isRevealed(0));
        assertFalse(navigator.allDone());

        // 重复进入不重复改写进度；跳回其它题不改变已浏览题的状态。
        assertEquals("B", navigator.visit(1));
        assertEquals(1, store.saves);
        assertEquals("A", navigator.visit(0));
        assertEquals(2, store.saves);
        assertEquals("B", navigator.visit(1));
        assertEquals(Set.of(1, 2), progress.wrongSet());
        assertEquals(2, store.saves);

        assertEquals("甲", navigator.visit(2));
        assertTrue(navigator.allDone());
        assertEquals(3, store.saves);
        assertEquals(Set.of(1, 2, 3), progress.wrongSet());

        SessionSummary summary = navigator.summary();
        assertEquals(PracticeMode.RECITE, summary.mode());
        assertEquals(0, summary.score());
        assertEquals(0, summary.singleJudgeWrong());
        assertEquals(0, summary.multipleWrong());
        assertEquals(0, summary.fillBlankWrong());
        assertEquals(3, summary.totalQuestions());
        assertNull(summary.fullScore());
        assertNull(summary.passed());
        assertEquals(0, navigator.answeredCount());
    }

    @Test
    void examUsesPlannerFullScoreAndCanBeCompletedInAnyOrder() {
        Subject subject = new Subject(2, "测试科目", List.of(1, 1, 1, 1), List.of(2, 3, 2, 4));
        List<Question> questions = List.of(
                single(0, 2),
                multiple(1, List.of(1, 3)),
                fill(2, "甲", "乙"),
                judge(3, 1)
        );
        UserProgress progress = new UserProgress(2, List.of(), List.of());
        CapturingProgressStore store = new CapturingProgressStore();
        QuizSessionNavigator navigator = new QuizSessionNavigator(
                PracticeMode.EXAM, subject, questions, progress, store, new Random(42));

        assertEquals(4, navigator.size());
        SessionSummary initial = navigator.summary();
        assertEquals(11, initial.fullScore());
        assertEquals(0, initial.score());
        assertFalse(initial.passed());
        assertTrue(initial.isExam());

        // 故意倒序提交，验证导航会话不要求顺序作答且考试满分不依赖提交顺序。
        for (int index = navigator.size() - 1; index >= 0; index--) {
            Question question = navigator.questionAt(index);
            switch (question.type()) {
                case SINGLE, JUDGE -> navigator.submitSingleOrJudge(
                        index,
                        InputKey.valueOf(AnswerEvaluator.letter(
                                ((AnswerKey.Single) question.answerKey()).optionIndex())));
                case MULTIPLE -> {
                    AnswerKey.Multiple multiple = (AnswerKey.Multiple) question.answerKey();
                    StringBuilder input = new StringBuilder();
                    for (Integer optionIndex : multiple.optionIndexes()) {
                        input.append(AnswerEvaluator.letter(optionIndex));
                    }
                    navigator.submitMultiple(index, input.toString());
                }
                case FILL_BLANK -> navigator.submitFillBlank(
                        index, ((AnswerKey.FillBlank) question.answerKey()).acceptedAnswers().get(0));
            }
        }
        assertTrue(navigator.allDone());
        SessionSummary complete = navigator.summary();
        assertEquals(11, complete.score());
        assertEquals(11, complete.fullScore());
        assertTrue(complete.passed());
        assertEquals(0, complete.singleJudgeWrong());
        assertEquals(0, complete.multipleWrong());
        assertEquals(0, complete.fillBlankWrong());
        assertEquals(4, complete.totalQuestions());
        assertEquals(4, store.saves);
    }

    @Test
    void correctingAnAnswerReplacesTheQuestionAndRecomputesStats() {
        Subject subject = new Subject(1, "测试科目", List.of(1, 1, 1, 1), List.of(1, 1, 1, 1));
        List<Question> questions = List.of(single(0, 2));
        UserProgress progress = new UserProgress(1, List.of(), List.of());
        CapturingProgressStore store = new CapturingProgressStore();
        QuizSessionNavigator navigator = new QuizSessionNavigator(
                PracticeMode.SEQUENTIAL, subject, questions, progress, store, new Random(7));

        assertFalse(navigator.submitSingleOrJudge(0, InputKey.A).correct());
        assertEquals(0, navigator.score());
        assertEquals(1, navigator.wrongAnswerCount());
        assertEquals(Set.of(1), progress.wrongSet());

        Question corrected = navigator.questionAt(0).withAnswerKey(new AnswerKey.Single(1));
        AnswerResult replacement = new AnswerEvaluator()
                .evaluateSingleOrJudge(corrected, subject, InputKey.A);
        assertTrue(replacement.correct());
        navigator.applyQuestionCorrection(0, corrected, replacement);

        assertEquals(corrected, navigator.questionAt(0));
        assertEquals(1, ((AnswerKey.Single) navigator.questionAt(0).answerKey()).optionIndex());
        assertEquals(replacement, navigator.resultAt(0));
        assertTrue(navigator.resultAt(0).correct());
        assertEquals(1, navigator.score());
        assertEquals(0, navigator.wrongAnswerCount());
        assertEquals(Set.of(), progress.wrongSet());
        assertEquals(Set.of(0), progress.doneSet());
        assertEquals(2, store.saves);
        assertEquals(0, navigator.summary().singleJudgeWrong());
    }

    @Test
    void favoriteReviewUsesOneBasedFavoriteNumbersAndNormalGrading() {
        Subject subject = new Subject(1, "测试科目", List.of(1, 1, 1, 1), List.of(1, 1, 1, 1));
        List<Question> questions = List.of(
                single(0, 2),
                judge(1, 2),
                fill(2, "甲")
        );
        UserProgress progress = new UserProgress(1, List.of(), List.of());
        CapturingProgressStore store = new CapturingProgressStore();
        QuizSessionNavigator navigator = QuizSessionNavigator.favoriteReview(
                subject, questions, progress, store, List.of(3, 1, 3, 99), new Random(5));

        assertTrue(navigator.isFavoriteReview());
        assertEquals(2, navigator.size());
        assertEquals("题 2", navigator.questionAt(0).title());
        assertEquals("题 0", navigator.questionAt(1).title());
        assertEquals(1, navigator.warnings().size());
        assertFalse(navigator.isRecite());
        assertNull(navigator.resultAt(0));

        assertTrue(navigator.submitFillBlank(0, "甲").correct());
        assertEquals(Set.of(2), progress.doneSet());
        assertEquals(1, navigator.score());
        assertEquals(1, store.saves);
        assertEquals(2, navigator.size());
        assertFalse(navigator.allDone());
    }

    private static Question single(int position, int correctOption) {
        return new Question(position, position + 1, "第一章", QuestionType.SINGLE,
                "题 " + position, List.of("A项", "B项", "C项", "D项", ""),
                new AnswerKey.Single(correctOption));
    }

    private static Question judge(int position, int correctOption) {
        return new Question(position, position + 1, "第一章", QuestionType.JUDGE,
                "题 " + position, List.of("对", "错", "", "", ""),
                new AnswerKey.Single(correctOption));
    }

    private static Question multiple(int position, List<Integer> correctOptions) {
        return new Question(position, position + 1, "第一章", QuestionType.MULTIPLE,
                "题 " + position, List.of("A项", "B项", "C项", "D项", "E项"),
                new AnswerKey.Multiple(correctOptions));
    }

    private static Question fill(int position, String... accepted) {
        return new Question(position, position + 1, "第一章", QuestionType.FILL_BLANK,
                "题 " + position, List.of("", "", "", "", ""),
                new AnswerKey.FillBlank(List.of(accepted)));
    }

    private static final class CapturingProgressStore implements ProgressStore {
        int saves;

        @Override
        public UserProgress loadOrCreate(int subjectId) {
            throw new UnsupportedOperationException("导航会话不需要 loadOrCreate");
        }

        @Override
        public void save(UserProgress progress) {
            saves++;
        }

        @Override
        public void clear(int subjectId) {
            throw new UnsupportedOperationException("导航会话不需要 clear");
        }
    }
}
