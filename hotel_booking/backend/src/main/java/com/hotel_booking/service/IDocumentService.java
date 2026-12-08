package com.hotel_booking.service;

import com.hotel_booking.dto.document.DocumentMetadataDto;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

public interface IDocumentService {
    DocumentMetadataDto uploadAndProcess(MultipartFile file, Long adminId);

    List<DocumentMetadataDto> getAllDocuments();

    void deleteDocument(UUID id, Long adminId);

    DocumentMetadataDto getDocumentById(UUID id);
}
