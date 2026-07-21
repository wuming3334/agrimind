package com.agrimind.statistics.mapper;

import com.agrimind.statistics.vo.AreaStatVO;
import com.agrimind.statistics.vo.YieldStatVO;
import com.agrimind.statistics.vo.YieldTrendVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 统计查询 Mapper
 *
 * @author AgriMind
 */
@Mapper
public interface StatisticsMapper {

    /**
     * 按作物聚合产量
     * 优先用 actual_yield, 若为空用 expected_yield * 0.8 估算
     */
    List<YieldStatVO> yieldByCrop(@Param("userId") Long userId, @Param("farmId") Long farmId);

    /**
     * 按作物聚合种植面积
     */
    List<AreaStatVO> areaByCrop(@Param("userId") Long userId, @Param("farmId") Long farmId);

    /**
     * 近 N 月产量趋势(按种植时间月份聚合)
     */
    List<YieldTrendVO> yieldTrend(@Param("userId") Long userId, @Param("months") int months);

    /**
     * 产量 Top N 作物
     */
    List<YieldStatVO> yieldTop(@Param("userId") Long userId, @Param("limit") int limit);
}
