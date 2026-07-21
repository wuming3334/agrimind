package com.agrimind.log.excel;

import cn.hutool.poi.excel.ExcelReader;
import cn.hutool.poi.excel.ExcelUtil;
import cn.hutool.poi.excel.ExcelWriter;
import com.agrimind.log.dto.LogImportResult;
import com.agrimind.log.entity.OperationLog;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * 日志 Excel 读写工具(Hutool POI)
 *
 * @author AgriMind
 */
public class LogExcelHandler {

    /** 13 列表头 */
    public static final String[] HEADERS = {
            "原始ID", "用户ID", "用户名", "角色", "模块", "操作",
            "方法", "URL", "状态", "错误信息", "IP", "耗时(毫秒)", "发生时间"
    };

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 导出 Excel 到 HTTP 响应
     * <p>
     * 显式传 true 创建 .xlsx(Excel 2007+)格式, 默认是 .xls
     */
    public static void export(List<OperationLog> logs, HttpServletResponse response) throws IOException {
        String filename = "operation_log_" +
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".xlsx";
        String encoded = URLEncoder.encode(filename, StandardCharsets.UTF_8).replace("+", "%20");

        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition", "attachment; filename=\"" + encoded + "\"");

        try (ExcelWriter writer = ExcelUtil.getWriter(true);
             OutputStream os = response.getOutputStream()) {
            // 表头
            writer.writeHeadRow(java.util.Arrays.asList(HEADERS));
            for (OperationLog log : logs) {
                writer.writeRow(java.util.Arrays.asList(
                        log.getId(),
                        log.getUserId(),
                        log.getUsername(),
                        log.getRole(),
                        log.getModule(),
                        log.getAction(),
                        log.getMethod(),
                        log.getUrl(),
                        log.getStatus(),
                        log.getErrorMsg(),
                        log.getIp(),
                        log.getDuration(),
                        log.getCreateTime() != null ? log.getCreateTime().format(FMT) : ""
                ));
            }
            writer.flush(os);
        }
    }

    /**
     * 从 Excel 解析日志(导入恢复)
     */
    public static List<OperationLog> parseForImport(MultipartFile file, LogImportResult result) {
        List<OperationLog> list = new ArrayList<>();
        try (InputStream in = file.getInputStream();
             ExcelReader reader = ExcelUtil.getReader(in)) {
            // 跳过表头行
            reader.read(0);
            List<List<Object>> rows = reader.read(1);
            result.setTotal(rows.size());
            for (int i = 0; i < rows.size(); i++) {
                List<Object> r = rows.get(i);
                int rowNum = i + 2; // 实际 Excel 行号(1 起始 + 1 表头)
                try {
                    OperationLog log = new OperationLog();
                    // A 原始ID
                    if (r.size() > 0 && r.get(0) != null && !r.get(0).toString().isBlank()) {
                        log.setId(toLong(r.get(0)));
                    }
                    // B 用户ID
                    if (r.size() > 1 && r.get(1) != null && !r.get(1).toString().isBlank()) {
                        log.setUserId(toLong(r.get(1)));
                    }
                    // C 用户名
                    if (r.size() > 2) log.setUsername(toStr(r.get(2)));
                    // D 角色
                    if (r.size() > 3) log.setRole(toStr(r.get(3)));
                    // E 模块(必填)
                    if (r.size() <= 4 || isBlank(r.get(4))) {
                        result.getFailed().add(new LogImportResult.FailedRow(rowNum, "缺少必填列:模块"));
                        continue;
                    }
                    log.setModule(toStr(r.get(4)));
                    // F 操作(必填)
                    if (r.size() <= 5 || isBlank(r.get(5))) {
                        result.getFailed().add(new LogImportResult.FailedRow(rowNum, "缺少必填列:操作"));
                        continue;
                    }
                    log.setAction(toStr(r.get(5)));
                    // G 方法(必填)
                    if (r.size() <= 6 || isBlank(r.get(6))) {
                        result.getFailed().add(new LogImportResult.FailedRow(rowNum, "缺少必填列:方法"));
                        continue;
                    }
                    log.setMethod(toStr(r.get(6)));
                    // H URL(必填)
                    if (r.size() <= 7 || isBlank(r.get(7))) {
                        result.getFailed().add(new LogImportResult.FailedRow(rowNum, "缺少必填列:URL"));
                        continue;
                    }
                    log.setUrl(toStr(r.get(7)));
                    // I 状态(必填)
                    if (r.size() <= 8 || isBlank(r.get(8))) {
                        result.getFailed().add(new LogImportResult.FailedRow(rowNum, "缺少必填列:状态"));
                        continue;
                    }
                    log.setStatus(toInt(r.get(8)));
                    // J 错误信息
                    if (r.size() > 9) log.setErrorMsg(toStr(r.get(9)));
                    // K IP
                    if (r.size() > 10) log.setIp(toStr(r.get(10)));
                    // L 耗时(必填)
                    if (r.size() <= 11 || isBlank(r.get(11))) {
                        result.getFailed().add(new LogImportResult.FailedRow(rowNum, "缺少必填列:耗时"));
                        continue;
                    }
                    log.setDuration(toInt(r.get(11)));
                    // M 发生时间(必填)
                    if (r.size() <= 12 || isBlank(r.get(12))) {
                        result.getFailed().add(new LogImportResult.FailedRow(rowNum, "缺少必填列:发生时间"));
                        continue;
                    }
                    log.setCreateTime(parseTime(toStr(r.get(12)), rowNum, result));
                    if (log.getCreateTime() == null) continue;

                    list.add(log);
                } catch (Exception ex) {
                    result.getFailed().add(new LogImportResult.FailedRow(rowNum, "解析失败:" + ex.getMessage()));
                }
            }
        } catch (IOException e) {
            throw new RuntimeException("读取 Excel 失败:" + e.getMessage(), e);
        }
        return list;
    }

    private static LocalDateTime parseTime(String s, int rowNum, LogImportResult result) {
        try {
            return LocalDateTime.parse(s, FMT);
        } catch (DateTimeParseException e) {
            result.getFailed().add(new LogImportResult.FailedRow(rowNum, "时间格式错误: " + s));
            return null;
        }
    }

    private static boolean isBlank(Object o) {
        return o == null || o.toString().isBlank();
    }

    private static Long toLong(Object o) {
        if (o == null) return null;
        String s = o.toString().trim();
        if (s.isEmpty()) return null;
        return Long.parseLong(s);
    }

    private static Integer toInt(Object o) {
        if (o == null) return null;
        String s = o.toString().trim();
        if (s.isEmpty()) return null;
        // 处理 1.0 这类数字
        if (s.endsWith(".0")) s = s.substring(0, s.length() - 2);
        return Integer.parseInt(s);
    }

    private static String toStr(Object o) {
        if (o == null) return null;
        String s = o.toString().trim();
        return s.isEmpty() ? null : s;
    }
}
