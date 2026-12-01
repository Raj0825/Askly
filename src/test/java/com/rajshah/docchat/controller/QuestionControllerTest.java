package com.rajshah.docchat.controller;

import com.rajshah.docchat.entity.Chunk;
import com.rajshah.docchat.service.GeminiService;
import com.rajshah.docchat.service.RetrievalService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(QuestionController.class)
class QuestionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private RetrievalService retrievalService;

    @MockBean
    private GeminiService geminiService;

    @Test
    void ask_validatesMissingQuestion() throws Exception {
        mockMvc.perform(post("/api/documents/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"documentId\":1,\"question\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("question cannot be empty."));
    }

    @Test
    void ask_returnsAnswerWithCitations() throws Exception {
        Chunk chunk = new Chunk();
        chunk.setContent("Spring Boot 3.2");
        chunk.setPageNumber(2);

        when(retrievalService.findTopKRelevantChunks(1L, "Which framework?", 3))
                .thenReturn(List.of(chunk));
        when(geminiService.generateAnswer("Which framework?", List.of("Spring Boot 3.2")))
                .thenReturn("It uses Spring Boot 3.2.");

        mockMvc.perform(post("/api/documents/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"documentId\":1,\"question\":\"Which framework?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("It uses Spring Boot 3.2."))
                .andExpect(jsonPath("$.sourceChunks[0].pageNumber").value(2))
                .andExpect(jsonPath("$.sourceChunks[0].content").value("Spring Boot 3.2"));
    }
}
