package com.agrimind.ai.mapper;

import com.agrimind.ai.entity.ChatSession;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 聊天会话 Mapper
 *
 * @author AgriMind
 */
@Mapper
public interface ChatSessionMapper extends BaseMapper<ChatSession> {
}
