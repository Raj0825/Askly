package com.rajshah.docchat.service;

import com.rajshah.docchat.dto.DocumentSummary;
import com.rajshah.docchat.entity.Chunk;
import com.rajshah.docchat.entity.Document;
import com.rajshah.docchat.repository.DocumentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

@Service
public class DocumentService {

    @Autowired
    private ChunkingService chunkingService;

    @Autowired
    private GeminiService geminiService;

    @Autowired
    private DocumentRepository documentRepository;

    public Document uploadAndProcess(MultipartFile file) throws IOException {
        List<ChunkingService.PageChunk> pageChunks = chunkingService.extractAndChunkByPage(file);
        if (pageChunks.isEmpty()) {
            throw new IllegalArgumentException("No readable text found in this PDF. Scanned image-only PDFs are not supported.");
        }

        Document document = new Document();
        document.setFileName(extractSafeFileName(file.getOriginalFilename()));

        List<Chunk> chunks = new ArrayList<>(pageChunks.size());
        int chunkIndex = 0;
        for (ChunkingService.PageChunk pageChunk : pageChunks) {
            float[] embedding = geminiService.getEmbedding(pageChunk.content);
            String embeddingJson = geminiService.embeddingToJson(embedding);

            Chunk chunk = new Chunk();
            chunk.setContent(pageChunk.content);
            chunk.setChunkIndex(chunkIndex++);
            chunk.setPageNumber(pageChunk.pageNumber);
            chunk.setEmbeddingJson(embeddingJson);
            chunk.setDocument(document);
            chunks.add(chunk);
        }

        document.setChunks(chunks);
        return documentRepository.save(document);
    }

    @Transactional(readOnly = true)
    public List<DocumentSummary> getAllDocuments() {
        return documentRepository.findAllSummaries();
    }

    private String extractSafeFileName(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            return "document.pdf";
        }
        return Paths.get(originalFilename).getFileName().toString();
    }
}