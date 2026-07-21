package com.agrimind.auth.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 用户信息更新请求
 *
 * @author AgriMind
 */
@Data
public class UpdateUserRequest {

    @Size(max = 50, message = "昵称最多 50 字符")
    private String nickname;

    @Size(max = 20, message = "手机号最多 20 字符")
    private String phone;

    @Size(max = 500, message = "头像URL过长")
    private String avatar;
}
