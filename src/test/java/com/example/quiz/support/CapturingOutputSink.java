package com.example.quiz.support;

import com.example.quiz.interaction.OutputEvent;
import com.example.quiz.interaction.OutputSink;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * JUnit 用输出捕获器，直接保存结构化事件。
 */
public final class CapturingOutputSink implements OutputSink {
    private final List<OutputEvent> events = new ArrayList<>();

    @Override
    public void emit(OutputEvent event) {
        events.add(event);
    }

    public List<OutputEvent> events() {
        return List.copyOf(events);
    }

    public <T extends OutputEvent> List<T> eventsOfType(Class<T> type) {
        return events.stream()
                .filter(type::isInstance)
                .map(type::cast)
                .toList();
    }

    public List<String> prompts() {
        return eventsOfType(OutputEvent.Prompt.class).stream()
                .map(OutputEvent.Prompt::text)
                .toList();
    }

    public List<String> messages() {
        return eventsOfType(OutputEvent.Message.class).stream()
                .map(OutputEvent.Message::text)
                .collect(Collectors.toList());
    }

    public boolean hasMessageContaining(String fragment) {
        return messages().stream().anyMatch(message -> message.contains(fragment));
    }
}
