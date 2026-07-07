package com.agrimind.ai.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 发送消息请求(支持多模态: 文本 + 图片 + 音频)
 *
 * @author AgriMind
 */
@Data
public class SendMessageRequest {

    @Size(max = 4000, message = "单条消息最多 4000 字符")
    private String content;

    /** 图片 URL 列表(OSS 上传后返回的 URL, 已公开读) */
    @Size(max = 9, message = "单条消息最多 9 张图片")
    private List<String> imageUrls;

    /** 音频 URL 列表(OSS 上传后返回的 URL, 已公开读) */
    @Size(max = 3, message = "单条消息最多 3 段音频")
    private List<String> audioUrls;

    /** 文本 / 图片 / 音频至少有一项非空 */
    @AssertTrue(message = "消息内容和附件不能同时为空")
    public boolean isPayloadNotEmpty() {
        boolean hasText = content != null && !content.isBlank();
        boolean hasImg = imageUrls != null && !imageUrls.isEmpty();
        boolean hasAudio = audioUrls != null && !audioUrls.isEmpty();
        return hasText || hasImg || hasAudio;
    }
}
