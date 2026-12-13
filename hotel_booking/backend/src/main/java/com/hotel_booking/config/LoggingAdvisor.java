package com.hotel_booking.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

@Slf4j
@Component
public class LoggingAdvisor implements CallAdvisor, StreamAdvisor {

    // 同步调用的拦截
    @Override
    public ChatClientResponse adviseCall(ChatClientRequest chatClientRequest, CallAdvisorChain callAdvisorChain) {

        // 1. 打印发给模型的 Prompt（你可以获取到完整的 instructions 和 options）
        java.util.List<org.springframework.ai.chat.messages.Message> instructions =
                chatClientRequest.prompt().getInstructions();
        for (int i = 0; i < instructions.size(); i++) {
            org.springframework.ai.chat.messages.Message msg = instructions.get(i);
            log.info("📤 [Request][{} type={}] {}", i, msg.getMessageType(), msg.getText());

            // 上一轮"模型请求调用的工具"详情（含 args）
            if (msg instanceof org.springframework.ai.chat.messages.AssistantMessage am && am.hasToolCalls()) {
                am.getToolCalls().forEach(tc -> log.info(
                        "    🔧 [ToolCall] name={}, args={}", tc.name(), tc.arguments()));
            }
            // 上一轮"工具执行后回填给模型的结果"（这就是模型据以续答的数据）
            if (msg instanceof org.springframework.ai.chat.messages.ToolResponseMessage trm) {
                trm.getResponses().forEach(r -> log.info(
                        "    📦 [ToolResponse] name={}, data={}", r.name(), r.responseData()));
            }
        }

        // 2. 执行模型调用
        ChatClientResponse response = callAdvisorChain.nextCall(chatClientRequest);

        // 3. 打印模型返回的内容
        if (response != null && response.chatResponse() != null && response.chatResponse().getResult() != null) {
            var output = response.chatResponse().getResult().getOutput();

            // 1) 模型要调用的工具详情（name + 入参 args）
            if (output.hasToolCalls()) {
                output.getToolCalls().forEach(tc -> log.info(
                        "🔧 [Model→Tool] name={}, args={}", tc.name(), tc.arguments()));
            }

            // 2) 模型的文本内容
            log.info("📥 [Agent Response] content: {}", output.getText());

            // 3) 结束原因 + token 用量（看记忆越拼越长后的 prompt token 膨胀）
            var chatResponse = response.chatResponse();
            var meta = chatResponse.getMetadata();

            // finishReason 在 2.0 里挂在 Generation 的 metadata 上，不在 ChatResponseMetadata 上
            var genMeta = chatResponse.getResult().getMetadata();
            String finishReason = genMeta == null ? "n/a" : genMeta.getFinishReason();

            log.info("    finishReason={}, usage={}",
                    finishReason,
                    meta.getUsage() == null ? "n/a"
                            : String.format("prompt=%d, completion=%d, total=%d",
                            meta.getUsage().getPromptTokens(),
                            meta.getUsage().getCompletionTokens(),   // ← 原 getGenerationTokens 改成这个
                            meta.getUsage().getTotalTokens()));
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
                        // 流式输出是一段段的，这里会打印出每一个 token
                        // 如果嫌太吵，流式输出这里可以不打印，只打印同步请求的日志
                        // 流式输出由于是一段段的，打 INFO 会刷屏，通常用 DEBUG
                        log.debug("📥 [Agent Response - Stream Chunk]: \n{}\n", response.chatResponse().getResult().getOutput().getText());
                    }
                });
    }

    // 设置 Advisor 的执行顺序，数字越小越先执行
    @Override
    public int getOrder() {
        return Integer.MAX_VALUE;
    }

    // 给 Advisor 起个名字
    @Override
    public String getName() {
        return "LoggingAdvisor";
    }
}