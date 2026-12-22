
package com.vn.financemanage.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.file.Paths;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Value("${app.upload.dir}")
    private String uploadDir;

    @Value("${app.category.upload.dir}")
    private String categoryUploadDir;

    @Override
    public void addResourceHandlers(
            ResourceHandlerRegistry registry) {

        // Hiển thị ảnh avatar
        String uploadLocation =
                Paths.get(uploadDir)
                        .toAbsolutePath()
                        .normalize()
                        .toUri()
                        .toString();

        registry.addResourceHandler("/uploads/avatars/**")
                .addResourceLocations(uploadLocation);

        // Hiển thị ảnh danh mục
        String categoryUploadLocation =
                Paths.get(categoryUploadDir)
                        .toAbsolutePath()
                        .normalize()
                        .toUri()
                        .toString();

        registry.addResourceHandler("/uploads/categories/**")
                .addResourceLocations(categoryUploadLocation);
    }

    // Cấu hình WebClient cho Gemini API
    @Bean
    public WebClient.Builder webClientBuilder() {
        return WebClient.builder();
    }
    @Bean
    public ObjectMapper objectMapper() {
        return new ObjectMapper();
    }
}
