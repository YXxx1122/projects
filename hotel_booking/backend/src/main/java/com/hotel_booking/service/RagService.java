package com.hotel_booking.service;

import com.hotel_booking.config.AppProperties;
import com.hotel_booking.dto.chat.ChatRequestDto;
import com.hotel_booking.dto.chat.ChatResponseDto;
import com.hotel_booking.dto.document.CitationDto;
import com.hotel_booking.model.Conversation;
import com.hotel_booking.model.User;
import com.hotel_booking.repository.ConversationRepository;
import com.hotel_booking.repository.UserRepository;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.context.annotation.Lazy; // 👈 引入 Lazy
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
//@RequiredArgsConstructor
public class RagService implements IRagService {

    private final AppProperties appProperties;
    private final ChatClient chatClient;
    private final VectorStore vectorStore;
    private final ConversationRepository conversationRepository;
    private final UserRepository userRepository;
    private final HotelTools hotelTools;

    // 👇 手动写构造函数，把 @Lazy 加在 HotelTools 前面
    public RagService(
            AppProperties appProperties,
            ChatClient chatClient,
            VectorStore vectorStore,
            ConversationRepository conversationRepository,
            UserRepository userRepository,
            @Lazy HotelTools hotelTools) { // 👈 核心在这！
        this.appProperties = appProperties;
        this.chatClient = chatClient;
        this.vectorStore = vectorStore;
        this.conversationRepository = conversationRepository;
        this.userRepository = userRepository;
        this.hotelTools = hotelTools;
    }

    // to ask any thing related to document
    public ChatResponseDto askQuestion(ChatRequestDto request, Long userId) {

        long startTime = System.currentTimeMillis();

        String conversationId = request.getConversationId() != null ? request.getConversationId() : UUID.randomUUID().toString();
        request.setConversationId(conversationId);

        ensureConversationExists(conversationId, userId, request.getQuestion());
        log.info("Processing query: '{}'", request.getQuestion());

        // ❌ 删掉前置查库代码
        // List<Document> similarDocuments = retrieveRelevantDocuments(request.getQuestion());
        // String contextText = buildContextString(similarDocuments);

        // ✅ 真正交给大模型自主决策，并在局部绑定工具！
        String answer = this.chatClient
                .prompt()
                .user(request.getQuestion())
                .tools(hotelTools) // 👈 绑定工具
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, request.getConversationId()))
                .call().content();

        long responseTime = System.currentTimeMillis() - startTime;

        // 因为拿不到 Citation 了，这里返回空列表
        return ChatResponseDto.builder()
                .answer(answer)
                .conversationId(conversationId)
                .citations(Collections.emptyList())
                .responseTimeMs(responseTime)
                .build();
    }

    // this streams
//    public Flux<String> streamQuestionAnswer(ChatRequestDto requestDto, Long userId) {
//        log.info("Streaming query: '{}'", requestDto.getQuestion());
//        String conversationId = requestDto.getConversationId() != null ? requestDto.getConversationId() : UUID.randomUUID().toString();
//        requestDto.setConversationId(conversationId);
//
//        ensureConversationExists(conversationId, userId, requestDto.getQuestion());
//
//        // ❌ 删掉前置查库
//        // List<Document> relevantDocuments = retrieveRelevantDocuments(requestDto.getQuestion());
//        // String contextText = buildContextString(relevantDocuments);
//
//        // ✅ 绑定工具，直接流式请求
//        return chatClient.prompt()
//                .user(requestDto.getQuestion())
//                .tools(hotelTools) // 👈 绑定工具
//                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, requestDto.getConversationId()))
//                .stream()
//                .content()
//                .concatWith(Flux.just("[DONE]"));
//    }

    // 供 HotelTools 调用的底层方法
    public String getContextForAgent(String query) {
        List<Document> docs = retrieveRelevantDocuments(query);
        return buildContextString(docs);
    }

    private void ensureConversationExists(String conversationId, Long userId, @NotBlank(message = "Question cannot be empty") String question) {
        User userProxy = userRepository.getReferenceById(userId);
        conversationRepository.findByIdAndUserId(conversationId, userId)
                .orElseGet(() -> {
                    String title = question.length() > 50 ? question.substring(0, 47) + "....." : question;
                    return conversationRepository.save(
                            Conversation.builder().id(conversationId)
                                    .title(title)
                                    .user(userProxy)
                                    .createdAt(LocalDateTime.now())
                                    .updatedAt(LocalDateTime.now())
                                    .build()
                    );
                });
    }

    // 👇 在这里打印日志
    private List<Document> retrieveRelevantDocuments(@NotBlank(message = "Query cannot be empty") String query) {
        int effectiveTopK = appProperties.getRag().getTopK();
        double effectiveSimilarity = appProperties.getRag().getSimilarityThreshold();

        SearchRequest.Builder searchRequestBuilder = SearchRequest.builder()
                .query(query)
                .topK(effectiveTopK);

        if (effectiveSimilarity > 0.0) {
            searchRequestBuilder.similarityThreshold(effectiveSimilarity);
        }

        try {
            List<Document> documents = vectorStore.similaritySearch(searchRequestBuilder.build());

            // 👇 新增：打印 Citation
            log.info("🔍 [RAG 检索] 针对查询 '{}' 召回了 {} 个片段:", query, documents.size());
            for (int i = 0; i < documents.size(); i++) {
                Document doc = documents.get(i);
                String fileName = (String) doc.getMetadata().getOrDefault("fileName", "Unknown File");
                Object page = doc.getMetadata().getOrDefault("pageNumber", "N/A");
                String snippet = doc.getText().length() > 50 ? doc.getText().substring(0, 50) + "..." : doc.getText();
                log.info("   [{}] 来源: {}, 页码: {}, 内容: {}", i + 1, fileName, page, snippet.replace("\n", " "));
            }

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
}