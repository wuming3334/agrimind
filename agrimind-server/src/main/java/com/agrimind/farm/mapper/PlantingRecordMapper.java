package com.agrimind.farm.mapper;

import com.agrimind.farm.dto.RecordVO;
import com.agrimind.farm.entity.PlantingRecord;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * 种植记录 Mapper
 *
 * @author AgriMind
 */
@Mapper
public interface PlantingRecordMapper extends BaseMapper<PlantingRecord> {

    /**
     * 分页查询(关联 crop_name, 按 userId 强制过滤防止越权)
     *
     * @param page     分页对象
     * @param userId   当前用户ID(必填, 用于越权防护)
     * @param farmId   农场ID(可空)
     * @param cropId   作物ID(可空)
     * @param keyword  模糊关键词(作物名/农场名/备注, 可空)
     * @param startDate 种植起始日(>=, 可空)
     * @param endDate   种植截止日(<=, 可空)
     * @param status   采收状态(pending/growing/harvested, all 或空表示不过滤)
     */
    IPage<RecordVO> selectPageWithCrop(Page<RecordVO> page,
                                       @Param("userId") Long userId,
                                       @Param("farmId") Long farmId,
                                       @Param("cropId") Long cropId,
                                       @Param("keyword") String keyword,
                                       @Param("startDate") LocalDate startDate,
                                       @Param("endDate") LocalDate endDate,
                                       @Param("status") String status);

    /**
     * 查询用户所有未采收的种植记录(关联 crop + farm), 按种植日期倒序
     */
    List<RecordVO> selectActiveByUser(@Param("userId") Long userId);
}
