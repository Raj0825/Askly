package com.rajshah.docchat.controller;

import com.rajshah.docchat.entity.Chunk;
import com.rajshah.docchat.service.GeminiService;
import com.rajshah.docchat.service.RetrievalService;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class QuestionControllerTest {

    private MockMvc buildMockMvc(RetrievalService retrievalService, GeminiService geminiService) {
        return MockMvcBuilders.standaloneSetup(new QuestionController(retrievalService, geminiService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void ask_validatesMissingQuestion() throws Exception {
        MockMvc mockMvc = buildMockMvc(
                new RetrievalService(null, null),
                new GeminiService("k", "http://localhost/e", "http://localhost/g")
        );

        mockMvc.perform(post("/api/documents/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"documentId\":1,\"question\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("question cannot be empty."));
    }

    @Test
    void ask_returnsAnswerWithCitations() throws Exception {
        RetrievalService stubRetrieval = new RetrievalService(null, null) {
            @Override
            public List<Chunk> findTopKRelevantChunks(Long documentId, String question, int k) {
                Chunk chunk = new Chunk();
                chunk.setContent("Spring Boot 3.2");
                chunk.setPageNumber(2);
                return List.of(chunk);
            }
        };

        GeminiService stubGemini = new GeminiService("k", "http://localhost/e", "http://localhost/g") {
            @Override
            public String generateAnswer(String question, List<String> contextChunks) {
                return "It uses Spring Boot 3.2.";
            }
        };

        buildMockMvc(stubRetrieval, stubGemini)
                .perform(post("/api/documents/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"documentId\":1,\"question\":\"Which framework?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("It uses Spring Boot 3.2."))
                .andExpect(jsonPath("$.sourceChunks[0].pageNumber").value(2))
                .andExpect(jsonPath("$.sourceChunks[0].content").value("Spring Boot 3.2"));
    }
}
