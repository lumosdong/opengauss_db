package com.hmdp.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 映射 /imgs/** 到 D:/hmDianPing/imgs/
        registry.addResourceHandler("/imgs/**")
                .addResourceLocations("file:D:/hmDianPing/imgs/");
    }
}
