package dev.omni.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * WebConfig类配置了Spring MVC的相关设置，主要是为了允许前端开发服务器（如Vite）访问后端API接口。
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    /**
     * 配置CORS，允许来自前端开发服务器的请求访问API接口
     * @param registry CORS映射注册器
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins("http://localhost:5173", "http://127.0.0.1:5173")
                .allowedMethods("GET", "POST", "DELETE", "OPTIONS")
                .allowedHeaders("*");
    }
}
