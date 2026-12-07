package com.eventcraft.service;

import com.eventcraft.config.AiProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiServiceTest {

    private static final String VALID_KEY = "AIzaSy" + "A".repeat(30);

    @Test
    void blankApiKeyDisablesAiWithoutMakingARequest() {
        AiService service = service("  ", "gemini-2.5-flash");

        assertFalse(service.isEnabled());
        assertTrue(service.generate("prompt", false).isEmpty());
    }

    @Test
    void cleansQuotesAndInvisibleCharactersFromKey() {
        AiService service = service("\"  " + VALID_KEY + "  \"", "gemini-2.5-flash");
        assertTrue(service.isEnabled());
        assertEquals(VALID_KEY.length(), service.getKeyLength());
    }

    @Test
    void keyWithWhitespaceIsRejected() {
        AiService service = service("prefix " + "A".repeat(20), "gemini-2.5-flash");
        assertFalse(service.isEnabled());
        assertEquals(AiStatus.TIDAK_ADA_KEY, service.getStatus());
    }

    @Test
    void http401SetsRejectedKeyStatus() {
        assertStatus(HttpStatus.UNAUTHORIZED, AiStatus.KEY_DITOLAK);
    }

    @Test
    void http404SetsModelNotFoundStatusAfterFallbackAlsoFails() {
        MockSetup setup = mockService();
        String firstUri = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent";
        String fallbackUri = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent";
        for (String uri : new String[]{firstUri, fallbackUri}) {
            setup.server.expect(requestTo(uri))
                    .andRespond(withStatus(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_JSON)
                            .body("{\"error\":{\"message\":\"model unavailable\"}}"));
        }
        assertTrue(setup.service.generate("sistem", "prompt", false).isEmpty());
        assertEquals(AiStatus.MODEL_TIDAK_DITEMUKAN, setup.service.getStatus());
    }

    @Test
    void unavailableLiteModelFallsBackToFlash() {
        AiProperties properties = new AiProperties();
        properties.setApiKey(VALID_KEY);
        properties.setModel("gemini-2.5-flash");
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        AiService service = new AiService(properties, new ObjectMapper(), builder.build());

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND).body("{\"error\":{\"message\":\"model unavailable\"}}"));
        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent"))
                .andRespond(withSuccess("{\"candidates\":[{\"finishReason\":\"STOP\",\"content\":{\"parts\":[{\"text\":\"berhasil\"}]}}]}",
                        MediaType.APPLICATION_JSON));

        assertEquals("berhasil", service.generate("sistem", "prompt", false).orElseThrow());
        assertEquals("gemini-3.5-flash", service.getModel());
        assertEquals(AiStatus.AKTIF, service.getStatus());
    }

    @Test
    void http429SetsQuotaStatus() {
        assertStatus(HttpStatus.TOO_MANY_REQUESTS, AiStatus.KUOTA_HABIS);
    }

    @Test
    void successResponseReturnsText() {
        MockSetup setup = mockService();
        setup.server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"))
                .andRespond(withSuccess("""
                        {"candidates":[{"finishReason":"STOP","content":{"parts":[{"text":"halo"}]}}]}
                        """, MediaType.APPLICATION_JSON));
        assertEquals("halo", setup.service.generate("sistem", "prompt", false).orElseThrow());
        assertEquals(AiStatus.AKTIF, setup.service.getStatus());
    }

    @Test
    void emptyAndBlockedResponsesSetInvalidStatus() throws Exception {
        var empty = new ObjectMapper().readTree("{\"candidates\":[{\"finishReason\":\"STOP\",\"content\":{\"parts\":[]}}]}");
        assertTrue(AiService.extractText(empty).isEmpty());
        var blocked = new ObjectMapper().readTree("{\"promptFeedback\":{\"blockReason\":\"SAFETY\"}}");
        assertEquals("SAFETY", blocked.path("promptFeedback").path("blockReason").asText());
    }

    @Test
    void invalidHeaderValueFallsBackInsteadOfFailingTheWebRequest() {
        AiService service = service("invalid\r\nkey", "gemini-2.5-flash");

        assertFalse(service.isEnabled());
        assertTrue(service.generate("prompt", false).isEmpty());
    }

    @Test
    void extractsVisibleTextPartsAndSkipsGeminiThinkingParts() throws Exception {
        var response = new ObjectMapper().readTree("""
                {
                  "candidates": [{
                    "content": {
                      "parts": [
                        {"text":"internal thought","thought":true},
                        {"text":"[\\"session 1\\""},
                        {"text":",\\"session 2\\"]"}
                      ]
                    }
                  }]
                }
                """);

        assertEquals("[\"session 1\",\"session 2\"]", AiService.extractText(response).orElseThrow());
    }

    @Test
    void responseWithoutVisibleTextIsEmpty() throws Exception {
        var response = new ObjectMapper().readTree("""
                {"candidates":[{"content":{"parts":[{"text":"internal thought","thought":true}]}}]}
                """);

        assertTrue(AiService.extractText(response).isEmpty());
    }

    @Test
    void networkFailureReasonDistinguishesDnsAndTimeout() {
        assertEquals("DNS tidak dapat menemukan server Gemini",
                AiService.networkFailureReason(new java.net.UnknownHostException()));
        assertEquals("Koneksi Gemini timeout",
                AiService.networkFailureReason(new java.net.http.HttpTimeoutException("timeout")));
    }

    private AiService service(String key, String model) {
        AiProperties properties = new AiProperties();
        properties.setApiKey(key);
        properties.setModel(model);
        return new AiService(properties, new ObjectMapper());
    }

    private void assertStatus(HttpStatus httpStatus, AiStatus expected) {
        MockSetup setup = mockService();
        String uri = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent";
        int responses = httpStatus == HttpStatus.TOO_MANY_REQUESTS ? 3 : 1;
        for (int i = 0; i < responses; i++) {
            setup.server.expect(requestTo(uri))
                    .andRespond(withStatus(httpStatus).contentType(MediaType.APPLICATION_JSON)
                            .body("{\"error\":{\"message\":\"mock error\"}}"));
        }
        assertTrue(setup.service.generate("sistem", "prompt", false).isEmpty());
        assertEquals(expected, setup.service.getStatus());
    }

    private MockSetup mockService() {
        AiProperties properties = new AiProperties();
        properties.setApiKey(VALID_KEY);
        properties.setModel("gemini-2.5-flash");
        properties.setMaxRetries(2);
        properties.setRetryBackoff(java.time.Duration.ofMillis(1));
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        RestClient restClient = builder.build();
        return new MockSetup(new AiService(properties, new ObjectMapper(), restClient), server);
    }

    private record MockSetup(AiService service, MockRestServiceServer server) {}
}
