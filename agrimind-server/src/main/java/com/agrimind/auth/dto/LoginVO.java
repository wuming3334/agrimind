package com.agrimind.auth.dto;

import lombok.Data;

/**
 * 登录返回数据
 *
 * @author AgriMind
 */
@Data
public class LoginVO {

    private String token;
    private UserVO user;

    public LoginVO(String token, UserVO user) {
        this.token = token;
        this.user = user;
    }
}
