package com.agrimind.common.utils;

import com.agrimind.common.config.OssConfig;
import com.agrimind.common.exception.BusinessException;
import com.agrimind.common.result.ResultCode;
import com.aliyun.oss.OSS;
import com.aliyun.oss.model.CannedAccessControlList;
import com.aliyun.oss.model.ObjectMetadata;
import com.aliyun.oss.model.PutObjectRequest;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * 文件上传工具类
 * <p>
 * 优先使用阿里云 OSS 上传;OSS 未启用或失败时回退到本地存储。
 * </p>
 *
 * @author AgriMind
 */
@Slf4j
@Component
public class FileUploadUtil {

    @Value("${agrimind.upload.path}")
    private String basePath;

    @Value("${agrimind.upload.url-prefix}")
    private String urlPrefix;

    @Value("${agrimind.upload.image-max-size}")
    private long imageMaxMb;

    @Value("${agrimind.upload.allowed-types}")
    private String allowedTypes;

    @Value("${agrimind.upload.audio-max-size}")
    private long audioMaxMb;

    @Value("${agrimind.upload.audio-allowed-types}")
    private String audioAllowedTypes;

    @Autowired(required = false)
    private OSS ossClient;

    @Autowired(required = false)
    private OssConfig ossConfig;

    /** 本地存储根目录(启动时解析为绝对路径,避免 Tomcat 临时工作目录问题) */
    private File localBaseDir;

    @PostConstruct
    public void init() {
        // 把相对路径解析为绝对路径,规避 transferTo 时相对路径被 Tomcat 工作目录错乱解析
        localBaseDir = new File(basePath).getAbsoluteFile();
        if (!localBaseDir.exists() && !localBaseDir.mkdirs()) {
            log.warn("[FileUploadUtil] 创建本地上传根目录失败: {}", localBaseDir.getAbsolutePath());
        }
        log.info("[FileUploadUtil] 本地上传根目录: {}", localBaseDir.getAbsolutePath());
        if (ossClient != null && ossConfig != null && ossConfig.isEnabled()) {
            log.info("[FileUploadUtil] OSS 启用: endpoint={}, bucket={}, dirPrefix={}",
                    ossConfig.getEndpoint(), ossConfig.getBucketName(), ossConfig.getDirPrefix());
        } else {
            log.info("[FileUploadUtil] OSS 未启用,使用本地存储");
        }
    }

