package com.agrimind.log.mapper;

import com.agrimind.log.entity.OperationLog;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 操作日志 Mapper
 *
 * @author AgriMind
 */
@Mapper
public interface OperationLogMapper extends BaseMapper<OperationLog> {
}
