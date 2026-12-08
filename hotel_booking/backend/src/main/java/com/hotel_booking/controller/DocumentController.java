package com.hotel_booking.controller;

import com.hotel_booking.dto.ApiResponse;
import com.hotel_booking.dto.document.DocumentMetadataDto;
import com.hotel_booking.security.admin.AdminDetails;
import com.hotel_booking.service.IDocumentService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@RestController()
@RequestMapping("/admin/documents")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')") // 整个类都需要 ADMIN 权限
public class DocumentController {

    private final IDocumentService documentService;

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<DocumentMetadataDto>> uploadDocument(
            @AuthenticationPrincipal AdminDetails adminDetails,
            @RequestParam("file") MultipartFile file
    ) {
//        process the files
        DocumentMetadataDto documentResponseDto = this.documentService.uploadAndProcess(file, adminDetails.getId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.<DocumentMetadataDto>builder()
                        .success(true)
                        .data(documentResponseDto)
                        .timestamp(LocalDateTime.now())
                        .message("Documents uploaded and indexed successfully")
                        .build());
    }

    //    list all uploaded documents
    @GetMapping("/list_all")
    public ResponseEntity<ApiResponse<List<DocumentMetadataDto>>> getAllDocuments() {

        java.util.List<DocumentMetadataDto> documents = documentService.getAllDocuments();
        return ResponseEntity.ok(
                ApiResponse.<List<DocumentMetadataDto>>
                                builder()
                        .message("All documents is here")
                        .success(true)
                        .timestamp(LocalDateTime.now())
                        .data(documents)
                        .build()
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<DocumentMetadataDto>> getDocumentById(@PathVariable UUID id) {
        DocumentMetadataDto document = documentService.getDocumentById(id);
        return ResponseEntity.ok(
                ApiResponse.<DocumentMetadataDto>
                                builder()
                        .message("Single document is here")
                        .success(true)
                        .timestamp(LocalDateTime.now())
                        .data(document)
                        .build()
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteDocument(@AuthenticationPrincipal AdminDetails adminDetails, @PathVariable UUID id) {
        documentService.deleteDocument(id, adminDetails.getId());
        return ResponseEntity.ok(
                ApiResponse.<Void>
                                builder()
                        .message("Document deleted successfully")
                        .success(true)
                        .timestamp(LocalDateTime.now())
                        .data(null)
                        .build()
        );
    }
}