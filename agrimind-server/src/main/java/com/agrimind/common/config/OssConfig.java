package com.agrimind.common.config;

import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import jakarta.annotation.PreDestroy;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 阿里云 OSS 配置
 *
 * @author AgriMind
 */
@Slf4j
@Configuration
@ConfigurationProperties(prefix = "agrimind.oss")
public class OssConfig {

    private boolean enabled;
    private String endpoint;
    private String accessKeyId;
    private String accessKeySecret;
    private String bucketName;
    private String dirPrefix;
    private String customDomain;

    @Bean
    @ConditionalOnProperty(prefix = "agrimind.oss", name = "enabled", havingValue = "true")
    public OSS ossClient() {
        OSS oss = new OSSClientBuilder()
                .build(getEndpoint(), getAccessKeyId(), getAccessKeySecret());
        log.info("[OSS] 客户端初始化完成 endpoint={}, bucket={}", getEndpoint(), getBucketName());
        return oss;
    }

    @Bean
    public OssShutdownHook ossShutdownHook(OSS ossClient) {
        return new OssShutdownHook(ossClient, this);
    }

    /**
     * 关闭钩子,应用退出时关闭 OSS 连接
     */
    @Slf4j
    public static class OssShutdownHook {
        private final OSS oss;
        private final OssConfig config;

        public OssShutdownHook(OSS oss, OssConfig config) {
            this.oss = oss;
            this.config = config;
        }

        @PreDestroy
        public void shutdown() {
            if (oss != null) {
                try {
                    oss.shutdown();
                    log.info("[OSS] 客户端已关闭 bucket={}", config.getBucketName());
                } catch (Exception e) {
                    log.warn("[OSS] 关闭客户端异常: {}", e.getMessage());
                }
            }
        }
    }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getEndpoint() { return endpoint; }
    public void setEndpoint(String endpoint) { this.endpoint = endpoint; }
    public String getAccessKeyId() { return accessKeyId; }
    public void setAccessKeyId(String accessKeyId) { this.accessKeyId = accessKeyId; }
    public String getAccessKeySecret() { return accessKeySecret; }
    public void setAccessKeySecret(String accessKeySecret) { this.accessKeySecret = accessKeySecret; }
    public String getBucketName() { return bucketName; }
    public void setBucketName(String bucketName) { this.bucketName = bucketName; }
    public String getDirPrefix() { return dirPrefix; }
    public void setDirPrefix(String dirPrefix) { this.dirPrefix = dirPrefix; }
    public String getCustomDomain() { return customDomain; }
    public void setCustomDomain(String customDomain) { this.customDomain = customDomain; }
}
