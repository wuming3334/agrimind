package com.agrimind.ai.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 聊天消息实体
 *
 * @author AgriMind
 */
@Data
@TableName("chat_message")
public class ChatMessage implements Serializable {

    private Long id;
    private Long sessionId;
    private String role;
    private String content;
    /** 多模态附件 JSON 字符串, 格式: [{"type":"image|audio","url":"..."}] */
    private String attachments;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
