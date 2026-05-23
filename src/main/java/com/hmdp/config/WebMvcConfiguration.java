package com.hmdp.config;

import com.hmdp.interceptor.LoginInterceptor;
import com.hmdp.interceptor.RedisRefreshInterceptor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurationSupport;

import javax.annotation.Resource;


@Slf4j
@Component
public class WebMvcConfiguration extends WebMvcConfigurationSupport {

    @Resource
    private LoginInterceptor loginInterceptor;
    @Resource
    private RedisRefreshInterceptor redisRefreshInterceptor;

    @Override
    protected void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(loginInterceptor)
                .excludePathPatterns(
                        "/user/login",
                        "/user/code",
                        "/shop/**")
                .order(1);
        registry.addInterceptor(redisRefreshInterceptor)
                .addPathPatterns("/**")
                .order(0);
    }
}
