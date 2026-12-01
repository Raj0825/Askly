package com.rajshah.docchat.controller;

import com.rajshah.docchat.dto.DocumentSummary;
import com.rajshah.docchat.entity.Document;
import com.rajshah.docchat.service.DocumentService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class DocumentControllerTest {

    private MockMvc buildMockMvc(DocumentService stubService) {
        return MockMvcBuilders.standaloneSetup(new DocumentController(stubService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listDocuments_returnsSummaries() throws Exception {
        DocumentService stub = new DocumentService() {
            @Override
            public List<DocumentSummary> getAllDocuments() {
                return List.of(new DocumentSummary(1L, "guide.pdf", LocalDateTime.of(2026, 1, 1, 12, 0), 4L));
            }
        };

        buildMockMvc(stub).perform(get("/api/documents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].fileName").value("guide.pdf"))
                .andExpect(jsonPath("$[0].chunkCount").value(4));
    }

    @Test
    void upload_rejectsNonPdfFile() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "notes.txt", "text/plain", "abc".getBytes());

        buildMockMvc(new DocumentService()).perform(multipart("/api/documents/upload").file(file))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Only PDF files are supported."));
    }

    @Test
    void upload_returnsSavedDocument() throws Exception {
        DocumentService stub = new DocumentService() {
            @Override
            public Document uploadAndProcess(MultipartFile file) {
                Document doc = new Document();
                doc.setId(7L);
                doc.setFileName("sample.pdf");
                return doc;
            }
        };

        MockMultipartFile file = new MockMultipartFile("file", "sample.pdf", "application/pdf", "%PDF-1.4".getBytes());

        buildMockMvc(stub).perform(multipart("/api/documents/upload").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.fileName").value("sample.pdf"));
    }
}
