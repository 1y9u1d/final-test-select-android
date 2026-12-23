package com.example.quiz.core;

import com.example.quiz.domain.AnswerResult;
import com.example.quiz.domain.PracticeMode;
import com.example.quiz.domain.Question;
import com.example.quiz.domain.QuestionType;
import com.example.quiz.domain.SessionSummary;
import com.example.quiz.domain.Subject;
import com.example.quiz.domain.UserProgress;
import com.example.quiz.interaction.InputKey;
import com.example.quiz.port.ProgressStore;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * 可任意导航的刷题会话。它不驱动阻塞输入循环，而是按题号暴露当前状态和提交入口，
 * 供 Android 的答题卡跳题/左右滑动使用。
 *
 * 业务规则仍由共享类承担：组题来自 QuizSessionPlanner，判分来自 AnswerEvaluator，
 * 进度语义来自 UserProgress，逐题保存继续调用 ProgressStore.save。
 *
 * 导航只改变调用方展示的 index，不改变任何题目的结果/进度；只有显式提交答案
 * 或背题首次浏览才写入对应题的位置。
 */
public final class QuizSessionNavigator {
    private final PracticeMode mode;
    private final Subject subject;
    private final List<Question> questions;
    private final List<Integer> queue;
    private final boolean favoriteReview;
    private final UserProgress progress;
    private final ProgressStore progressStore;
    private final AnswerEvaluator evaluator = new AnswerEvaluator();
    private final Integer examFullScore;
    private final List<String> warnings;
    private final Instant start;

    private final AnswerResult[] results;
    private final String[] revealedAnswers;
    private final boolean[] revealed;

    private int score;
    private int singleJudgeWrong;
    private int multipleWrong;
    private int fillBlankWrong;
    private int answeredCount;

    public QuizSessionNavigator(
            PracticeMode mode,
            Subject subject,
            List<Question> questions,
            UserProgress progress,
            ProgressStore progressStore,
            Random random
    ) {
        this(mode, subject, questions, progress, progressStore, random, null);
    }

    /**
     * 收藏题库会话：队列来自 favorite 列（1 基题号），其它判分/进度/导航语义
     * 与普通会话相同。内部沿用 WRONG_REVIEW 的非考试结算结构，显示文案由调用方标识。
     */
    public static QuizSessionNavigator favoriteReview(
            Subject subject,
            List<Question> questions,
            UserProgress progress,
            ProgressStore progressStore,
            List<Integer> favoritePositions,
            Random random
    ) {
        if (favoritePositions == null) {
            throw new IllegalArgumentException("收藏题号列表不能为空");
        }
        return new QuizSessionNavigator(
                PracticeMode.WRONG_REVIEW, subject, questions, progress, progressStore, random,
                favoritePositions);
    }

    private QuizSessionNavigator(
            PracticeMode mode,
            Subject subject,
            List<Question> questions,
            UserProgress progress,
            ProgressStore progressStore,
            Random random,
            List<Integer> favoritePositions
    ) {
        if (progressStore == null) {
            throw new IllegalArgumentException("进度存储不能为空");
        }
        QuizSessionPlanner.validateQuestions(questions);
        if (subject == null) {
            throw new IllegalArgumentException("科目不能为空");
        }
        if (progress == null) {
            throw new IllegalArgumentException("学习进度不能为空");
        }
        QuizSessionPlanner.Plan plan = favoritePositions == null
                ? new QuizSessionPlanner().plan(mode, subject, questions, progress, random)
                : favoritePlan(questions, favoritePositions);
        this.mode = mode;
        this.subject = subject;
        this.questions = new ArrayList<>(questions);
        this.queue = plan.queue();
        this.favoriteReview = favoritePositions != null;
        this.examFullScore = plan.examFullScore();
        this.warnings = plan.warnings();
        this.progress = progress;
        this.progressStore = progressStore;
        this.start = Instant.now();
        this.results = new AnswerResult[queue.size()];
        this.revealedAnswers = new String[queue.size()];
        this.revealed = new boolean[queue.size()];
    }

