package com.agrimind.ai.service;

import com.agrimind.ai.client.DashScopeClient;
import com.agrimind.ai.dto.CreateSessionRequest;
import com.agrimind.ai.dto.SendMessageRequest;
import com.agrimind.ai.dto.SessionVO;
import com.agrimind.ai.entity.ChatMessage;
import com.agrimind.ai.entity.ChatSession;
import com.agrimind.ai.mapper.ChatMessageMapper;
import com.agrimind.ai.mapper.ChatSessionMapper;
import com.agrimind.common.exception.BusinessException;
import com.agrimind.common.result.ResultCode;
import com.agrimind.common.security.UserContext;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 聊天服务
 *
 * @author AgriMind
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatService {

    private final ChatSessionMapper sessionMapper;
    private final ChatMessageMapper messageMapper;
    private final DashScopeClient dashScopeClient;

    /** 携带的历史消息条数(避免上下文过长) */
    private static final int MAX_HISTORY = 10;

    /** SSE 超时(5 分钟) */
    private static final long SSE_TIMEOUT_MS = 300_000L;

    /** 心跳间隔(15 秒) - 防止反向代理/浏览器闲置超时 */
    private static final long HEARTBEAT_INTERVAL_S = 15L;

    /** 复用的 JSON 序列化器 */
    private static final ObjectMapper JSON = new ObjectMapper();

    /** 心跳调度线程池(单线程足够,SSE 发送是非阻塞 IO) */
    private static final ScheduledExecutorService HEARTBEAT =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "sse-heartbeat");
                t.setDaemon(true);
                return t;
            });

    @PreDestroy
    public void shutdown() {
        HEARTBEAT.shutdownNow();
    }

    /**
     * 创建会话
     */
    public ChatSession createSession(CreateSessionRequest req) {
        Long userId = UserContext.getUserId();
        ChatSession session = new ChatSession();
        session.setUserId(userId);
        // 默认标题: 农事咨询 {时间}
        String title = (req.getTitle() == null || req.getTitle().isBlank())
                ? "农事咨询 " + java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("MM-dd HH:mm"))
                : req.getTitle();
        session.setTitle(title);
        sessionMapper.insert(session);
        log.info("[创建会话] id={}, userId={}", session.getId(), userId);
        return session;
    }

    /**
     * 会话列表
     */
    public List<ChatSession> listSessions() {
        Long userId = UserContext.getUserId();
        return sessionMapper.selectList(
                new LambdaQueryWrapper<ChatSession>()
                        .eq(ChatSession::getUserId, userId)
                        .orderByDesc(ChatSession::getUpdateTime));
    }

    /**
     * 会话详情(含消息列表)
     */
    public SessionVO getSession(Long sessionId) {
        ChatSession session = getSessionAndCheckOwner(sessionId);
        SessionVO vo = new SessionVO();
        vo.setId(session.getId());
        vo.setUserId(session.getUserId());
        vo.setTitle(session.getTitle());
        vo.setCreateTime(session.getCreateTime());
        vo.setUpdateTime(session.getUpdateTime());

        List<ChatMessage> msgs = messageMapper.selectList(
                new LambdaQueryWrapper<ChatMessage>()
                        .eq(ChatMessage::getSessionId, sessionId)
                        .orderByAsc(ChatMessage::getId));
        List<SessionVO.MessageVO> msgVOs = new ArrayList<>();
        for (ChatMessage m : msgs) {
            SessionVO.MessageVO mvo = new SessionVO.MessageVO();
            mvo.setId(m.getId());
            mvo.setRole(m.getRole());
            mvo.setContent(m.getContent());
            mvo.setAttachments(m.getAttachments());
            mvo.setCreateTime(m.getCreateTime());
            msgVOs.add(mvo);
        }
        vo.setMessages(msgVOs);
        return vo;
    }

    /**
     * 删除会话(级联逻辑删除消息? 消息表无 deleted 字段, 这里仅逻辑删除会话, 消息保留但不可访问)
     */
    @Transactional
    public void deleteSession(Long sessionId) {
        ChatSession session = getSessionAndCheckOwner(sessionId);
        sessionMapper.deleteById(session.getId());
        // 物理删除该会话下的消息(避免脏数据)
        messageMapper.delete(
                new LambdaQueryWrapper<ChatMessage>().eq(ChatMessage::getSessionId, sessionId));
        log.info("[删除会话] id={}", sessionId);
    }

    /**
     * 发送消息 - SSE 流式返回 AI 回复
     */
    public SseEmitter sendMessage(Long sessionId, SendMessageRequest req) {
        ChatSession session = getSessionAndCheckOwner(sessionId);

        // 1. 落库用户消息
        ChatMessage userMsg = new ChatMessage();
        userMsg.setSessionId(sessionId);
        userMsg.setRole("user");
        userMsg.setContent(req.getContent());
        messageMapper.insert(userMsg);

        // 2. 首条消息时自动更新会话标题
        Long msgCount = messageMapper.selectCount(
                new LambdaQueryWrapper<ChatMessage>().eq(ChatMessage::getSessionId, sessionId));
        if (msgCount != null && msgCount == 1L) {
            String newTitle = req.getContent().length() > 30
                    ? req.getContent().substring(0, 30) + "..."
                    : req.getContent();
            ChatSession update = new ChatSession();
            update.setId(sessionId);
            update.setTitle(newTitle);
            sessionMapper.updateById(update);
        }

        // 3. 准备历史上下文(最近 MAX_HISTORY 条)
        List<ChatMessage> history = messageMapper.selectList(
                new LambdaQueryWrapper<ChatMessage>()
                        .eq(ChatMessage::getSessionId, sessionId)
                        .orderByDesc(ChatMessage::getId)
                        .last("LIMIT " + MAX_HISTORY));
        // 反转为时间正序
        java.util.Collections.reverse(history);
        List<Map<String, String>> messages = new ArrayList<>();
        for (ChatMessage m : history) {
            Map<String, String> map = new HashMap<>();
            map.put("role", m.getRole());
            map.put("content", m.getContent());
            messages.add(map);
        }

        // 4. 构建 SSE (5 分钟超时, 长对话可手动停止重发)
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        // 标记 emitter 状态, 防止多次 complete 导致异常
        AtomicBoolean finished = new AtomicBoolean(false);
        // 持有 DashScope 句柄, 客户端断开时主动 cancel
        DashScopeClient.StreamHandle[] handleRef = new DashScopeClient.StreamHandle[1];
        // 持有心跳任务, 回调内访问
        ScheduledFuture<?>[] heartbeatRef = new ScheduledFuture<?>[1];

        // 5. 启动心跳: 每 15s 发送一次 ping 注释, 防止反向代理闲置超时
        heartbeatRef[0] = HEARTBEAT.scheduleAtFixedRate(() -> {
            if (finished.get()) return;
            try {
                emitter.send(SseEmitter.event()
                        .name("ping")
                        .data("{\"ts\":" + System.currentTimeMillis() + "}"));
            } catch (Exception e) {
                // 发送心跳失败 => 客户端已断开, 主动收尾
                log.debug("[SSE 心跳失败, 终止会话] sessionId={}", sessionId);
                cleanup(finished, emitter, handleRef[0], heartbeatRef[0]);
            }
        }, HEARTBEAT_INTERVAL_S, HEARTBEAT_INTERVAL_S, TimeUnit.SECONDS);

        // 6. 注册 emitter 生命周期回调
        emitter.onTimeout(() -> {
            log.warn("[SSE 超时] sessionId={}", sessionId);
            cleanup(finished, emitter, handleRef[0], heartbeatRef[0]);
        });
        emitter.onError(ex -> {
            log.warn("[SSE 异常关闭] sessionId={}, msg={}", sessionId, ex.getMessage());
            cleanup(finished, emitter, handleRef[0], heartbeatRef[0]);
        });
        emitter.onCompletion(() -> {
            log.debug("[SSE 正常完成] sessionId={}", sessionId);
            cleanup(finished, emitter, handleRef[0], heartbeatRef[0]);
        });

        // 7. 立即推送一个 "start" 事件, 让前端立刻知道连接已建立
        try {
            emitter.send(SseEmitter.event()
                    .name("start")
                    .data("{\"sessionId\":" + sessionId + "}"));
        } catch (IOException e) {
            log.warn("[SSE 发送 start 事件失败] sessionId={}", sessionId, e);
            cleanup(finished, emitter, handleRef[0], heartbeatRef[0]);
            return emitter;
        }

        // 8. 调用 DashScope 流式 API
        handleRef[0] = dashScopeClient.streamChat(
                messages,
                // onDelta
                delta -> {
                    if (finished.get()) return;
                    try {
                        Map<String, Object> payload = new HashMap<>();
                        payload.put("delta", delta);
                        emitter.send(SseEmitter.event()
                                .name("delta")
                                .data(JSON.writeValueAsString(payload)));
                    } catch (Exception e) {
                        log.warn("[SSE 发送 delta 失败]", e);
                    }
                },
                // onDone
                fullReply -> {
                    if (!finished.compareAndSet(false, true)) return;
                    try {
                        // 落库 AI 消息
                        ChatMessage aiMsg = new ChatMessage();
                        aiMsg.setSessionId(sessionId);
                        aiMsg.setRole("assistant");
                        aiMsg.setContent(fullReply);
                        messageMapper.insert(aiMsg);
                        // 触发会话 updateTime
                        ChatSession update = new ChatSession();
                        update.setId(sessionId);
                        sessionMapper.updateById(update);
                        // 推送结束事件
                        emitter.send(SseEmitter.event()
                                .name("done")
                                .data(JSON.writeValueAsString(Map.of("length", fullReply.length()))));
                        emitter.complete();
                    } catch (Exception e) {
                        log.error("[SSE 完成 AI 落库失败]", e);
                        try { emitter.completeWithError(e); } catch (Exception ignored) {}
                    } finally {
                        if (heartbeatRef[0] != null) heartbeatRef[0].cancel(false);
                    }
                },
                // onError
                err -> {
                    if (finished.compareAndSet(false, true)) {
                        log.error("[AI 流式异常] sessionId={}", sessionId, err);
                        try {
                            Map<String, Object> errPayload = new HashMap<>();
                            errPayload.put("error", err.getMessage());
                            emitter.send(SseEmitter.event()
                                    .name("error")
                                    .data(JSON.writeValueAsString(errPayload)));
                            emitter.completeWithError(err);
                        } catch (Exception ignored) {
                            try { emitter.completeWithError(err); } catch (Exception ignored2) {}
                        }
                    }
                    if (heartbeatRef[0] != null) heartbeatRef[0].cancel(false);
                }
        );

        return emitter;
    }

    /**
     * 统一收尾: 取消上游句柄、停止心跳、关闭 emitter
     */
    private void cleanup(AtomicBoolean finished, SseEmitter emitter,
                         DashScopeClient.StreamHandle handle, ScheduledFuture<?> heartbeat) {
        if (!finished.compareAndSet(false, true)) return;
        if (handle != null) {
            try { handle.run(); } catch (Exception ignored) {}
        }
        if (heartbeat != null) {
            heartbeat.cancel(false);
        }
        try { emitter.complete(); } catch (Exception ignored) {}
    }

    /**
     * 校验会话归属
     */
    private ChatSession getSessionAndCheckOwner(Long sessionId) {
        ChatSession session = sessionMapper.selectById(sessionId);
        if (session == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "会话不存在: " + sessionId);
        }
        Long current = UserContext.getUserId();
        if (!session.getUserId().equals(current)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权访问该会话");
        }
        return session;
    }
}
