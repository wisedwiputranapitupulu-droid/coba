package com.eventcraft.service;

public enum AiStatus {
    AKTIF("AI aktif (Gemini)"),
    TIDAK_ADA_KEY("Mode bawaan"),
    KEY_DITOLAK("Key Gemini ditolak"),
    MODEL_TIDAK_DITEMUKAN("Model Gemini tidak ditemukan"),
    KUOTA_HABIS("Kuota Gemini habis"),
    GANGGUAN_JARINGAN("Gangguan jaringan/timeout Gemini"),
    RESPONS_TIDAK_VALID("Respons Gemini tidak valid");

    private final String label;

    AiStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
