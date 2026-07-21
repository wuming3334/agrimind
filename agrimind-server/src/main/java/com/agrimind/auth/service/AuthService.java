package com.agrimind.auth.service;

import cn.hutool.crypto.digest.BCrypt;
import com.agrimind.auth.dto.*;
import com.agrimind.auth.entity.User;
import com.agrimind.auth.mapper.UserMapper;
import com.agrimind.common.exception.BusinessException;
import com.agrimind.common.result.ResultCode;
import com.agrimind.common.security.JwtUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 认证服务
 *
 * @author AgriMind
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserMapper userMapper;
    private final JwtUtils jwtUtils;

    /**
     * 注册
     */
    @Transactional
    public void register(RegisterRequest req) {
        // 用户名唯一性(用户范围内)
        Long exists = userMapper.selectCount(
                new LambdaQueryWrapper<User>().eq(User::getUsername, req.getUsername()));
        if (exists != null && exists > 0) {
            throw new BusinessException(ResultCode.USER_EXISTS);
        }

        User user = new User();
        user.setUsername(req.getUsername());
        user.setPassword(BCrypt.hashpw(req.getPassword()));
        user.setNickname(req.getNickname() != null ? req.getNickname() : req.getUsername());
        user.setAvatar(req.getAvatar());
        user.setRole("user");
        userMapper.insert(user);
        log.info("[注册成功] id={}, username={}, hasAvatar={}", user.getId(), user.getUsername(), user.getAvatar() != null);
    }

    /**
     * 登录
     */
    public LoginVO login(LoginRequest req) {
        User user = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getUsername, req.getUsername()));
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_EXISTS);
        }
        if (!BCrypt.checkpw(req.getPassword(), user.getPassword())) {
            throw new BusinessException(ResultCode.PASSWORD_ERROR);
        }
        String token = jwtUtils.generateToken(user.getId(), user.getUsername(), user.getRole());
        log.info("[登录成功] id={}, username={}, role={}", user.getId(), user.getUsername(), user.getRole());
        return new LoginVO(token, toVO(user));
    }

    /**
     * 获取当前用户
     */
    public UserVO currentUser(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_EXISTS);
        }
        return toVO(user);
    }

    /**
     * 更新当前用户信息
     */
    @Transactional
    public UserVO updateMe(Long userId, UpdateUserRequest req) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_EXISTS);
        }
        if (req.getNickname() != null) user.setNickname(req.getNickname());
        if (req.getPhone() != null) user.setPhone(req.getPhone());
        if (req.getAvatar() != null) user.setAvatar(req.getAvatar());
        userMapper.updateById(user);
        return toVO(user);
    }

    /**
     * 修改密码
     */
    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest req) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_EXISTS);
        }
        if (!BCrypt.checkpw(req.getOldPassword(), user.getPassword())) {
            throw new BusinessException(ResultCode.PASSWORD_ERROR, "原密码错误");
        }
        user.setPassword(BCrypt.hashpw(req.getNewPassword()));
        userMapper.updateById(user);
    }

    private UserVO toVO(User u) {
        return new UserVO(u.getId(), u.getUsername(), u.getNickname(), u.getPhone(), u.getAvatar(), u.getRole(), u.getCreateTime());
    }
}
