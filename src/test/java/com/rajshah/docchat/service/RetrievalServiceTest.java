package com.rajshah.docchat.service;

import com.rajshah.docchat.entity.Chunk;
import com.rajshah.docchat.repository.ChunkRepository;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RetrievalServiceTest {

    private ChunkRepository stubChunkRepository(List<Chunk> chunks) {
        return (ChunkRepository) Proxy.newProxyInstance(
                ChunkRepository.class.getClassLoader(),
                new Class<?>[]{ChunkRepository.class},
                (proxy, method, args) -> {
                    if ("findByDocumentId".equals(method.getName())) {
                        return chunks;
                    }
                    throw new UnsupportedOperationException("Unexpected call: " + method.getName());
                }
        );
    }

    @Test
    void cosineSimilarity_handlesEdgeCasesAndMismatchedLengths() {
        GeminiService gemini = new GeminiService(null, "test-key", "http://localhost/embed", "http://localhost/gen");
        RetrievalService retrievalService = new RetrievalService(stubChunkRepository(List.of()), gemini);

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

        AtomicInteger parseCount = new AtomicInteger();
        GeminiService stubGemini = new GeminiService(null, "test-key", "http://localhost/embed", "http://localhost/gen") {
            @Override
            public float[] getEmbedding(String text) {
                return new float[]{1.0f, 0.0f};
            }

            @Override
            public float[] jsonToEmbedding(String json) {
                parseCount.incrementAndGet();
                return super.jsonToEmbedding(json);
            }
        };

        RetrievalService retrievalService = new RetrievalService(stubChunkRepository(List.of(c1, c2, c3, cBlank)), stubGemini);
        List<Chunk> top = retrievalService.findTopKRelevantChunks(1L, "query", 2);

        assertEquals(2, top.size());
        assertEquals("high", top.get(0).getContent());
        assertEquals("medium", top.get(1).getContent());
        assertEquals(3, parseCount.get());
    }

    @Test
    void findTopKRelevantChunks_skipsEmbeddingCallWhenNoChunksExist() {
        AtomicInteger embedCalls = new AtomicInteger();
        GeminiService stubGemini = new GeminiService(null, "test-key", "http://localhost/embed", "http://localhost/gen") {
            @Override
            public float[] getEmbedding(String text) {
                embedCalls.incrementAndGet();
                return new float[]{1.0f};
            }
        };

        RetrievalService retrievalService = new RetrievalService(stubChunkRepository(List.of()), stubGemini);
        List<Chunk> result = retrievalService.findTopKRelevantChunks(99L, "query", 3);

        assertTrue(result.isEmpty());
        assertEquals(0, embedCalls.get());
    }
}
