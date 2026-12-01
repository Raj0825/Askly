package com.rajshah.docchat.service;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class ChunkingServiceTest {

    private final ChunkingService chunkingService = new ChunkingService();

    @Test
    void splitIntoChunks_handlesBlankAndLeadingWhitespace() {
        assertTrue(chunkingService.splitIntoChunks(null).isEmpty());
        assertTrue(chunkingService.splitIntoChunks("   \n\t  ").isEmpty());

        List<String> chunks = chunkingService.splitIntoChunks("   hello   world  ");
        assertEquals(List.of("hello world"), chunks);
    }

    @Test
    void splitIntoChunks_appliesOverlapAcrossMultipleChunks() {
        String text = IntStream.range(0, 250)
                .mapToObj(i -> "w" + i)
                .collect(Collectors.joining(" "));

        List<String> chunks = chunkingService.splitIntoChunks(text);
        assertEquals(2, chunks.size());

        String[] firstWords = chunks.get(0).split("\\s+");
        String[] secondWords = chunks.get(1).split("\\s+");
        assertEquals(200, firstWords.length);
        assertEquals(80, secondWords.length); // 250 - (200 - 30) = 80
        assertEquals("w170", secondWords[0]);
    }

    @Test
    void extractAndChunkByPage_extractsTextWithOneBasedPageNumbers() throws IOException {
        byte[] pdfBytes;
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page1 = new PDPage();
            doc.addPage(page1);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page1)) {
                cs.beginText();
                cs.setFont(PDType1Font.HELVETICA, 12);
                cs.newLineAtOffset(50, 700);
                cs.showText("First page content");
                cs.endText();
            }

            doc.addPage(new PDPage()); // blank page should be skipped

            PDPage page3 = new PDPage();
            doc.addPage(page3);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page3)) {
                cs.beginText();
                cs.setFont(PDType1Font.HELVETICA, 12);
                cs.newLineAtOffset(50, 700);
                cs.showText("Third page content");
                cs.endText();
            }

            doc.save(out);
            pdfBytes = out.toByteArray();
        }

        MockMultipartFile file = new MockMultipartFile("file", "sample.pdf", "application/pdf", pdfBytes);
        List<ChunkingService.PageChunk> chunks = chunkingService.extractAndChunkByPage(file);

        assertEquals(2, chunks.size());
        assertEquals(1, chunks.get(0).pageNumber);
        assertTrue(chunks.get(0).content.contains("First page content"));
        assertEquals(3, chunks.get(1).pageNumber);
        assertTrue(chunks.get(1).content.contains("Third page content"));
    }
}
