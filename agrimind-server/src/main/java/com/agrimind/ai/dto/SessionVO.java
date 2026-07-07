package com.agrimind.ai.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 会话详情视图对象(含消息列表)
 *
 * @author AgriMind
 */
@Data
public class SessionVO {

    private Long id;
    private Long userId;
    private String title;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private List<MessageVO> messages;

    @Data
    public static class MessageVO {
        private Long id;
        private String role;
        private String content;
        private String attachments;
        private LocalDateTime createTime;
    }
}
