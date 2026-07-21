package com.agrimind.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 注册请求
 *
 * @author AgriMind
 */
@Data
public class RegisterRequest {

    @NotBlank(message = "用户名不能为空")
    @Size(min = 3, max = 50, message = "用户名长度需为 3~50 字符")
    private String username;

    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 50, message = "密码长度需为 6~50 字符")
    private String password;

    @Size(max = 50, message = "昵称最多 50 字符")
    private String nickname;

    @Size(max = 255, message = "头像 URL 长度超限")
    private String avatar;
}