    /**
     * 上传图片
     *
     * @return 可访问 URL(OSS 模式为完整 https URL,本地模式为相对路径)
     */
    public String uploadImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请选择要上传的文件");
        }

        // 校验大小
        long maxBytes = imageMaxMb * 1024 * 1024;
        if (file.getSize() > maxBytes) {
            throw new BusinessException(ResultCode.FILE_TOO_LARGE);
        }

        // 校验后缀
        String original = file.getOriginalFilename();
        String ext = getExtension(original).toLowerCase();
        Set<String> allowed = new HashSet<>(Arrays.asList(allowedTypes.split(",")));
        if (!allowed.contains(ext)) {
            throw new BusinessException(ResultCode.FILE_TYPE_NOT_ALLOWED);
        }

        // 优先 OSS,失败回退本地
        if (ossClient != null && ossConfig != null && ossConfig.isEnabled()) {
            try {
                return uploadToOss(file, ext);
            } catch (Exception e) {
                // 打印完整异常类型和消息,便于诊断(NoSuchBucket/AccessDenied/SocketTimeout 等)
                log.error("[OSS 上传失败,回退本地] type={}, msg={}",
                        e.getClass().getName(), e.getMessage(), e);
            }
        }
        return uploadToLocal(file, ext);
    }

    /**
     * 上传到阿里云 OSS
     */
    private String uploadToOss(MultipartFile file, String ext) throws IOException {
        String dateDir = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
        String fileName = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        // 对象 key: dir-prefix/yyyy/MM/dd/uuid.ext
        String prefix = ossConfig.getDirPrefix() == null ? "" : ossConfig.getDirPrefix();
        if (!prefix.isEmpty() && !prefix.endsWith("/")) {
            prefix = prefix + "/";
        }
        String objectKey = prefix + dateDir + "/" + fileName;

        ObjectMetadata metadata = new ObjectMetadata();
        metadata.setContentLength(file.getSize());
        metadata.setContentType(file.getContentType());
        metadata.setCacheControl("max-age=31536000, public");

        PutObjectRequest request = new PutObjectRequest(
                ossConfig.getBucketName(),
                objectKey,
                file.getInputStream(),
                metadata);
        ossClient.putObject(request);
        // 公开读,这样返回的 URL 可直接访问
        try {
            ossClient.setObjectAcl(ossConfig.getBucketName(), objectKey, CannedAccessControlList.PublicRead);
        } catch (Exception e) {
            // 部分 bucket 禁止修改 ACL(已默认公开),忽略
            log.warn("[OSS] 设置 PublicRead ACL 失败(忽略): {}", e.getMessage());
        }

        // 拼接访问 URL
        String url = buildOssUrl(objectKey);
        log.info("[OSS 上传成功] {} -> {}", file.getOriginalFilename(), url);
        return url;
    }

    /**
     * 拼接 OSS 访问 URL
     */
    private String buildOssUrl(String objectKey) {
        String domain = ossConfig.getCustomDomain();
        if (domain != null && !domain.isBlank()) {
            String d = domain.endsWith("/") ? domain.substring(0, domain.length() - 1) : domain;
            return d + "/" + objectKey;
        }
        // 默认格式: https://{bucket}.{endpoint}/{key}
        return "https://" + ossConfig.getBucketName() + "." + ossConfig.getEndpoint() + "/" + objectKey;
    }

    /**
     * 回退:上传到本地磁盘
     * <p>使用绝对路径 + Files.copy,避免 Tomcat 临时工作目录与 transferTo 解析冲突。</p>
     */
    private String uploadToLocal(MultipartFile file, String ext) {
        String dateDir = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
        File dir = new File(localBaseDir, dateDir);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new BusinessException(ResultCode.INTERNAL_ERROR, "创建上传目录失败: " + dir.getAbsolutePath());
        }

        String fileName = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        File dest = new File(dir, fileName);

        try {
            // 用 Files.copy 替代 transferTo,避免相对路径被 Tomcat 解析到 work 目录
            Files.copy(file.getInputStream(), dest.toPath(), StandardCopyOption.REPLACE_EXISTING);
            log.info("[本地上传] {} -> {}", file.getOriginalFilename(), dest.getAbsolutePath());
        } catch (IOException e) {
            log.error("[本地上传失败] dest={}", dest.getAbsolutePath(), e);
            throw new BusinessException(ResultCode.INTERNAL_ERROR, "文件上传失败: " + e.getMessage());
        }

        String prefix = urlPrefix.endsWith("/") ? urlPrefix.substring(0, urlPrefix.length() - 1) : urlPrefix;
        return prefix + "/" + dateDir + "/" + fileName;
    }

    private String getExtension(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "";
        }
        return filename.substring(filename.lastIndexOf('.') + 1);
    }

    /**
     * 上传音频文件(支持 mp3/wav/m4a/webm/ogg/amr)
     * <p>复用 OSS / 本地存储逻辑, 与图片一致</p>
     */
    public String uploadAudio(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请选择要上传的音频");
        }
        long maxBytes = audioMaxMb * 1024 * 1024;
        if (file.getSize() > maxBytes) {
            throw new BusinessException(ResultCode.FILE_TOO_LARGE);
        }
        String original = file.getOriginalFilename();
        String ext = getExtension(original).toLowerCase();
        Set<String> allowed = new HashSet<>(Arrays.asList(audioAllowedTypes.split(",")));
        if (!allowed.contains(ext)) {
            throw new BusinessException(ResultCode.FILE_TYPE_NOT_ALLOWED);
        }
        if (ossClient != null && ossConfig != null && ossConfig.isEnabled()) {
            try {
                return uploadToOss(file, ext);
            } catch (Exception e) {
                log.error("[OSS 音频上传失败,回退本地] type={}, msg={}",
                        e.getClass().getName(), e.getMessage(), e);
            }
        }
        return uploadToLocal(file, ext);
    }
}
