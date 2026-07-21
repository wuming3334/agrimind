package com.agrimind.auth.controller;

import com.agrimind.auth.dto.ChangePasswordRequest;
import com.agrimind.auth.dto.UpdateUserRequest;
import com.agrimind.auth.dto.UserVO;
import com.agrimind.auth.service.AuthService;
import com.agrimind.common.result.Result;
import com.agrimind.common.security.UserContext;
import com.agrimind.log.aspect.OperationLog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 用户接口
 *
 * @author AgriMind
 */
@Tag(name = "user", description = "用户信息")
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final AuthService authService;

    @Operation(summary = "获取当前用户信息")
    @GetMapping("/me")
    public Result<UserVO> me() {
        return Result.success(authService.currentUser(UserContext.getUserId()));
    }

    @Operation(summary = "更新当前用户信息")
    @OperationLog("修改个人信息")
    @PutMapping("/me")
    public Result<UserVO> updateMe(@Valid @RequestBody UpdateUserRequest req) {
        return Result.success("更新成功", authService.updateMe(UserContext.getUserId(), req));
    }

    @Operation(summary = "修改密码")
    @OperationLog("修改密码")
    @PutMapping("/me/password")
    public Result<Void> changePassword(@Valid @RequestBody ChangePasswordRequest req) {
        authService.changePassword(UserContext.getUserId(), req);
        return Result.success("密码修改成功", null);
    }
}