    private static QuizSessionPlanner.Plan favoritePlan(
            List<Question> questions,
            List<Integer> favoritePositions
    ) {
        List<Integer> queue = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        Set<Integer> seen = new HashSet<>();
        for (Integer favoriteNumber : favoritePositions) {
            if (favoriteNumber == null) {
                warnings.add("收藏记录包含空题号，已忽略");
                continue;
            }
            int position = favoriteNumber - 1;
            if (position < 0 || position >= questions.size()) {
                warnings.add("收藏记录包含无效位置，已忽略：" + favoriteNumber);
                continue;
            }
            if (seen.add(position)) {
                queue.add(position);
            }
        }
        return new QuizSessionPlanner.Plan(queue, null, warnings);
    }

    public PracticeMode mode() {
        return mode;
    }

    public boolean isFavoriteReview() {
        return favoriteReview;
    }

    public Subject subject() {
        return subject;
    }

    public List<String> warnings() {
        return warnings;
    }

    public int size() {
        return queue.size();
    }

    /** 会话第 index 题在科目题库中的原始 0 基 position。 */
    public int positionAt(int index) {
        checkIndex(index);
        return queue.get(index);
    }

    public Question questionAt(int index) {
        checkIndex(index);
        return questions.get(queue.get(index));
    }

    public boolean isRecite() {
        return mode == PracticeMode.RECITE;
    }

    /** 未作答返回 null；已作答返回原始判分结果。 */
    public AnswerResult resultAt(int index) {
        checkIndex(index);
        return results[index];
    }

    public boolean isAnswered(int index) {
        return resultAt(index) != null;
    }

    public boolean isRevealed(int index) {
        checkIndex(index);
        return revealed[index];
    }

    /** 背题模式已首次浏览时返回可展示的正确答案；其他情况返回 null。 */
    public String revealedAnswerAt(int index) {
        checkIndex(index);
        return revealedAnswers[index];
    }

    /**
     * 进入第 index 题时由展示层调用。非背题模式不做任何事并返回 null。
     * 背题模式第一次浏览该题时写入 wrong（1 基）并立即保存，之后重复进入不再改动。
     * 返回本次应展示的正确答案文本（背题模式下始终非空）。
     */
    public String visit(int index) {
        checkIndex(index);
        if (mode != PracticeMode.RECITE) {
            return null;
        }
        if (!revealed[index]) {
            revealed[index] = true;
            progress.markWrong(queue.get(index));
            progressStore.save(progress);
            revealedAnswers[index] = evaluator.revealCorrectAnswer(questions.get(queue.get(index)));
        }
        return revealedAnswers[index];
    }

    public AnswerResult submitSingleOrJudge(int index, InputKey key) {
        ensureAnswerable(index);
        Question question = questionAt(index);
        AnswerResult result = evaluator.evaluateSingleOrJudge(question, subject, key);
        accept(index, result);
        return result;
    }

    public AnswerResult submitMultiple(int index, String rawInput) {
        ensureAnswerable(index);
        AnswerResult result = evaluator.evaluateMultiple(questionAt(index), subject, rawInput);
        accept(index, result);
        return result;
    }

    public AnswerResult submitFillBlank(int index, String rawInput) {
        ensureAnswerable(index);
        AnswerResult result = evaluator.evaluateFillBlank(questionAt(index), subject, rawInput);
        accept(index, result);
        return result;
    }

    private void accept(int index, AnswerResult result) {
        int position = queue.get(index);
        if (result.correct()) {
            score += result.scoreDelta();
            progress.markCorrect(position);
            progressStore.save(progress);
        } else {
            switch (result.category()) {
                case SINGLE_OR_JUDGE -> singleJudgeWrong++;
                case MULTIPLE -> multipleWrong++;
                case FILL_BLANK -> fillBlankWrong++;
                case NONE -> throw new IllegalStateException("错误结果缺少错误分类");
            }
            progress.markWrong(position);
            progressStore.save(progress);
        }
        results[index] = result;
        answeredCount++;
    }

