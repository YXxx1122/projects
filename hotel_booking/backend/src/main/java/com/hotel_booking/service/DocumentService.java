package com.hotel_booking.service;

import com.hotel_booking.config.AppProperties;
import com.hotel_booking.dto.document.DocumentMetadataDto;
import com.hotel_booking.model.DocumentMetadata;
import com.hotel_booking.model.DocumentStatus;
import com.hotel_booking.repository.DocumentMetadataRepo;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.reader.pdf.config.PdfDocumentReaderConfig;
import org.springframework.ai.reader.tika.TikaDocumentReader;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class DocumentService implements IDocumentService {

    private final DocumentMetadataRepo documentMetadataRepo;
    private final AppProperties appProperties;
    private final VectorStore vectorStore;

    //method to upload and parse document
    @Transactional
    public DocumentMetadataDto uploadAndProcess(MultipartFile file, Long adminId) {

        String fileName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "document";
        String contentType = file.getContentType() != null ? file.getContentType() : "application/octat-stream";

        //document metadata create
        //storing the user detail with document metadata
        DocumentMetadata documentMetadata = DocumentMetadata
                .builder()
                .filename(fileName)
                .contentType(contentType)
                .status(DocumentStatus.UPLOADING)
                .fileSize(file.getSize())
                .createdAt(LocalDateTime.now())
                .build();

        documentMetadata = documentMetadataRepo.save(documentMetadata);
        List<Document> parsedDocs = null;
        int chunksCreated = 0;

        try {
            //parse the file
            parsedDocs = parse(file);

            //ingest service
            chunksCreated = ingest(documentMetadata, parsedDocs);

            log.info("管理员 id {} 新增了文档 id: {}", adminId, documentMetadata.getId());
        } catch (RuntimeException e) {
            log.info("Document metadata deleting due to fail processing");
            documentMetadataRepo.delete(documentMetadata);
            throw e;
        }

        //documentMetadata.setTotalChunks(chunksCreated);
        //save the document metadata

        return DocumentMetadataDto.builder()
                .id(documentMetadata.getId())
                .filename(documentMetadata.getFilename())
                .contentType(documentMetadata.getContentType())
                .fileSize(documentMetadata.getFileSize())
                .totalPages(documentMetadata.getTotalPages())
                .totalChunks(documentMetadata.getTotalChunks())
                .status(documentMetadata.getStatus())
                .errorMessage("Document successfully processed and indexed.")
                .createdAt(documentMetadata.getCreatedAt())
                .build();
    }

    //    to get all the documents: This method is useful for admin
    public List<DocumentMetadataDto> getAllDocuments() {

        List<DocumentMetadata> allDocuments = documentMetadataRepo.findAllByOrderByCreatedAtDesc();
        return allDocuments.stream()
                .map(this::toDto)
                .toList();
    }

    public DocumentMetadataDto getDocumentById(UUID id) {

        DocumentMetadata documentMetadata = documentMetadataRepo.findById(id).orElseThrow(() -> new RuntimeException("Document with given id not found !!"));
        return toDto(documentMetadata);
    }

    @Transactional
    public void deleteDocument(UUID id, Long adminId) {
        DocumentMetadata documentMetadata = documentMetadataRepo.findById(id).orElseThrow(() -> new RuntimeException("Document with given id not found !!"));

        // 1) 先删向量（PG）：按 documentId 这个 metadata 过滤删除该文档所有 chunk
        try {
            Filter.Expression filter = new Filter.Expression(
                    Filter.ExpressionType.EQ,
                    new Filter.Key("documentId"),
                    new Filter.Value(id.toString())   // 与 ingest 第203行 put 的值类型对齐：String
            );
            vectorStore.delete(filter);
            log.info("Admin {} Deleted vectors for document id {}", adminId, id);
        } catch (Exception e) {
            // 向量删失败要显眼告警，别只 warn——否则又会静默留孤儿
            log.error("Failed to delete vectors for document id {}, orphan chunks may remain", id, e);
            throw e;   // 抛出去，让这次删除在业务上明确失败，而不是假装删干净
        }

        // 2) 再删 MySQL 元信息（在 @Transactional 内）
        documentMetadataRepo.delete(documentMetadata);
        log.info("Admin {} Deleted metadata for document id {}", adminId, id);
    }

    // ============================

    private List<Document> parse(MultipartFile file) {

        String fileName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "document";
        String contentType = file.getContentType() != null ? file.getContentType().toLowerCase() : "";

        log.info("Parsing document: {}, size: {} bytes, contentType: {}", fileName, file.getSize(), contentType);

        try {
            Resource resource = new ByteArrayResource(file.getBytes()) {
                @Override
                public @Nullable String getFilename() {
                    return fileName;
                }
            };

            if (fileName.toLowerCase().endsWith(".pdf") || contentType.contains("pdf")) {
                return parsePdf(resource);
            } else {
                return parseGenericFile(resource);
            }

        } catch (IOException e) {
            log.error("Failed to read file bytes {}", fileName, e);
            throw new RuntimeException("Could not read uploaded file : " + fileName, e);
        } catch (Exception e) {
            log.error("Error during document parsing: {}", fileName, e);
            throw new RuntimeException("Failed to parse document content: " + fileName, e);
        }
    }

    private List<Document> parsePdf(Resource resource) {

        PdfDocumentReaderConfig config = PdfDocumentReaderConfig.builder()
                .withPageBottomMargin(0)
                .withPageTopMargin(0)
                .build();

        PagePdfDocumentReader documentReader = new PagePdfDocumentReader(resource, config);
        return documentReader.read();
    }

    private List<Document> parseGenericFile(Resource resource) {

        TikaDocumentReader tikaDocumentReader= new TikaDocumentReader(resource);
        return tikaDocumentReader.read();
    }

    // ===========================

    public int ingest(DocumentMetadata metadata, List<Document> parsedDocs) {
        log.info("Ingesting document [id={}, name={}, pages={}]", metadata.getId(), metadata.getFilename(), metadata.getFileSize());

        try {
            metadata.setStatus(DocumentStatus.PROCESSING);
            metadata.setTotalPages(parsedDocs.size());

            // 1. Text chunking using TokenTextSplitter

            TokenTextSplitter tokenTextSplitter = TokenTextSplitter.builder()
                    .withChunkSize(appProperties.getRag().getChunkSize())
                    .withMinChunkSizeChars(appProperties.getRag().getMinChunkSizeChars())
                    .withMinChunkLengthToEmbed(appProperties.getRag().getMinChunkLengthToEmbed())
                    .withMaxNumChunks(appProperties.getRag().getMaxNumChunks())
                    .withKeepSeparator(true)
                    .build();

            List<Document> chunks = tokenTextSplitter.apply(parsedDocs);
            if (chunks.isEmpty()) {
                metadata.setStatus(DocumentStatus.FAILED);
                metadata.setErrorMessage("Document appears to be empty or unscannable");
                documentMetadataRepo.save(metadata);
                return 0;
            }

//            2. Meta data enrichment on each chunk
            List<Document> enrichedChunks = new ArrayList<>();
            for (int i = 0; i < chunks.size(); i++) {
                Document chunk = chunks.get(i);
                Map<String, Object> enrichedMetadata = new HashMap<>(chunk.getMetadata());
                enrichedMetadata.put("documentId", metadata.getId().toString());
                enrichedMetadata.put("fileName", metadata.getFilename());
                enrichedMetadata.put("contentType", metadata.getContentType());
                enrichedMetadata.put("chunkIndex", i);
                // Preserve or calculate page number if available
                Object pageNumber = chunk.getMetadata().get("page_number");
                if (pageNumber == null) {
                    pageNumber = chunk.getMetadata().get("pageNumber");

                }

                if (pageNumber != null) {
                    enrichedMetadata.put("pageNumber", pageNumber);
                }
                Document enrichedDoc = new Document(chunk.getText(), enrichedMetadata);
                enrichedChunks.add(enrichedDoc);
            }

//            3. write chunks and embedding to pg vector
            log.info("Writing {} vector chunks to PgVectorStore for document: {}", enrichedChunks.size(), metadata.getFilename());
            vectorStore.add(enrichedChunks);

//            4. Update document status to index
            metadata.setStatus(DocumentStatus.INDEXED);
            metadata.setTotalChunks(enrichedChunks.size());
            metadata.setErrorMessage(null);
            documentMetadataRepo.save(metadata);
            log.info("Successfully indexed document [id={}, name={}, chunks={}]", metadata.getId(), metadata.getFilename(), enrichedChunks.size());

            return enrichedChunks.size();
        } catch (Exception ex) {
            log.error("Failed to ingest document into vector store: {}", metadata.getFilename(), ex);
            metadata.setStatus(DocumentStatus.FAILED);
            metadata.setErrorMessage(ex.getMessage());
            documentMetadataRepo.save(metadata);
            throw new RuntimeException("Failed to index document: " + ex.getMessage(), ex);
        }
    }

    // ===== 实体 -> DTO 的映射，私有方法，仅本 Service 内部使用 =====
    private DocumentMetadataDto toDto(DocumentMetadata d) {
        if (d == null) return null;
        return DocumentMetadataDto.builder()
                .id(d.getId())
                .filename(d.getFilename())
                .contentType(d.getContentType())
                .fileSize(d.getFileSize())
                .totalPages(d.getTotalPages())
                .totalChunks(d.getTotalChunks())
                .status(d.getStatus())
                .errorMessage(d.getErrorMessage())
                .createdAt(d.getCreatedAt())
                .updatedAt(d.getUpdatedAt())
                .build();
    }
}
