package com.hotel_booking.service;

import com.hotel_booking.config.AppProperties;
import com.hotel_booking.dto.ChatRequestDto;
import com.hotel_booking.dto.ChatResponseDto;
import com.hotel_booking.dto.CitationDto;
import com.hotel_booking.model.Conversation;
import com.hotel_booking.model.User;
import com.hotel_booking.repository.ConversationRepository;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import org.springframework.ai.document.Document;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RagService implements IRagService {

    private final AppProperties appProperties;
    private final ChatClient chatClient;
    private final VectorStore vectorStore;
    private final ConversationRepository conversationRepository;

    // to ask any thing related to document
    public ChatResponseDto askQuestion(ChatRequestDto request) {

        long startTime = System.currentTimeMillis();


        String conversationId = request.getConversationId() != null ? request.getConversationId() : UUID.randomUUID().toString();
        request.setConversationId(conversationId);

        // 防水平越权
//        ensureConversationExists(conversationId, user, request.getQuestion());

        log.info("Processing query: '{}'", request.getQuestion());

        List<Document> similarDocuments = retrieveRelevantDocuments(request.getQuestion());

        List<CitationDto> citationDtos = similarDocuments.stream().map(this::mapToCitation).toList();

        String contextText = buildContextString(similarDocuments);

//        String prompt = buildPrompt(request.getQuestion(), contextText);

        //you have to use conversationId to remember the conversation
        //ChatMemory
        //ChatMemoryRepository
        String answer = this.chatClient
                .prompt()
                .system(s -> s.param("doc_context", contextText))
                .user(request.getQuestion())
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, request.getConversationId()))
                .call().content();
        long responseTime = System.currentTimeMillis() - startTime;
        log.info("Completed Q&A in {} ms with {} citations", responseTime, citationDtos.size());
        return ChatResponseDto.builder().answer(answer).conversationId(request.getConversationId() != null ? request.getConversationId() : UUID.randomUUID().toString()).citations(citationDtos).responseTimeMs(responseTime).build();
    }

    // this streams
    public Flux<String> streamQuestionAnswer(ChatRequestDto requestDto) {
        log.info("Streaming query: '{}'", requestDto.getQuestion());
        String conversationId = requestDto.getConversationId() != null ? requestDto.getConversationId() : UUID.randomUUID().toString();
        requestDto.setConversationId(conversationId);

        // 防水平越权
//        ensureConversationExists(conversationId, user, requestDto.getQuestion());

        List<Document> relevantDocuments = retrieveRelevantDocuments(requestDto.getQuestion());

        String contextText = buildContextString(relevantDocuments);
//        String userPrompt = buildPrompt(requestDto.getQuestion(), contextText);
        return chatClient.prompt()
                .system(s-> s.param("doc_context",contextText))
                .user(requestDto.getQuestion())
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, requestDto.getConversationId()))
                .stream()
                .content()
                .concatWith(Flux.just("[DONE]"));
    }

    private void ensureConversationExists(String conversationId, User user, @NotBlank(message = "Question cannot be empty") String question) {

        conversationRepository.findByIdAndUser(conversationId, user)
                .orElseGet(() -> {
                    String title = question.length() > 50 ? question.substring(0, 47) + "....." : question;
                    return conversationRepository.save(
                            Conversation.builder().id(conversationId)
                                    .title(title)
                                    .user(user)
                                    .createdAt(LocalDateTime.now())
                                    .updatedAt(LocalDateTime.now())
                                    .build()
                    );
                });


    }

    // this is very important document that fetches the similar result from vector db
    private List<Document> retrieveRelevantDocuments(@NotBlank(message = "Query cannot be empty") String query) {

        int effectiveTopK = appProperties.getRag().getTopK();

        double effectiveSimilarity = appProperties.getRag().getSimilarityThreshold();

        SearchRequest.Builder searchRequestBuilder = SearchRequest.builder().
                query(query).
                topK(effectiveTopK);

        if (effectiveSimilarity > 0.0) {
            searchRequestBuilder.similarityThreshold(effectiveSimilarity);
        }

        try {
            List<Document> documents = vectorStore.similaritySearch(searchRequestBuilder.build());
            log.info("Retrieved {} chunks for query: '{}'", documents.size(), query);
            return documents;
        } catch (Exception e) {
            log.error("Similarity search failed for query: '{}'", query, e);
            return Collections.emptyList();
        }
    }

    private String buildContextString(List<Document> similarDocuments) {
        if (similarDocuments == null || similarDocuments.isEmpty()) {
            return "";
        }

        return similarDocuments.stream().map(doc -> {
            String fileName = (String) doc.getMetadata().getOrDefault("fileName", "Unknown File");
            Object page = doc.getMetadata().getOrDefault("pageNumber", "N/A");
            return String.format("[Source: %s | Page: %s]\n%s", fileName, page, doc.getText());
        }).collect(Collectors.joining("\n\n---\n\n"));
    }

    private CitationDto mapToCitation(Document document) {

        Map<String, Object> meta = document.getMetadata();
        UUID docId = null;
        if (meta.get("documentId") != null) {
            try {
                docId = UUID.fromString(meta.get("documentId").toString());
            } catch (Exception ignore) {
            }
        }

        Integer chunkIndex = null;
        if (meta.get("chunkIndex") instanceof Number n) {
            chunkIndex = n.intValue();
        }

        Integer pageNumber = null;
        if (meta.get("pageNumber") instanceof Number n) {
            pageNumber = n.intValue();
        } else if (meta.get("page_number") instanceof Number n) {
            pageNumber = n.intValue();
        }

        Double score = null;
        if (meta.get("distance") instanceof Number n) {
            score = 1.0 - n.doubleValue();
        }

//        return CitationDto.builder()
//                .documentId(docId)
//                .fileName((String) meta.getOrDefault("fileName", "Unknown"))
//                .chunkIndex(chunkIndex)
//                .pageNumber(pageNumber)
//                .snippet(document.getText())
//                .similarityScore(score)
//                .metadata(meta)
//                .build();

        return CitationDto.builder()
                .fileName((String) meta.getOrDefault("fileName", "Unknown"))
                .pageNumber(pageNumber)
                .snippet(document.getText())
                .build();
    }

}