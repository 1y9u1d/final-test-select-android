package com.example.quiz.support;

import com.example.quiz.interaction.InputAbortedException;
import com.example.quiz.interaction.InputKey;
import com.example.quiz.interaction.InputSource;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;

/**
 * JUnit 用脚本化输入。它按调用顺序校验下一次读的是文本还是按键，
 * 避免测试因 accidentally 调用错误的输入方法而静默通过。
 */
public final class ScriptedInputSource implements InputSource {
    private final Deque<Action> actions = new ArrayDeque<>();

    public ScriptedInputSource text(String value) {
        actions.add(new TextAction(Objects.requireNonNull(value, "value")));
        return this;
    }

    public ScriptedInputSource key(InputKey key) {
        actions.add(new KeyAction(Objects.requireNonNull(key, "key")));
        return this;
    }

    public ScriptedInputSource abort() {
        actions.add(new AbortAction());
        return this;
    }

    @Override
    public String readText() {
        Action action = next("文本");
        if (action instanceof TextAction text) {
            return text.value();
        }
        if (action instanceof AbortAction) {
            throw new InputAbortedException("脚本输入触发中断");
        }
        throw new AssertionError("期望读取文本，但脚本中的下一项是按键：" + ((KeyAction) action).key());
    }

    @Override
    public InputKey readKey() {
        Action action = next("按键");
        if (action instanceof KeyAction key) {
            return key.key();
        }
        if (action instanceof AbortAction) {
            throw new InputAbortedException("脚本输入触发中断");
        }
        throw new AssertionError("期望读取按键，但脚本中的下一项是文本：" + ((TextAction) action).value());
    }

    public void assertExhausted() {
        if (!actions.isEmpty()) {
            throw new AssertionError("脚本输入仍有未消费动作：" + actions);
        }
    }

    private Action next(String expected) {
        Action action = actions.poll();
        if (action == null) {
            throw new AssertionError("脚本输入已耗尽，但程序仍在请求" + expected + "输入");
        }
        return action;
    }

    private sealed interface Action permits TextAction, KeyAction, AbortAction {
    }

    private record TextAction(String value) implements Action {
    }

    private record KeyAction(InputKey key) implements Action {
    }

    private record AbortAction() implements Action {
    }
}
