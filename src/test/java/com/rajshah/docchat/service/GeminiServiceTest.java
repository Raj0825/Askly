package com.rajshah.docchat.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class GeminiServiceTest {

    private static final String EMBED_URL = "https://example.test/embed";
    private static final String GEN_URL = "https://example.test/generate";

    private MockRestServiceServer server;
    private GeminiService geminiService;

    @BeforeEach
    void setUp() {
        RestTemplate restTemplate = new RestTemplate();
        server = MockRestServiceServer.createServer(restTemplate);
        geminiService = new GeminiService(restTemplate, "secret-key", EMBED_URL, GEN_URL);
    }

    @Test
    void getEmbedding_sendsApiKeyHeaderAndParsesVector() {
        server.expect(requestTo(EMBED_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "secret-key"))
                .andRespond(withSuccess("{\"embedding\":{\"values\":[0.25,0.5]}}", MediaType.APPLICATION_JSON));

        float[] vector = geminiService.getEmbedding("hello");
        assertArrayEquals(new float[]{0.25f, 0.5f}, vector, 1e-6f);
        server.verify();
    }

    @Test
    void getEmbedding_throwsRateLimitExceptionOn429() {
        server.expect(requestTo(EMBED_URL))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        assertThrows(GeminiService.RateLimitException.class, () -> geminiService.getEmbedding("hello"));
    }

    @Test
    void generateAnswer_handlesEmptyCandidatesWithoutNpe() {
        server.expect(requestTo(GEN_URL))
                .andExpect(header("x-goog-api-key", "secret-key"))
                .andRespond(withSuccess("{\"candidates\":[]}", MediaType.APPLICATION_JSON));

        String answer = geminiService.generateAnswer("What?", List.of("ctx"));
        assertTrue(answer.contains("No answer"));
        server.verify();
    }

    @Test
    void generateAnswer_returnsFriendlyMessageOn429() {
        server.expect(requestTo(GEN_URL))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        String answer = geminiService.generateAnswer("What?", List.of("ctx"));
        assertTrue(answer.contains("rate-limited"));
    }
}
