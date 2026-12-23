package com.example.quiz;

import com.example.quiz.console.ConsoleInputSource;
import com.example.quiz.interaction.InputAbortedException;
import com.example.quiz.interaction.InputKey;
import org.junit.jupiter.api.Test;

import java.io.StringReader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ConsoleInputSourceTest {

    @Test
    void readsTextAndMapsTypedCommandsToSemanticKeys() {
        ConsoleInputSource source = new ConsoleInputSource(new StringReader(
                "菜单文本\nA\nb\n3\n F1 \nf5\n\nAB\n回车继续\n"));

        assertEquals("菜单文本", source.readText());
        assertEquals(InputKey.A, source.readKey());
        assertEquals(InputKey.B, source.readKey());
        assertEquals(InputKey.C, source.readKey());
        assertEquals(InputKey.F1, source.readKey());
        assertEquals(InputKey.F5, source.readKey());
        assertEquals(InputKey.OTHER, source.readKey());
        assertEquals(InputKey.OTHER, source.readKey());
        assertEquals(InputKey.OTHER, source.readKey());
    }

    @Test
    void escapeAbortsTextAndKeyInput() {
        ConsoleInputSource source = new ConsoleInputSource(new StringReader("esc\n"));
        assertThrows(InputAbortedException.class, source::readKey);
    }

    @Test
    void endOfInputIsAControlledAbort() {
        ConsoleInputSource source = new ConsoleInputSource(new StringReader(""));
        assertThrows(InputAbortedException.class, source::readText);
    }
}
