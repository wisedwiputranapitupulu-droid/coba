package com.eventcraft.model;

import java.util.Arrays;
import java.util.Optional;

public enum ChecklistCategory {
    PERLENGKAPAN("Perlengkapan"),
    KONSUMSI("Konsumsi"),
    DOKUMENTASI("Dokumentasi"),
    PERIZINAN("Perizinan"),
    PUBLIKASI("Publikasi"),
    ACARA("Acara"),
    LAINNYA("Lainnya");

    private final String label;

    ChecklistCategory(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static Optional<ChecklistCategory> fromLabel(String label) {
        return Arrays.stream(values())
                .filter(category -> category.label.equals(label))
                .findFirst();
    }
}
