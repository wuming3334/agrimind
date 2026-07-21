package com.agrimind.ai.mapper;

import com.agrimind.ai.entity.ChatMessage;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 聊天消息 Mapper
 *
 * @author AgriMind
 */
@Mapper
public interface ChatMessageMapper extends BaseMapper<ChatMessage> {
}
