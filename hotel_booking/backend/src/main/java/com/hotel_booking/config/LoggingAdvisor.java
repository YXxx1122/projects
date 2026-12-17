package com.hotel_booking.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class LoggingAdvisor implements CallAdvisor, StreamAdvisor {

    private final ChatLogProperties chatLogProperties;
    private final ObjectMapper objectMapper;

    // 同步调用的拦截
    @Override
    public ChatClientResponse adviseCall(ChatClientRequest chatClientRequest, CallAdvisorChain callAdvisorChain) {

        List<Message> instructions = chatClientRequest.prompt().getInstructions();
        for (int i = 0; i < instructions.size(); i++) {
            Message msg = instructions.get(i);
            log.info("📤 [Request][{} type={}] {}", i, msg.getMessageType(), msg.getText());

            if (msg instanceof AssistantMessage am && am.hasToolCalls()) {
                am.getToolCalls().forEach(tc -> log.info(
                        "    🔧 [ToolCall] name={}, args={}", tc.name(), tc.arguments()));
            }
            if (msg instanceof ToolResponseMessage trm) {
                trm.getResponses().forEach(r -> log.info(
                        "    📦 [ToolResponse] name={}, data={}", r.name(), r.responseData()));
            }
        }

        ChatClientResponse response = callAdvisorChain.nextCall(chatClientRequest);

        if (response != null && response.chatResponse() != null && response.chatResponse().getResult() != null) {
            var output = response.chatResponse().getResult().getOutput();

            if (output.hasToolCalls()) {
                output.getToolCalls().forEach(tc -> log.info(
                        "🔧 [Model→Tool] name={}, args={}", tc.name(), tc.arguments()));
            }

            log.info("📥 [Agent Response] content: {}", output.getText());

            var chatResponse = response.chatResponse();
            var meta = chatResponse.getMetadata();
            var genMeta = chatResponse.getResult().getMetadata();
            String finishReason = genMeta == null ? "n/a" : genMeta.getFinishReason();

            log.info("    finishReason={}, usage={}",
                    finishReason,
                    meta.getUsage() == null ? "n/a"
                            : String.format("prompt=%d, completion=%d, total=%d",
                            meta.getUsage().getPromptTokens(),
                            meta.getUsage().getCompletionTokens(),
                            meta.getUsage().getTotalTokens()));

            // 👇 新增：落盘
            if (chatLogProperties.isEnabled()) {
                String conversationId = extractConversationId(chatClientRequest);
                if (conversationId != null) {
                    persistTurn(conversationId, chatClientRequest, output);
                }
            }
        }

        return response;
    }

    // 流式调用的拦截
    @Override
    public Flux<ChatClientResponse> adviseStream(ChatClientRequest chatClientRequest, StreamAdvisorChain streamAdvisorChain) {
        log.info("📤 [Agent Request - Stream] 发送给模型的提示词: \n{}\n", chatClientRequest.prompt().getInstructions());

        return streamAdvisorChain.nextStream(chatClientRequest)
                .doOnNext(response -> {
                    if (response != null && response.chatResponse() != null && response.chatResponse().getResult() != null) {
                        log.debug("📥 [Agent Response - Stream Chunk]: \n{}\n",
                                response.chatResponse().getResult().getOutput().getText());
                    }
                });
    }

    @Override
    public int getOrder() {
        return Integer.MAX_VALUE;
    }

    @Override
    public String getName() {
        return "LoggingAdvisor";
    }

    // ==================== 落盘逻辑 ====================

    /** 从请求的 advisor 参数里取 conversationId */
    private String extractConversationId(ChatClientRequest request) {
        Object ctx = request.context().get(ChatMemory.CONVERSATION_ID);
        return ctx == null ? null : ctx.toString();
    }

    private void persistTurn(String conversationId, ChatClientRequest request, AssistantMessage output) {
        try {
            Path dir = Paths.get(chatLogProperties.getDir());
            Files.createDirectories(dir);
            Path file = dir.resolve(conversationId + ".json");

            List<Map<String, Object>> turns = new ArrayList<>();
            if (Files.exists(file)) {
                String existing = Files.readString(file, StandardCharsets.UTF_8).trim();
                if (!existing.isEmpty()) {
                    turns = objectMapper.readValue(existing, List.class);
                }
            }

            List<Message> instructions = request.prompt().getInstructions();

            // 本轮最新的 user 内容
            String latestUserContent = null;
            for (int i = instructions.size() - 1; i >= 0; i--) {
                if (instructions.get(i).getMessageType() == org.springframework.ai.chat.messages.MessageType.USER) {
                    latestUserContent = instructions.get(i).getText();
                    break;
                }
            }

            // 去重
            String lastUserInTurns = null;
            for (int i = turns.size() - 1; i >= 0; i--) {
                if ("user".equals(turns.get(i).get("role"))) {
                    lastUserInTurns = (String) turns.get(i).get("content");
                    break;
                }
            }
            boolean shouldAddUser = latestUserContent != null
                    && !latestUserContent.equals(lastUserInTurns);

            if (shouldAddUser) {
                Map<String, Object> userTurn = new LinkedHashMap<>();
                userTurn.put("role", "user");
                userTurn.put("content", latestUserContent);
                turns.add(userTurn);
            }

            // 👇 新增：收集本轮 instructions 里的工具返回
            List<Map<String, Object>> toolResults = new ArrayList<>();
            for (Message msg : instructions) {
                if (msg instanceof ToolResponseMessage trm) {
                    trm.getResponses().forEach(r -> {
                        Map<String, Object> tr = new LinkedHashMap<>();
                        tr.put("name", r.name());
                        tr.put("data", r.responseData());
                        toolResults.add(tr);
                    });
                }
            }

            // 追加 assistant 轮
            Map<String, Object> assistantTurn = new LinkedHashMap<>();
            assistantTurn.put("role", "assistant");
            assistantTurn.put("content", output.getText() == null ? "" : output.getText());
            if (output.hasToolCalls()) {
                List<Map<String, Object>> toolCalls = new ArrayList<>();
                output.getToolCalls().forEach(tc -> {
                    Map<String, Object> t = new LinkedHashMap<>();
                    t.put("name", tc.name());
                    t.put("input_parameters", tc.arguments());
                    toolCalls.add(t);
                });
                assistantTurn.put("tools_called", toolCalls);
            }
            // 👇 新增：把工具返回挂到这一轮 assistant 上
            if (!toolResults.isEmpty()) {
                assistantTurn.put("tool_results", toolResults);
            }
            turns.add(assistantTurn);

            String json = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(turns);
            Files.writeString(file, json, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);

            log.debug("💾 已落盘 conversation={} -> {}", conversationId, file);
        } catch (IOException e) {
            log.warn("对话历史落盘失败 conversation={}: {}", conversationId, e.getMessage());
        }
    }
}