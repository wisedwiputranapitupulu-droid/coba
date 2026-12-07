package com.eventcraft.service;

import java.util.Optional;

public interface TextGenerator {
    boolean isEnabled();
    AiStatus getStatus();
    String getStatusReason();
    String getModel();
    boolean hasKey();
    int getKeyLength();
    Optional<String> generate(String systemInstruction, String prompt, boolean json);
    default String testConnection() { throw new IllegalStateException("Tes koneksi tidak didukung"); }
}
