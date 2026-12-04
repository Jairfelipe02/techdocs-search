package com.techdocs.document.repository;

import org.springframework.data.mongodb.repository.MongoRepository;

import com.techdocs.document.domain.DocumentEntity;

/** Acceso a la colección de documentos. */
public interface DocumentRepository extends MongoRepository<DocumentEntity, String> {
}
