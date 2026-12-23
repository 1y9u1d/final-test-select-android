package com.example.quiz.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 一个科目的学习进度。
 *
 * 重要兼容约定：
 * - done 保存题目在科目表中的 0 基位置；
 * - wrong 保存题目在科目表中的 1 基位置；
 * - 两个集合相互独立，因此同一道题可能同时出现在 done 和 wrong 中。
 */
public final class UserProgress {
    private final int subjectId;
    private final LinkedHashSet<Integer> done = new LinkedHashSet<>();
    private final LinkedHashSet<Integer> wrong = new LinkedHashSet<>();

    public UserProgress(int subjectId, List<Integer> done, List<Integer> wrong) {
        if (subjectId <= 0) {
            throw new IllegalArgumentException("科目 ID 必须为正数");
        }
        this.subjectId = subjectId;
        if (done != null) {
            for (Integer value : done) {
                if (value == null) {
                    throw new IllegalArgumentException("done 不能包含空值");
                }
                this.done.add(value);
            }
        }
        if (wrong != null) {
            for (Integer value : wrong) {
                if (value == null) {
                    throw new IllegalArgumentException("wrong 不能包含空值");
                }
                this.wrong.add(value);
            }
        }
    }

    public int subjectId() {
        return subjectId;
    }

    public List<Integer> done() {
        return List.copyOf(done);
    }

    public List<Integer> wrong() {
        return List.copyOf(wrong);
    }

    public Set<Integer> doneSet() {
        return Collections.unmodifiableSet(done);
    }

    public Set<Integer> wrongSet() {
        return Collections.unmodifiableSet(wrong);
    }

    public boolean isDone(int position) {
        return done.contains(position);
    }

    /**
     * 对应原 save(1, index)：先把该位置的 1 基错题记录移除，
     * 再在不重复的前提下把 0 基位置加入 done。
     */
    public void markCorrect(int position) {
        checkPosition(position);
        wrong.remove(position + 1);
        done.add(position);
    }

    /**
     * 对应原 save(0, index)：只添加 1 基错题位置，不影响 done。
     */
    public void markWrong(int position) {
        checkPosition(position);
        wrong.add(position + 1);
    }

    public void clear() {
        done.clear();
        wrong.clear();
    }

    public List<Integer> doneForSerialization() {
        return new ArrayList<>(done);
    }

    public List<Integer> wrongForSerialization() {
        return new ArrayList<>(wrong);
    }

    private static void checkPosition(int position) {
        if (position < 0) {
            throw new IllegalArgumentException("题目位置不能为负数");
        }
    }
}
