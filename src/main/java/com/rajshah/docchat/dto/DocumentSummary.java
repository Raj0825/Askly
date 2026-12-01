package com.rajshah.docchat.dto;

import java.time.LocalDateTime;

public record DocumentSummary(long id, String fileName, LocalDateTime uploadedAt, long chunkCount) {
}