    /**
     * 纠错流程：把题库答案替换为 correctedQuestion，并用 replacement 更新该题在
     * 当前会话中的结果。旧结果对分数/错误分类/进度的影响先回滚，再应用新结果；
     * 其它题结果不变。仅允许对已作答的题调用（答题正确或错误均可纠错）。
     */
    public void applyQuestionCorrection(int index, Question correctedQuestion, AnswerResult replacement) {
        checkIndex(index);
        AnswerResult previous = results[index];
        if (previous == null) {
            throw new IllegalStateException("该题尚未作答，不能纠错：" + index);
        }
        if (mode == PracticeMode.RECITE) {
            throw new IllegalStateException("背题模式不能修改答案");
        }
        if (correctedQuestion == null || replacement == null) {
            throw new IllegalArgumentException("纠错后的题目与判分结果不能为空");
        }
        int position = queue.get(index);
        if (correctedQuestion.position() != position) {
            throw new IllegalArgumentException("纠错题目的位置不一致：" + correctedQuestion.position());
        }
        if (previous.questionType() != correctedQuestion.type()
                || replacement.questionType() != correctedQuestion.type()) {
            throw new IllegalArgumentException("纠错前后的题型必须一致");
        }

        if (previous.correct()) {
            score -= previous.scoreDelta();
        } else {
            decrementWrong(previous.category());
        }

        if (replacement.correct()) {
            score += replacement.scoreDelta();
            progress.markCorrect(position);
        } else {
            incrementWrong(replacement.category());
            progress.markWrong(position);
        }
        questions.set(position, correctedQuestion);
        results[index] = replacement;
        progressStore.save(progress);
    }

    private void incrementWrong(AnswerResult.ErrorCategory category) {
        switch (category) {
            case SINGLE_OR_JUDGE -> singleJudgeWrong++;
            case MULTIPLE -> multipleWrong++;
            case FILL_BLANK -> fillBlankWrong++;
            case NONE -> throw new IllegalArgumentException("错误结果缺少错误分类");
        }
    }

    private void decrementWrong(AnswerResult.ErrorCategory category) {
        switch (category) {
            case SINGLE_OR_JUDGE -> singleJudgeWrong--;
            case MULTIPLE -> multipleWrong--;
            case FILL_BLANK -> fillBlankWrong--;
            case NONE -> throw new IllegalArgumentException("错误结果缺少错误分类");
        }
    }

    private void ensureAnswerable(int index) {
        checkIndex(index);
        if (mode == PracticeMode.RECITE) {
            throw new IllegalStateException("背题模式不能提交答案");
        }
        if (results[index] != null) {
            throw new IllegalStateException("该题已作答，不能重复提交：" + index);
        }
    }

    private void checkIndex(int index) {
        if (index < 0 || index >= queue.size()) {
            throw new IndexOutOfBoundsException("题目下标越界：" + index + "，总题数=" + queue.size());
        }
    }

    public int score() {
        return score;
    }

    public int answeredCount() {
        return answeredCount;
    }

    public int correctAnswerCount() {
        int count = 0;
        for (AnswerResult result : results) {
            if (result != null && result.correct()) count++;
        }
        return count;
    }

    public int wrongAnswerCount() {
        return answeredCount - correctAnswerCount();
    }

    /** 非背题：全部提交；背题：全部首次浏览过。空队列视为已完成。 */
    public boolean allDone() {
        if (mode == PracticeMode.RECITE) {
            for (boolean value : revealed) {
                if (!value) return false;
            }
            return true;
        }
        for (AnswerResult result : results) {
            if (result == null) return false;
        }
        return true;
    }

    /** 单题是否已经完成（作答成功/失败，或背题已浏览）。 */
    public boolean isCompleteAt(int index) {
        checkIndex(index);
        return mode == PracticeMode.RECITE ? revealed[index] : results[index] != null;
    }

    /**
     * 生成与 QuizEngine 相同结构的结算。提前离开也可调用，未作答题不计分；
     * 总题数仍为本次队列长度，考试按当前得分与全场满分判定。
     */
    public SessionSummary summary() {
        Duration elapsed = Duration.between(start, Instant.now());
        if (mode == PracticeMode.EXAM) {
            int fullScore = examFullScore == null ? 0 : examFullScore;
            boolean passed = score * 10 >= fullScore * 9;
            return new SessionSummary(
                    mode, score, singleJudgeWrong, multipleWrong, fillBlankWrong,
                    queue.size(), elapsed, fullScore, passed);
        }
        return new SessionSummary(
                mode, score, singleJudgeWrong, multipleWrong, fillBlankWrong,
                queue.size(), elapsed, null, null);
    }
}
