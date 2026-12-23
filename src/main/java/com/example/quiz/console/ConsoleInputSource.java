package com.example.quiz.console;

import com.example.quiz.interaction.InputAbortedException;
import com.example.quiz.interaction.InputKey;
import com.example.quiz.interaction.InputSource;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.Objects;

/**
 * 控制台输入实现：只使用 BufferedReader 行输入来模拟原程序的按键。
 *
 * 约定：
 * - 在任意提示下输入 ESC 并回车：中断当前会话（抛出 InputAbortedException）；
 * - F1 / F5 并回车：映射为对应功能键；
 * - A–E 或 1–5 并回车：映射为选项键；
 * - 空行或其他文本并回车：映射为 OTHER（用于“任意键继续”）。
 */
public final class ConsoleInputSource implements InputSource {
    private final BufferedReader reader;

    public ConsoleInputSource(Reader reader) {
        Objects.requireNonNull(reader, "reader");
        this.reader = reader instanceof BufferedReader buffered ? buffered : new BufferedReader(reader);
    }

    @Override
    public String readText() {
        String line;
        try {
            line = reader.readLine();
        } catch (IOException e) {
            throw new InputAbortedException("读取控制台输入失败", e);
        }
        if (line == null) {
            throw new InputAbortedException("控制台输入已结束");
        }
        if (line.strip().equalsIgnoreCase("ESC")) {
            throw new InputAbortedException("用户输入 ESC");
        }
        return line;
    }

    @Override
    public InputKey readKey() {
        String text = readText().strip();
        if (text.isEmpty()) {
            return InputKey.OTHER;
        }
        if (text.equalsIgnoreCase("F1")) {
            return InputKey.F1;
        }
        if (text.equalsIgnoreCase("F5")) {
            return InputKey.F5;
        }
        if (text.length() == 1) {
            char c = Character.toUpperCase(text.charAt(0));
            if (c >= 'A' && c <= 'E') {
                return InputKey.values()[c - 'A'];
            }
            if (c >= '1' && c <= '5') {
                return InputKey.values()[c - '1'];
            }
        }
        return InputKey.OTHER;
    }
}
