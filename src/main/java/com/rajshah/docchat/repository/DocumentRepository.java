package com.rajshah.docchat.repository;

import com.rajshah.docchat.dto.DocumentSummary;
import com.rajshah.docchat.entity.Document;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DocumentRepository extends JpaRepository<Document, Long> {

    @Query("""
            SELECT new com.rajshah.docchat.dto.DocumentSummary(
                d.id, d.fileName, d.uploadedAt, COUNT(c)
            )
            FROM Document d
            LEFT JOIN d.chunks c
            GROUP BY d.id, d.fileName, d.uploadedAt
            ORDER BY d.uploadedAt DESC
            """)
    List<DocumentSummary> findAllSummaries();
}