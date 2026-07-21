package com.agrimind.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 创建会话请求
 *
 * @author AgriMind
 */
@Data
public class CreateSessionRequest {

    @Size(max = 100, message = "标题最多 100 字符")
    private String title;
}
