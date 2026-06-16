package dev.omni.config;

import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * OmniProperties 定义应用程序的配置属性，包括：
 * <ul>
 *   <li>根目录</li>
 *   <li>是否允许写入</li>
 *   <li>最大迭代次数</li>
 *   <li>GLM 模型的相关配置</li>
 * </ul>
 *
 * @param rootDir 根目录
 * @param allowWrites 是否允许写入
 * @param maxIterations 最大迭代次数
 * @param glm GLM 模型的相关配置
 */
@ConfigurationProperties(prefix = "omni")  // 读取配置文件中以 "omni" 开头的属性
public record OmniProperties(
        Path rootDir,
        boolean allowWrites,
        int maxIterations,
        Glm glm
) {
    public OmniProperties {
        rootDir = rootDir == null ? Path.of(".") : rootDir.toAbsolutePath().normalize();
        maxIterations = maxIterations < 1 ? 8 : maxIterations;
        glm = glm == null ? new Glm(null, "", "", null) : glm;
    }

    public record Glm(
            URI baseUrl,
            String apiKey,
            String model,
            Duration timeout
    ) {
        public Glm {
            baseUrl = baseUrl == null
                    ? URI.create("https://open.bigmodel.cn/api/paas/v4")
                    : baseUrl;
            apiKey = apiKey == null ? "" : apiKey.trim();
            model = model == null || model.isBlank() ? "glm-5.1" : model.trim();
            timeout = timeout == null || timeout.isNegative() || timeout.isZero()
                    ? Duration.ofSeconds(60)
                    : timeout;
        }

        public boolean configured() {
            return !apiKey.isBlank();
        }
    }
}
