package com.agrimind.statistics.vo;

import lombok.Data;

import java.util.List;

/**
 * 仪表盘聚合视图对象(一次请求返回多个指标)
 *
 * @author AgriMind
 */
@Data
public class DashboardSummaryVO {

    /** 农场总数 */
    private Long farmCount;
    /** 作物总数 */
    private Long cropCount;
    /** 种植记录总数 */
    private Long recordCount;
    /** 会话总数 */
    private Long sessionCount;

    /** 近 6 个月产量趋势 */
    private List<YieldTrendVO> yieldTrend;
    /** 产量 Top 作物 */
    private List<YieldStatVO> yieldTop;
    /** 最近 3 条对话 */
    private List<RecentSessionVO> recentSessions;

    @Data
    public static class RecentSessionVO {
        private Long id;
        private String title;
        private java.time.LocalDateTime updateTime;
    }
}
