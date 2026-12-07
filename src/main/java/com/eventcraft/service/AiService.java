package com.eventcraft.service;

import com.eventcraft.config.AiProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class AiService implements TextGenerator {

    private static final Logger log = LoggerFactory.getLogger(AiService.class);
    private final String apiKey;
    private String model;
    private final ObjectMapper mapper;
    private final RestClient client;
    private final int maxResponseBytes;
    private final int maxPromptCharacters;
    private final int maxRetries;
    private final Duration retryBackoff;
    private AiStatus status;
    private String statusReason;
    private boolean modelFallbackTried;

    @Autowired
    public AiService(AiProperties properties, ObjectMapper mapper) {
        this(properties, mapper, createClient(properties));
    }

    AiService(AiProperties properties, ObjectMapper mapper, RestClient client) {
        this.apiKey = cleanKey(properties.getApiKey());
        this.model = properties.getModel();
        this.mapper = mapper;
        this.client = client;
        this.maxResponseBytes = properties.getMaxResponseBytes();
        this.maxPromptCharacters = properties.getMaxPromptCharacters();
        this.maxRetries = properties.getMaxRetries();
        this.retryBackoff = properties.getRetryBackoff();
        this.status = validateKey();
        this.statusReason = statusReason(status);
    }

    private static String cleanKey(String value) {
        if (value == null) return "";
        String cleaned = value.strip()
                .replace("\uFEFF", "")
                .replace("\r", "")
                .replace("\n", "")
                .replace("\"", "")
                .replace("'", "");
        return cleaned.strip();
    }

    private AiStatus validateKey() {
        if (apiKey.isEmpty()) {
            statusReason = "GEMINI_API_KEY kosong";
            return AiStatus.TIDAK_ADA_KEY;
        }
        if (apiKey.length() < 20) {
            statusReason = "GEMINI_API_KEY terlalu pendek";
            return AiStatus.TIDAK_ADA_KEY;
        }
        if (apiKey.indexOf(' ') >= 0 || apiKey.indexOf('\t') >= 0) {
            statusReason = "GEMINI_API_KEY mengandung spasi atau tab";
            return AiStatus.TIDAK_ADA_KEY;
        }
        statusReason = "Key terdeteksi; belum diuji koneksi";
        return AiStatus.AKTIF;
    }

    private static String statusReason(AiStatus value) {
        return switch (value) {
            case TIDAK_ADA_KEY -> "GEMINI_API_KEY kosong atau tidak valid";
            case AKTIF -> "Key terdeteksi; koneksi tersedia bila server dapat menghubungi Gemini";
            default -> value.getLabel();
        };
    }

    private static RestClient createClient(AiProperties properties) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(properties.getConnectTimeout())
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.getReadTimeout());
        return RestClient.builder().requestFactory(requestFactory).build();
    }

    @Override
    public boolean isEnabled() {
        return status == AiStatus.AKTIF;
    }

    @Override public AiStatus getStatus() { return status; }
    @Override public String getStatusReason() { return statusReason; }
    @Override public String getModel() { return model; }
    @Override public boolean hasKey() { return !apiKey.isEmpty(); }
    @Override public int getKeyLength() { return apiKey.length(); }

    public String testConnection() {
        Optional<String> result = generate("Berbalas singkat dalam Bahasa Indonesia.", "Balas dengan satu kata: terkoneksi", false);
        if (result.isPresent()) return result.get();
        throw new AiTestException(status, statusReason);
    }

    public List<String> listModelsSupportingGenerateContent() {
        if (!isEnabled()) return List.of();
        try {
            String response = client.get()
                    .uri("https://generativelanguage.googleapis.com/v1beta/models")
                    .header("x-goog-api-key", apiKey)
                    .exchange((request, httpResponse) -> {
                        if (!httpResponse.getStatusCode().is2xxSuccessful()) {
                            throw new AiHttpFailure(httpResponse.getStatusCode().value(),
                                    httpResponse.getStatusCode().value() == 429
                                            || httpResponse.getStatusCode().is5xxServerError(),
                                    shortError(new String(httpResponse.getBody().readNBytes(4097), StandardCharsets.UTF_8)));
                        }
                        byte[] bytes = httpResponse.getBody().readNBytes(maxResponseBytes + 1);
                        return new String(bytes, StandardCharsets.UTF_8);
                    });
            JsonNode root = mapper.readTree(response);
            List<String> result = new java.util.ArrayList<>();
            for (JsonNode modelNode : root.path("models")) {
                JsonNode methods = modelNode.path("supportedGenerationMethods");
                boolean supportsGenerate = false;
                if (methods.isArray()) {
                    for (JsonNode method : methods) {
                        if ("generateContent".equals(method.asText())) supportsGenerate = true;
                    }
                }
                if (supportsGenerate) {
                    String name = modelNode.path("name").asText("");
                    if (name.startsWith("models/")) name = name.substring("models/".length());
                    if (!name.isBlank()) result.add(name);
                }
            }
            return result;
        } catch (AiHttpFailure failure) {
            setHttpStatus(failure.status);
            statusReason = "HTTP " + failure.status + ": " + failure.reason;
            log.warn("Tidak dapat membaca daftar model Gemini: status={}, modelSaatIni={}",
                    failure.status, model);
            return List.of();
        } catch (RestClientException | IOException | IllegalArgumentException exception) {
            status = AiStatus.GANGGUAN_JARINGAN;
            statusReason = "Tidak dapat mengambil daftar model Gemini";
            log.warn("Tidak dapat membaca daftar model Gemini ({})", exception.getClass().getSimpleName());
            return List.of();
        }
    }

    public static final class AiTestException extends RuntimeException {
        private final AiStatus status;
        AiTestException(AiStatus status, String reason) {
            super(reason);
            this.status = status;
        }
        public AiStatus getStatus() { return status; }
    }

    public Optional<String> generate(String prompt, boolean json) {
        return generate("", prompt, json);
    }

    @Override
    public Optional<String> generate(String systemInstruction, String prompt, boolean json) {
        if (!isEnabled()) {
            log.warn("Gemini tidak aktif: {}; memakai generator bawaan.", statusReason);
            return Optional.empty();
        }
        if (prompt == null || prompt.length() > maxPromptCharacters) {
            log.warn("Prompt AI melewati batas ukuran, memakai generator bawaan.");
            return Optional.empty();
        }
        Map<String, Object> body = requestBody(systemInstruction, prompt, json);
        for (int attempt = 0; ; attempt++) {
            try {
                String response = request(body);
                if (response == null || response.isBlank()) {
                    log.warn("Gemini mengembalikan respons kosong, memakai generator bawaan.");
                    return Optional.empty();
                }
                JsonNode root = mapper.readTree(response);
                Optional<String> text = extractText(root);
                if (text.isEmpty()) {
                    status = AiStatus.RESPONS_TIDAK_VALID;
                    statusReason = blockedReason(root);
                    log.warn("Gemini respons tidak valid pada model {}: {}; memakai generator bawaan.", model, statusReason);
                    return Optional.empty();
                }
                status = AiStatus.AKTIF;
                statusReason = "Gemini berhasil memberikan respons";
                return text;
            } catch (AiHttpFailure failure) {
                if (failure.status == 404 && !modelFallbackTried
                        && !"gemini-3.5-flash".equals(model)) {
                    modelFallbackTried = true;
                    model = "gemini-3.5-flash";
                    log.warn("Model Gemini tidak ditemukan (HTTP 404); mencoba model fallback {}.", model);
                    continue;
                }
                if (!failure.retryable || attempt >= maxRetries) {
                    setHttpStatus(failure.status);
                    statusReason = "HTTP " + failure.status + ": " + failure.reason;
                    log.warn("Panggilan Gemini gagal: status={}, model={}, alasan={}; memakai generator bawaan.",
                            failure.status, model, failure.reason);
                    return Optional.empty();
                }
                if (!pause(attempt)) return Optional.empty();
            } catch (RestClientException exception) {
                status = AiStatus.GANGGUAN_JARINGAN;
                Throwable cause = rootCause(exception);
                statusReason = networkFailureReason(cause);
                log.warn("Koneksi Gemini gagal: model={}, jenis={}; memakai generator bawaan.",
                        model, cause.getClass().getSimpleName());
                return Optional.empty();
            } catch (IOException exception) {
                status = AiStatus.RESPONS_TIDAK_VALID;
                statusReason = "Respons Gemini bukan JSON yang dapat dibaca";
                log.warn("Respons Gemini tidak dapat dibaca: model={}, jenis={}; memakai generator bawaan.",
                        model, exception.getClass().getSimpleName());
                return Optional.empty();
            } catch (IllegalArgumentException exception) {
                status = AiStatus.RESPONS_TIDAK_VALID;
                statusReason = "Konfigurasi atau respons Gemini tidak valid";
                log.warn("Konfigurasi/respons Gemini tidak valid: model={}, jenis={}; memakai generator bawaan.",
                        model, exception.getClass().getSimpleName());
                return Optional.empty();
            }
        }
    }

    static Throwable rootCause(Throwable exception) {
        Throwable cause = exception;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        return cause;
    }

    static String networkFailureReason(Throwable cause) {
        if (cause instanceof java.net.UnknownHostException) {
            return "DNS tidak dapat menemukan server Gemini";
        }
        if (cause instanceof java.net.http.HttpTimeoutException
                || cause instanceof java.net.SocketTimeoutException
                || cause.getClass().getSimpleName().contains("Timeout")) {
            return "Koneksi Gemini timeout";
        }
        if (cause instanceof javax.net.ssl.SSLException) {
            return "Koneksi HTTPS Gemini gagal";
        }
        if (cause instanceof java.net.ConnectException) {
            return "Koneksi ke server Gemini ditolak";
        }
        return "Jaringan gagal menghubungi Gemini (" + cause.getClass().getSimpleName() + ")";
    }

    private void setHttpStatus(int httpStatus) {
        status = switch (httpStatus) {
            case 401, 403 -> AiStatus.KEY_DITOLAK;
            case 404 -> AiStatus.MODEL_TIDAK_DITEMUKAN;
            case 429 -> AiStatus.KUOTA_HABIS;
            case 400 -> AiStatus.RESPONS_TIDAK_VALID;
            default -> httpStatus >= 500 ? AiStatus.GANGGUAN_JARINGAN : AiStatus.RESPONS_TIDAK_VALID;
        };
        statusReason = "HTTP " + httpStatus + " dari Gemini";
    }

    private static String blockedReason(JsonNode root) {
        JsonNode block = root.path("promptFeedback").path("blockReason");
        if (block.isTextual()) return "Prompt diblokir: " + block.asText();
        for (JsonNode candidate : root.path("candidates")) {
            JsonNode finish = candidate.path("finishReason");
            if (finish.isTextual() && !"STOP".equals(finish.asText())) {
                return "Respons dihentikan: " + finish.asText();
            }
        }
        return "Respons Gemini tidak berisi teks yang dapat digunakan";
    }

    private Map<String, Object> requestBody(String systemInstruction, String prompt, boolean json) {
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))));
        body.put("generationConfig", json
                ? Map.of("responseMimeType", "application/json", "maxOutputTokens", 4096)
                : Map.of("maxOutputTokens", 4096));
        if (systemInstruction != null && !systemInstruction.isBlank()) {
            body.put("systemInstruction", Map.of("parts", List.of(Map.of("text", systemInstruction))));
        }
        return body;
    }

    private String request(Map<String, Object> body) {
        return client.post()
                .uri("https://generativelanguage.googleapis.com/v1beta/models/{m}:generateContent", model)
                .header("x-goog-api-key", apiKey.trim())
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange((request, response) -> {
                    int status = response.getStatusCode().value();
                    if (!response.getStatusCode().is2xxSuccessful()) {
                        byte[] errorBytes = response.getBody().readNBytes(4097);
                        String errorBody = new String(errorBytes, StandardCharsets.UTF_8);
                        throw new AiHttpFailure(status, status == 429 || status >= 500, shortError(errorBody));
                    }
                    byte[] bytes = response.getBody().readNBytes(maxResponseBytes + 1);
                    if (bytes.length > maxResponseBytes) throw new AiHttpFailure(status, false, "Respons melebihi batas ukuran");
                    return new String(bytes, StandardCharsets.UTF_8);
                });
    }

    private boolean pause(int attempt) {
        long multiplier = 1L << Math.min(attempt, 2);
        try {
            Thread.sleep(Math.min(retryBackoff.toMillis() * multiplier, 2_000));
            return true;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            log.warn("Jeda retry Gemini terinterupsi; memakai generator bawaan.");
            return false;
        }
    }

    private static final class AiHttpFailure extends RuntimeException {
        private final int status;
        private final boolean retryable;
        private final String reason;

        private AiHttpFailure(int status, boolean retryable, String reason) {
            this.status = status;
            this.retryable = retryable;
            this.reason = reason;
        }
    }

    private static String shortError(String body) {
        if (body == null) return "Respons error tidak tersedia";
        String text = body.strip().replaceAll("\\s+", " ");
        if (text.isBlank()) return "Respons error kosong";
        if (text.length() > 160) text = text.substring(0, 160);
        return text;
    }

    static Optional<String> extractText(JsonNode response) {
        JsonNode parts = response.path("candidates").path(0).path("content").path("parts");
        if (!parts.isArray()) return Optional.empty();

        StringBuilder text = new StringBuilder();
        for (JsonNode part : parts) {
            if (part.path("thought").asBoolean(false)) continue;
            JsonNode value = part.path("text");
            if (value.isTextual()) text.append(value.asText());
        }
        return text.isEmpty() ? Optional.empty() : Optional.of(text.toString());
    }
}
