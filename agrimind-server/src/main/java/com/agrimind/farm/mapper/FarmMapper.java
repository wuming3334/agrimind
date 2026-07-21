package com.agrimind.farm.mapper;

import com.agrimind.farm.entity.Farm;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 农场 Mapper
 *
 * @author AgriMind
 */
@Mapper
public interface FarmMapper extends BaseMapper<Farm> {
}
