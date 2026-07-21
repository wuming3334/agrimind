package com.agrimind.auth.mapper;

import com.agrimind.auth.entity.User;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户 Mapper
 *
 * @author AgriMind
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {
}
