package com.llama.hub.util;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ContentExtractorTest {

    private final ContentExtractor extractor = new ContentExtractor(new ObjectMapper());

    private byte[] json(String s) {
        return s.getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void extractsLastUserMessageFromChatMessages() {
        byte[] body = json("""
                {"model":"qwen3","messages":[
                  {"role":"system","content":"sys"},
                  {"role":"user","content":"第一问"},
                  {"role":"assistant","content":"答1"},
                  {"role":"user","content":"最后一问"}
                ]}""");
        assertEquals("最后一问", extractor.extractQuestion(body));
    }

    @Test
    void extractsTextPartsFromArrayContent() {
        byte[] body = json("""
                {"messages":[{"role":"user","content":[
                  {"type":"text","text":"段落一"},
                  {"type":"image_url","image_url":{"url":"x"}},
                  {"type":"text","text":"段落二"}
                ]}]}""");
        assertEquals("段落一\n段落二", extractor.extractQuestion(body));
    }

    @Test
    void extractsQuestionFromResponsesInput() {
        assertEquals("裸字符串提问",
                extractor.extractQuestion(json("{\"model\":\"qwen3\",\"input\":\"裸字符串提问\"}")));
        assertEquals("条目提问", extractor.extractQuestion(json("""
                {"input":[
                  {"role":"user","content":[{"type":"input_text","text":"条目提问"}]},
                  {"role":"assistant","content":[{"type":"output_text","text":"答"}]}
                ]}""")));
    }

    @Test
    void extractsAnswerFromChatCompletionAndAnthropic() {
        assertEquals("42", extractor.extractAnswer(
                "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"42\"}}]}"));
        assertEquals("块一\n块二", extractor.extractAnswer(
                "{\"content\":[{\"type\":\"text\",\"text\":\"块一\"},{\"type\":\"text\",\"text\":\"块二\"}]}"));
        assertNull(extractor.extractAnswer((String) null));
        assertNull(extractor.extractAnswer("not json"));
    }

    @Test
    void accumulatesStreamingDeltas() {
        StringBuilder buf = new StringBuilder();
        extractor.appendAnswerDelta("data: {\"choices\":[{\"delta\":{\"content\":\"你好\"}}]}", buf, 100);
        extractor.appendAnswerDelta("data: {\"choices\":[{\"delta\":{\"reasoning_content\":\"思考\"}}]}", buf, 100);
        extractor.appendAnswerDelta("data: {\"choices\":[{\"delta\":{\"content\":\"，世界\"}}]}", buf, 100);
        extractor.appendAnswerDelta("data: [DONE]", buf, 100);
        extractor.appendAnswerDelta(": keep-alive", buf, 100);
        assertEquals("你好，世界", buf.toString());
    }

    @Test
    void accumulatesAnthropicContentBlockDelta() {
        StringBuilder buf = new StringBuilder();
        extractor.appendAnswerDelta("data: {\"type\":\"content_block_delta\",\"delta\":{\"text\":\"A\"}}", buf, 100);
        extractor.appendAnswerDelta("data: {\"type\":\"content_block_delta\",\"delta\":{\"thinking\":\"skip\"}}", buf, 100);
        assertEquals("A", buf.toString());
    }

    @Test
    void stopsAppendingAtLimitAndToleratesBadPayloads() {
        StringBuilder buf = new StringBuilder("0123456789");
        extractor.appendAnswerDelta("data: {\"choices\":[{\"delta\":{\"content\":\"超上限\"}}]}", buf, 10);
        assertEquals("0123456789", buf.toString());
        extractor.appendAnswerDelta("data: {broken json", buf, 100);
        extractor.appendAnswerDelta("data: {\"choices\":[]}", buf, 100);
        extractor.appendAnswerDelta("data: ", buf, 100);
        assertEquals("0123456789", buf.toString());
    }

    @Test
    void questionExtractionToleratesMissingAndInvalidBodies() {
        assertNull(extractor.extractQuestion(null));
        assertNull(extractor.extractQuestion(new byte[0]));
        assertNull(extractor.extractQuestion(json("not json")));
        assertNull(extractor.extractQuestion(json("{\"model\":\"qwen3\"}")));
        assertNull(extractor.extractQuestion(json("{\"messages\":[{\"role\":\"assistant\",\"content\":\"无提问\"}]}")));
    }
}
