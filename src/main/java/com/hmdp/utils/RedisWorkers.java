package com.hmdp.utils;


import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/**
 *
 * 用于根据redis创建全局唯一id
 */
@Component
public class RedisWorkers {

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    private final static Long DEFAULT_TIME = 1640995200L;

    private final static int COUNT_BITS = 32;


    /**
     *
     * 生成全局唯一id
     * @param keyPrefix
     * @return
     */
    public Long nextId(String keyPrefix) {
        // 生成时间戳
        LocalDateTime now = LocalDateTime.now();
        Long nowSeconds = now.toEpochSecond(ZoneOffset.UTC);
        Long timestamp = nowSeconds - DEFAULT_TIME;

        String timeFormate = now.format(DateTimeFormatter.ofPattern("yyyy:MM:dd"));
        Long id = stringRedisTemplate.opsForValue().increment("inc:" + keyPrefix + ":" + timeFormate, 1L);

        return timestamp<<COUNT_BITS | id;
    }
}
