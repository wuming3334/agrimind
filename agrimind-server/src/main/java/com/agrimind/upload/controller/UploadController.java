package com.agrimind.upload.controller;

import com.agrimind.common.result.Result;
import com.agrimind.common.utils.FileUploadUtil;
import com.agrimind.log.aspect.OperationLog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.Map;

/**
 * 文件上传接口
 *
 * @author AgriMind
 */
@Tag(name = "upload", description = "文件上传")
@RestController
@RequestMapping("/api/upload")
@RequiredArgsConstructor
public class UploadController {

    private final FileUploadUtil fileUploadUtil;

    @Operation(summary = "上传图片")
    @OperationLog("上传图片")
    @PostMapping("/image")
    public Result<Map<String, String>> uploadImage(@RequestParam("file") MultipartFile file) {
        String url = fileUploadUtil.uploadImage(file);
        Map<String, String> data = new HashMap<>();
        data.put("url", url);
        return Result.success("上传成功", data);
    }

    @Operation(summary = "上传音频(支持 mp3/wav/m4a/webm/ogg/amr)")
    @OperationLog("上传音频")
    @PostMapping("/audio")
    public Result<Map<String, String>> uploadAudio(@RequestParam("file") MultipartFile file) {
        String url = fileUploadUtil.uploadAudio(file);
        Map<String, String> data = new HashMap<>();
        data.put("url", url);
        return Result.success("上传成功", data);
    }
}
