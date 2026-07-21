package com.agrimind.farm.mapper;

import com.agrimind.farm.entity.Crop;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 农作物 Mapper
 *
 * @author AgriMind
 */
@Mapper
public interface CropMapper extends BaseMapper<Crop> {
}
