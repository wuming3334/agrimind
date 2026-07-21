package com.agrimind.auth.controller;

import com.agrimind.auth.dto.LoginRequest;
import com.agrimind.auth.dto.LoginVO;
import com.agrimind.auth.dto.RegisterRequest;
import com.agrimind.auth.service.AuthService;
import com.agrimind.common.result.Result;
import com.agrimind.common.security.UserContext;
import com.agrimind.log.aspect.OperationLog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口
 *
 * @author AgriMind
 */
@Tag(name = "auth", description = "认证管理")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "用户注册")
    @OperationLog("用户注册")
    @PostMapping("/register")
    public Result<Void> register(@Valid @RequestBody RegisterRequest req) {
        // 注册请求未走 JWT 过滤器,需要手动设置上下文,让日志切面能拿到操作人
        UserContext.set(new UserContext.LoginUser(null, req.getUsername(), "user"));
        authService.register(req);
        return Result.success("注册成功", null);
    }

    @Operation(summary = "用户登录")
    @OperationLog("用户登录")
    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginRequest req) {
        // 登录失败(密码错误/用户不存在)时也需记录是哪个用户在尝试,便于审计
        // 登录成功后再回填 role(依赖 service 返回值);失败时 role 保持 null 是合理的
        UserContext.set(new UserContext.LoginUser(null, req.getUsername(), null));
        LoginVO vo = authService.login(req);
        UserContext.set(new UserContext.LoginUser(vo.getUser().getId(), vo.getUser().getUsername(), vo.getUser().getRole()));
        return Result.success("登录成功", vo);
    }
}
