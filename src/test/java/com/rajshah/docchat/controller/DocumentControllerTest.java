package com.rajshah.docchat.controller;

import com.rajshah.docchat.dto.DocumentSummary;
import com.rajshah.docchat.entity.Document;
import com.rajshah.docchat.service.DocumentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(DocumentController.class)
class DocumentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private DocumentService documentService;

    @Test
    void listDocuments_returnsSummaries() throws Exception {
        when(documentService.getAllDocuments()).thenReturn(List.of(
                new DocumentSummary(1L, "guide.pdf", LocalDateTime.of(2026, 1, 1, 12, 0), 4L)
        ));

        mockMvc.perform(get("/api/documents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].fileName").value("guide.pdf"))
                .andExpect(jsonPath("$[0].chunkCount").value(4));
    }

    @Test
    void upload_rejectsNonPdfFile() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "notes.txt", "text/plain", "abc".getBytes());

        mockMvc.perform(multipart("/api/documents/upload").file(file))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Only PDF files are supported."));
    }

    @Test
    void upload_returnsSavedDocument() throws Exception {
        Document doc = new Document();
        doc.setId(7L);
        doc.setFileName("sample.pdf");
        when(documentService.uploadAndProcess(any())).thenReturn(doc);

        MockMultipartFile file = new MockMultipartFile("file", "sample.pdf", "application/pdf", "%PDF-1.4".getBytes());

        mockMvc.perform(multipart("/api/documents/upload").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.fileName").value("sample.pdf"));
    }
}
