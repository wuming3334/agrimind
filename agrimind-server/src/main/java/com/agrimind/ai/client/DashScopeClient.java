package com.agrimind.ai.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.sse.EventSource;
import okhttp3.sse.EventSourceListener;
import okhttp3.sse.EventSources;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 通义千问(DashScope)客户端
 * <p>
 * 通过 HTTP SSE 调用 DashScope OpenAI 兼容接口, 支持文本/视觉/音频多模态。
 * <ul>
 *   <li>纯文本 → {@code qwen-plus}</li>
 *   <li>文本+图片 → {@code qwen-vl-plus}</li>
 *   <li>文本+音频 / 文本+图片+音频 → {@code qwen-omni-turbo} (Omni 统一处理)
 * </ul>
 *
 * @author AgriMind
 */
@Slf4j
@Component
public class DashScopeClient {

    private static final String API_URL =
            "https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions";

    @Value("${spring.ai.alibaba.dashscope.api-key}")
    private String apiKey;

    @Value("${spring.ai.alibaba.dashscope.model}")
    private String textModel;

    @Value("${spring.ai.alibaba.dashscope.model-vision:qwen-vl-plus}")
    private String visionModel;

    @Value("${spring.ai.alibaba.dashscope.model-audio:qwen3.5-omni-flash}")
    private String audioModel;

    @Value("${spring.ai.alibaba.dashscope.chat.options.temperature:0.7}")
    private double temperature;

    private final OkHttpClient httpClient = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build();

    private final ObjectMapper mapper = new ObjectMapper();

    /** 系统提示词 - 农业专家角色(增强多模态理解提示) */
    private static final String SYSTEM_PROMPT =
            "你是 AgriMind 智慧农业助手,一位经验丰富的农业专家。" +
            "你熟悉作物种植、病虫害防治、土壤肥料、灌溉排水、气象农时等农业知识。" +
            "回答时请使用简洁、专业、贴近农场的语言,必要时用条目或表格呈现。" +
            "若用户提供了图片,请仔细观察作物/土壤/病虫害形态,给出专业诊断建议。" +
            "若用户提供了音频(可能是语音咨询或田间录音),请先转写核心内容,再给出针对性的解答。" +
            "若问题超出农业范围,请礼貌引导用户回到农业话题。";

    @PostConstruct
    public void init() {
        log.info("[DashScope] 初始化完成 textModel={}, visionModel={}, audioModel={}, temperature={}",
                textModel, visionModel, audioModel, temperature);
    }

    /**
     * 根据附件类型路由到合适模型
     *
     * @return 选中的模型名称
     */
    public String pickModel(boolean hasImage, boolean hasAudio) {
        if (hasAudio) return audioModel;      // 音频(含音频)统一用 Omni 模型(qwen-vl-plus 不支持音频)
        if (hasImage) return visionModel;     // 纯图片走 VL 模型
        return textModel;
    }

