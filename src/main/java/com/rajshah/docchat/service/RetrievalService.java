package com.rajshah.docchat.service;

import com.rajshah.docchat.entity.Chunk;
import com.rajshah.docchat.repository.ChunkRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class RetrievalService {

    private final ChunkRepository chunkRepository;
    private final GeminiService geminiService;

    @Autowired
    public RetrievalService(ChunkRepository chunkRepository, GeminiService geminiService) {
        this.chunkRepository = chunkRepository;
        this.geminiService = geminiService;
    }

    public double cosineSimilarity(float[] a, float[] b) {
        if (a == null || b == null || a.length == 0 || a.length != b.length) {
            return 0;
        }
        double dot = 0, normA = 0, normB = 0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        if (normA == 0 || normB == 0) return 0;
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    private record ScoredChunk(Chunk chunk, double similarity) {}

    public List<Chunk> findTopKRelevantChunks(Long documentId, String question, int k) {
        if (k <= 0) {
            return List.of();
        }
        List<Chunk> allChunks = chunkRepository.findByDocumentId(documentId);
        if (allChunks.isEmpty()) {
            return List.of();
        }

        float[] questionEmbedding = geminiService.getEmbedding(question);

        return allChunks.stream()
                .filter(chunk -> chunk.getEmbeddingJson() != null && !chunk.getEmbeddingJson().isBlank())
                .map(chunk -> {
                    float[] chunkEmbedding = geminiService.jsonToEmbedding(chunk.getEmbeddingJson());
                    return new ScoredChunk(chunk, cosineSimilarity(questionEmbedding, chunkEmbedding));
                })
                .sorted(Comparator.comparingDouble(ScoredChunk::similarity).reversed())
                .limit(k)
                .map(ScoredChunk::chunk)
                .collect(Collectors.toList());
    }
}