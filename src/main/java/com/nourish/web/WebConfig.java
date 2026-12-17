package com.nourish.web;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * CORS: a browser only lets a web page call another site if that site says it is allowed.
 * The phone app does not need this, but the Expo web build does during development.
 * Python allowed every origin, method and header, so this does too.
 *
 * TODO before a real deployment: allow only the real app origin.
 */
@Configuration
class WebConfig implements WebMvcConfigurer {

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**").allowedOrigins("*").allowedMethods("*").allowedHeaders("*");
    }
}
