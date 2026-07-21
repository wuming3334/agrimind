package com.agrimind.ai.controller;

import com.agrimind.ai.dto.CreateSessionRequest;
import com.agrimind.ai.dto.SendMessageRequest;
import com.agrimind.ai.dto.SessionVO;
import com.agrimind.ai.entity.ChatSession;
import com.agrimind.ai.service.ChatService;
import com.agrimind.common.result.Result;
import com.agrimind.log.aspect.OperationLog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/**
 * AI 对话接口
 *
 * @author AgriMind
 */
@Tag(name = "ai", description = "AI 农事助手")
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    @Operation(summary = "创建对话会话")
    @OperationLog("创建AI会话")
    @PostMapping("/sessions")
    public Result<ChatSession> createSession(@Valid @RequestBody CreateSessionRequest req) {
        return Result.success("创建成功", chatService.createSession(req));
    }

    @Operation(summary = "会话列表")
    @GetMapping("/sessions")
    public Result<List<ChatSession>> listSessions() {
        return Result.success(chatService.listSessions());
    }

    @Operation(summary = "会话详情(含消息)")
    @GetMapping("/sessions/{id}")
    public Result<SessionVO> getSession(@PathVariable Long id) {
        return Result.success(chatService.getSession(id));
    }

    @Operation(summary = "删除会话")
    @OperationLog("删除AI会话")
    @DeleteMapping("/sessions/{id}")
    public Result<Void> deleteSession(@PathVariable Long id) {
        chatService.deleteSession(id);
        return Result.success("删除成功", null);
    }

    @Operation(summary = "发送消息(SSE 流式回复)")
    @OperationLog("发送AI消息")
    @PostMapping(value = "/sessions/{id}/messages", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter sendMessage(@PathVariable Long id, @Valid @RequestBody SendMessageRequest req) {
        // 显式声明防缓存响应头, 避免 nginx/CDN/浏览器缓冲导致流式失效
        // (Spring 也会写入 Cache-Control: no-cache, 这里双重保险)
        SseEmitter emitter = chatService.sendMessage(id, req);
        jakarta.servlet.http.HttpServletResponse resp =
                ((org.springframework.web.context.request.ServletRequestAttributes)
                        org.springframework.web.context.request.RequestContextHolder.currentRequestAttributes())
                        .getResponse();
        if (resp != null && !resp.isCommitted()) {
            resp.setHeader("Cache-Control", "no-cache, no-store, no-transform");
            resp.setHeader("Connection", "keep-alive");
            resp.setHeader("X-Accel-Buffering", "no"); // 禁用 nginx 缓冲
        }
        return emitter;
    }
}
