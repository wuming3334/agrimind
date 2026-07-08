package com.agrimind.ai.service;

import com.agrimind.ai.client.DashScopeClient;
import com.agrimind.ai.context.FarmContextBuilder;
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
    private final FarmContextBuilder farmContextBuilder;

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
     * 发送消息 - SSE 流式返回 AI 回复(支持多模态: 文本 + 图片 + 音频)
     */
    public SseEmitter sendMessage(Long sessionId, SendMessageRequest req) {
        ChatSession session = getSessionAndCheckOwner(sessionId);

        // 1. 落库用户消息(包含 attachments JSON)
        ChatMessage userMsg = new ChatMessage();
        userMsg.setSessionId(sessionId);
        userMsg.setRole("user");
        userMsg.setContent(req.getContent() == null ? "" : req.getContent());
        userMsg.setAttachments(buildAttachmentsJson(req.getImageUrls(), req.getAudioUrls()));
        messageMapper.insert(userMsg);

        // 2. 首条消息时自动更新会话标题
        Long msgCount = messageMapper.selectCount(
                new LambdaQueryWrapper<ChatMessage>().eq(ChatMessage::getSessionId, sessionId));
        if (msgCount != null && msgCount == 1L) {
            String titleSource = req.getContent();
            if (titleSource == null || titleSource.isBlank()) {
                boolean hasImg = req.getImageUrls() != null && !req.getImageUrls().isEmpty();
                boolean hasAud = req.getAudioUrls() != null && !req.getAudioUrls().isEmpty();
                if (hasImg && hasAud) titleSource = "图片+音频识别";
                else if (hasImg) titleSource = "图片识别";
                else if (hasAud) titleSource = "音频识别";
                else titleSource = "新对话";
            }
            String newTitle = titleSource.length() > 30
                    ? titleSource.substring(0, 30) + "..."
                    : titleSource;
            ChatSession update = new ChatSession();
            update.setId(sessionId);
            update.setTitle(newTitle);
            sessionMapper.updateById(update);
        }

        // 3. 准备历史上下文(最近 MAX_HISTORY 条, 跳过刚插入的 user 消息)
        List<ChatMessage> history = messageMapper.selectList(
                new LambdaQueryWrapper<ChatMessage>()
                        .eq(ChatMessage::getSessionId, sessionId)
                        .orderByDesc(ChatMessage::getId)
                        .last("LIMIT " + MAX_HISTORY));
        // 反转为时间正序
        java.util.Collections.reverse(history);

        // 3.1 构造消息列表: 第一条是 system 提示(角色 + 农场数据), 之后是历史
        List<Map<String, String>> messages = new ArrayList<>();
        Map<String, String> systemMsg = new HashMap<>();
        systemMsg.put("role", "system");
        systemMsg.put("content",
                "你是 AgriMind 智慧农业助手, 一位经验丰富的农业专家。" +
                "回答时使用简洁、专业的语言, 必要时用条目或表格呈现。" +
                "若用户提供图片请仔细观察, 提供音频请先转写再解答。" +
                "若用户问到自己农场, 必须基于【用户农场数据】回答。" +
                farmContextBuilder.buildSummary(UserContext.getUserId()));
        messages.add(systemMsg);
        for (ChatMessage m : history) {
            if (m.getId().equals(userMsg.getId())) continue; // 当前消息单独传
            Map<String, String> map = new HashMap<>();
            map.put("role", m.getRole());
            map.put("content", m.getContent() == null ? "" : m.getContent());
            messages.add(map);
        }

        // 4. 构建 SSE (5 分钟超时, 长对话可手动停止重发)
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        AtomicBoolean finished = new AtomicBoolean(false);
        DashScopeClient.StreamHandle[] handleRef = new DashScopeClient.StreamHandle[1];
        ScheduledFuture<?>[] heartbeatRef = new ScheduledFuture<?>[1];

        // 5. 启动心跳
        heartbeatRef[0] = HEARTBEAT.scheduleAtFixedRate(() -> {
            if (finished.get()) return;
            try {
                emitter.send(SseEmitter.event()
                        .name("ping")
                        .data("{\"ts\":" + System.currentTimeMillis() + "}"));
            } catch (Exception e) {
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

        // 7. 立即推送 start 事件
        try {
            emitter.send(SseEmitter.event()
                    .name("start")
                    .data("{\"sessionId\":" + sessionId + "}"));
        } catch (IOException e) {
            log.warn("[SSE 发送 start 事件失败] sessionId={}", sessionId, e);
            cleanup(finished, emitter, handleRef[0], heartbeatRef[0]);
            return emitter;
        }

        // 8. 调用 DashScope 多模态流式 API
        handleRef[0] = dashScopeClient.streamChat(
                messages,
                req.getContent(),
                req.getImageUrls(),
                req.getAudioUrls(),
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
                        ChatMessage aiMsg = new ChatMessage();
                        aiMsg.setSessionId(sessionId);
                        aiMsg.setRole("assistant");
                        aiMsg.setContent(fullReply);
                        messageMapper.insert(aiMsg);
                        ChatSession update = new ChatSession();
                        update.setId(sessionId);
                        sessionMapper.updateById(update);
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
     * 拼装 attachments JSON 字符串
     */
    private String buildAttachmentsJson(List<String> imageUrls, List<String> audioUrls) {
        try {
            List<Map<String, String>> atts = new ArrayList<>();
            if (imageUrls != null) {
                for (String u : imageUrls) {
                    if (u == null || u.isBlank()) continue;
                    Map<String, String> m = new HashMap<>();
                    m.put("type", "image");
                    m.put("url", u);
                    atts.add(m);
                }
            }
            if (audioUrls != null) {
                for (String u : audioUrls) {
                    if (u == null || u.isBlank()) continue;
                    Map<String, String> m = new HashMap<>();
                    m.put("type", "audio");
                    m.put("url", u);
                    atts.add(m);
                }
            }
            if (atts.isEmpty()) return null;
            return JSON.writeValueAsString(atts);
        } catch (Exception e) {
            log.warn("[attachments JSON 序列化失败]", e);
            return null;
        }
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
