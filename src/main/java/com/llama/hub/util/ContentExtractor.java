package com.llama.hub.util;

import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * 问答明细抽取（仅「详细记录问答」开关开启时调用）：
 * 问题 = 请求中最后一条 user 消息原文（chat/completions 与 Anthropic messages 数组、/v1/responses 的 input 均兼容）；
 * 回答 = 助手文本（非流式 choices[0].message.content；流式逐块拼接 choices[0].delta.content，Anthropic content_block_delta 的 delta.text 兼容）。
 * 所有方法对解析失败静默返回 null/跳过，不得影响转发主链路。
 */
@Component
public class ContentExtractor {

    private final ObjectMapper objectMapper;

    public ContentExtractor(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /** 从请求体抽取用户问题原文（本轮最后一条 user 消息） */
    public String extractQuestion(byte[] requestBody) {
        if (requestBody == null || requestBody.length == 0) {
            return null;
        }
        try {
            JsonNode root = objectMapper.readTree(requestBody);
            String question = lastUserMessageContent(root.path("messages"));
            if (question != null) {
                return question;
            }
            // /v1/responses：input 为字符串，或 {role, content} 条目数组
            JsonNode input = root.path("input");
            if (input.isTextual()) {
                return input.asText();
            }
            return lastUserMessageContent(input);
        } catch (Exception e) {
            return null;
        }
    }

    /** 非流式响应：chat completion（choices[0].message.content）与 Anthropic Messages（content 文本块） */
    public String extractAnswer(String responseBody) {
        if (responseBody == null || responseBody.isEmpty()) {
            return null;
        }
        try {
            return extractAnswer(objectMapper.readTree(responseBody));
        } catch (Exception e) {
            return null;
        }
    }

    public String extractAnswer(JsonNode root) {
        try {
            String content = flattenContent(root.path("choices").path(0).path("message").path("content"));
            if (content != null) {
                return content;
            }
            return flattenContent(root.path("content"));
        } catch (Exception e) {
            return null;
        }
    }

    /** 流式 SSE 单行：把回答增量追加进 buf；buf 达到 limit 后停止累积（防长输出占用） */
    public void appendAnswerDelta(String line, StringBuilder buf, int limit) {
        if (buf == null || buf.length() >= limit || !line.startsWith("data:")) {
            return;
        }
        String payload = line.substring(5).trim();
        if (payload.isEmpty() || "[DONE]".equals(payload)) {
            return;
        }
        try {
            JsonNode root = objectMapper.readTree(payload);
            String delta = flattenContent(root.path("choices").path(0).path("delta").path("content"));
            if (delta == null) {
                // Anthropic content_block_delta：文本在 delta.text
                delta = textOf(root.path("delta").path("text"));
            }
            if (delta != null && !delta.isEmpty()) {
                buf.append(delta);
            }
        } catch (Exception ignored) {
            // 单块抽取失败跳过
        }
    }

    /** messages/input 数组中最后一条 role=user 的消息内容（多轮对话的本轮提问） */
    private String lastUserMessageContent(JsonNode messages) {
        if (!messages.isArray()) {
            return null;
        }
        String last = null;
        for (JsonNode msg : messages) {
            if (!"user".equals(msg.path("role").asText(null))) {
                continue;
            }
            String content = flattenContent(msg.path("content"));
            if (content != null && !content.isEmpty()) {
                last = content;
            }
        }
        return last;
    }

    /** content 兼容纯文本与文本块数组（{type:text|input_text|output_text, text:...}），数组各块以换行连接 */
    private String flattenContent(JsonNode content) {
        if (content == null || content.isMissingNode() || content.isNull()) {
            return null;
        }
        if (content.isTextual()) {
            return content.asText();
        }
        if (content.isArray()) {
            StringBuilder sb = new StringBuilder();
            for (JsonNode part : content) {
                String text = textOf(part.path("text"));
                if (text == null) {
                    text = textOf(part.path("content"));
                }
                if (text != null && !text.isEmpty()) {
                    if (!sb.isEmpty()) {
                        sb.append('\n');
                    }
                    sb.append(text);
                }
            }
            return sb.isEmpty() ? null : sb.toString();
        }
        return null;
    }

    private String textOf(JsonNode node) {
        return node != null && node.isTextual() ? node.asText() : null;
    }
}
