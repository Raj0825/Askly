package com.rajshah.docchat.service;

import com.rajshah.docchat.entity.Chunk;
import com.rajshah.docchat.repository.ChunkRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RetrievalServiceTest {

    @Mock
    private ChunkRepository chunkRepository;

    @Spy
    private GeminiService geminiService = new GeminiService(null, "test-key", "http://localhost/embed", "http://localhost/gen");

    @InjectMocks
    private RetrievalService retrievalService;

    @Test
    void cosineSimilarity_handlesEdgeCasesAndMismatchedLengths() {
        assertEquals(0.0, retrievalService.cosineSimilarity(null, new float[]{1f}));
        assertEquals(0.0, retrievalService.cosineSimilarity(new float[]{1f, 2f}, new float[]{1f}));
        assertEquals(0.0, retrievalService.cosineSimilarity(new float[]{0f, 0f}, new float[]{1f, 0f}));
        assertEquals(1.0, retrievalService.cosineSimilarity(new float[]{3f, 4f}, new float[]{6f, 8f}), 1e-6);
    }

    @Test
    void findTopKRelevantChunks_ranksBySimilarityAndParsesOncePerChunk() {
        Chunk c1 = new Chunk();
        c1.setContent("low");
        c1.setEmbeddingJson("[0.0,1.0]");

        Chunk c2 = new Chunk();
        c2.setContent("high");
        c2.setEmbeddingJson("[1.0,0.0]");

        Chunk c3 = new Chunk();
        c3.setContent("medium");
        c3.setEmbeddingJson("[0.7,0.7]");

        Chunk cBlank = new Chunk();
        cBlank.setContent("blank");
        cBlank.setEmbeddingJson(" ");

        when(chunkRepository.findByDocumentId(1L)).thenReturn(List.of(c1, c2, c3, cBlank));
        doReturn(new float[]{1.0f, 0.0f}).when(geminiService).getEmbedding("query");

        List<Chunk> top = retrievalService.findTopKRelevantChunks(1L, "query", 2);

        assertEquals(2, top.size());
        assertEquals("high", top.get(0).getContent());
        assertEquals("medium", top.get(1).getContent());
        verify(geminiService, times(3)).jsonToEmbedding(anyString());
    }

    @Test
    void findTopKRelevantChunks_skipsEmbeddingCallWhenNoChunksExist() {
        when(chunkRepository.findByDocumentId(99L)).thenReturn(List.of());

        List<Chunk> result = retrievalService.findTopKRelevantChunks(99L, "query", 3);

        assertTrue(result.isEmpty());
        verify(geminiService, never()).getEmbedding(anyString());
    }
}