    /**
     * 通用流式入口(根据附件自动构造多模态 content)
     *
     * @param historyMessages  历史消息(纯文本, role+content)
     * @param currentText      当前用户文本
     * @param imageUrls        当前用户图片 URL 列表
     * @param audioUrls        当前用户音频 URL 列表
     * @param onDelta          增量文本回调
     * @param onDone           完成回调(参数为完整回复文本)
     * @param onError          异常回调
     * @return 可取消的句柄(用于客户端断开时主动终止 DashScope 连接)
     */
    public StreamHandle streamChat(List<Map<String, String>> historyMessages,
                                   String currentText,
                                   List<String> imageUrls,
                                   List<String> audioUrls,
                                   java.util.function.Consumer<String> onDelta,
                                   java.util.function.Consumer<String> onDone,
                                   java.util.function.Consumer<Throwable> onError) {
        boolean hasImg = imageUrls != null && !imageUrls.isEmpty();
        boolean hasAudio = audioUrls != null && !audioUrls.isEmpty();
        String model = pickModel(hasImg, hasAudio);
        log.info("[DashScope] 路由模型: {}, hasImg={}, hasAudio={}", model, hasImg, hasAudio);

        EventSource[] holder = new EventSource[1];
        try {
            ObjectNode body = mapper.createObjectNode();
            body.put("model", model);
            body.put("temperature", temperature);
            body.put("stream", true);

            ArrayNode arr = body.putArray("messages");
            // system
            ObjectNode sys = arr.addObject();
            sys.put("role", "system");
            sys.put("content", SYSTEM_PROMPT);
            // history(纯文本回放)
            if (historyMessages != null) {
                for (Map<String, String> m : historyMessages) {
                    ObjectNode o = arr.addObject();
                    o.put("role", m.get("role"));
                    o.put("content", m.get("content"));
                }
            }
            // current user message
            ObjectNode cur = arr.addObject();
            cur.put("role", "user");
            if (hasImg || hasAudio) {
                // 多模态 content 数组
                ArrayNode content = cur.putArray("content");
                if (currentText != null && !currentText.isBlank()) {
                    content.addObject().put("type", "text").put("text", currentText);
                }
                if (hasImg) {
                    for (String u : imageUrls) {
                        ObjectNode img = content.addObject();
                        img.put("type", "image_url");
                        ObjectNode imgUrl = img.putObject("image_url");
                        imgUrl.put("url", u);
                    }
                }
                if (hasAudio) {
                    for (String u : audioUrls) {
                        ObjectNode aud = content.addObject();
                        // qwen-omni-turbo 使用 input_audio 字段(支持 URL 或 data:base64)
                        aud.put("type", "input_audio");
                        ObjectNode audData = aud.putObject("input_audio");
                        audData.put("data", u);
                    }
                }
                // 纯附件时给个默认提示引导模型
                if (currentText == null || currentText.isBlank()) {
                    if (hasImg && !hasAudio) {
                        content.addObject().put("type", "text").put("text", "请仔细观察这张图片,给出专业解读。");
                    } else if (hasAudio && !hasImg) {
                        content.addObject().put("type", "text").put("text", "请转写并理解这段音频内容。");
                    } else {
                        content.addObject().put("type", "text").put("text", "请同时分析图片与音频内容。");
                    }
                }
            } else {
                cur.put("content", currentText == null ? "" : currentText);
            }

            RequestBody reqBody = RequestBody.create(body.toString(),
                    MediaType.parse("application/json; charset=utf-8"));
            Request req = new Request.Builder()
                    .url(API_URL)
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .header("Accept", "text/event-stream")
                    .post(reqBody)
                    .build();

            StringBuilder fullReply = new StringBuilder();
            EventSource.Factory factory = EventSources.createFactory(httpClient);
            holder[0] = factory.newEventSource(req, new EventSourceListener() {
                @Override
                public void onEvent(@NotNull EventSource eventSource, @Nullable String id, @Nullable String type, @NotNull String data) {
                    if ("[DONE]".equals(data)) {
                        return;
                    }
                    try {
                        JsonNode node = mapper.readTree(data);
                        JsonNode choices = node.get("choices");
                        if (choices != null && choices.isArray() && !choices.isEmpty()) {
                            JsonNode delta = choices.get(0).get("delta");
                            if (delta != null && delta.has("content")) {
                                String text = delta.get("content").asText("");
                                if (!text.isEmpty()) {
                                    fullReply.append(text);
                                    onDelta.accept(text);
                                }
                            }
                        }
                    } catch (Exception e) {
                        log.warn("[DashScope] 解析 SSE 失败: {}", data, e);
                    }
                }

                @Override
                public void onClosed(@NotNull EventSource eventSource) {
                    onDone.accept(fullReply.toString());
                }

                @Override
                public void onFailure(@NotNull EventSource eventSource, @Nullable Throwable t, @Nullable Response response) {
                    log.error("[DashScope] 流式调用失败 model={}", model, t);
                    String msg;
                    if (response != null) {
                        try {
                            String body = response.body() != null ? response.body().string() : "";
                            msg = "DashScope 调用失败 HTTP " + response.code() + ": " + body;
                        } catch (Exception ex) {
                            msg = "DashScope 调用失败 HTTP " + response.code();
                        }
                    } else {
                        msg = t != null && t.getMessage() != null ? t.getMessage() : "DashScope 调用失败";
                    }
                    onError.accept(new RuntimeException(msg, t));
                }
            });
            return () -> {
                EventSource es = holder[0];
                if (es != null) {
                    try { es.cancel(); } catch (Exception ignored) {}
                }
            };
        } catch (Exception e) {
            log.error("[DashScope] 构建请求失败", e);
            onError.accept(e);
            return () -> {};
        }
    }

    /** 流式调用句柄,用于主动取消(客户端断开时及时释放上游连接) */
    @FunctionalInterface
    public interface StreamHandle extends Runnable {
        @Override
        void run();
    }
}
