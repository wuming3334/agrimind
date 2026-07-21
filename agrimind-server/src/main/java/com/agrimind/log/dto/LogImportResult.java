package com.agrimind.log.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * 日志 Excel 导入结果
 *
 * @author AgriMind
 */
@Data
public class LogImportResult {

    /** Excel 解析的总行数 */
    private Integer total = 0;
    /** 新插入条数 */
    private Integer inserted = 0;
    /** 更新条数(UPSERT) */
    private Integer updated = 0;
    /** 失败的行明细 */
    private List<FailedRow> failed = new ArrayList<>();

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class FailedRow {
        private Integer row;
        private String reason;
    }
}
