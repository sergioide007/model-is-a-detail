package com.codigosintetico.llmport.llm.domain.model;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public record Scratchpad(List<String> notes) {

    public Scratchpad {
        notes = notes == null ? List.of() : List.copyOf(notes);
    }

    public static Scratchpad empty() {
        return new Scratchpad(List.of());
    }

    public Scratchpad append(String note) {
        if (note == null || note.isBlank()) {
            return this;
        }
        List<String> updated = new ArrayList<>(notes);
        updated.add(note);
        return new Scratchpad(updated);
    }

    public String asContextBlock() {
        if (notes.isEmpty()) {
            return "[SCRATCHPAD]\n(empty)";
        }
        return "[SCRATCHPAD]\n" + notes.stream()
                .map(note -> "* " + note)
                .collect(Collectors.joining("\n"));
    }
}
