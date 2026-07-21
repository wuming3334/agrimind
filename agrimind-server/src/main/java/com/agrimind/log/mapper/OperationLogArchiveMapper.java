package com.agrimind.log.mapper;

import com.agrimind.log.entity.OperationLogArchive;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 操作日志归档 Mapper
 *
 * @author AgriMind
 */
@Mapper
public interface OperationLogArchiveMapper extends BaseMapper<OperationLogArchive> {
}
