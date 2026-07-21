package com.agrimind.common.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * 批量操作响应(通用)
 *
 * @author AgriMind
 */
@Data
public class BatchOperationResult {

    /** 成功条数 */
    private Integer success = 0;
    /** 失败明细 */
    private List<FailedItem> failed = new ArrayList<>();

    public static BatchOperationResult of() {
        return new BatchOperationResult();
    }

    public void addSuccess() {
        this.success = (this.success == null ? 0 : this.success) + 1;
    }

    public void addFailure(Long id, String reason) {
        if (this.failed == null) this.failed = new ArrayList<>();
        this.failed.add(new FailedItem(id, reason));
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class FailedItem {
        private Long id;
        private String reason;
    }
}
