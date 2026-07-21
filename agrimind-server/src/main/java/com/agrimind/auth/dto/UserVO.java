package com.agrimind.auth.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户视图对象
 *
 * @author AgriMind
 */
@Data
public class UserVO {

    private Long id;
    private String username;
    private String nickname;
    private String phone;
    private String avatar;
    private String role;
    private LocalDateTime createTime;

    public UserVO() {}

    public UserVO(Long id, String username, String nickname, String phone, String avatar, String role, LocalDateTime createTime) {
        this.id = id;
        this.username = username;
        this.nickname = nickname;
        this.phone = phone;
        this.avatar = avatar;
        this.role = role;
        this.createTime = createTime;
    }
}
