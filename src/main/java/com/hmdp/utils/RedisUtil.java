package com.hmdp.utils;


import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONString;
import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * 缓存工具类
 *
 */
@Component
@Slf4j
public class RedisUtil {

    @Resource
    private  StringRedisTemplate stringRedisTemplate;


    private static final ExecutorService CACHE_REBUILD_EXECUTOR = Executors.newFixedThreadPool(10);


    /**
    * s用于缓存穿透的设置缓存的方法
     *
     * @param prefixKey
     * @param id
     * @param value
     * @param time
     * @param unit
     */
    public void setWithPassThough(String prefixKey, Long id, String value, Long time, TimeUnit unit){
        String key = prefixKey + id;

        // 设置缓存
        stringRedisTemplate.opsForValue().set(key, value, time, unit);

    }

    /**
     * 用于缓存击穿的设置缓存的方法
     *
     * @param prefixKey
     * @param id
     * @param value
     * @param second
     */
    public  void setWithLogicExpire(String prefixKey, Long id, Object value, Long second){
        String key = prefixKey + id;

        // 转换为redisdata
        RedisData redisData = RedisData.builder()
                .data(value)
                .expireTime(LocalDateTime.now().plusSeconds(second))
                .build();

        // 设置缓存
        stringRedisTemplate.opsForValue().set(key, JSONUtil.toJsonStr(redisData));

    }


    /**
    * c重建redis缓存穿透的方法
     *
     * @param prefixKey
     * @param id
     * @param type
     * @param dbQuery
     * @param time
     * @param unit
     * @return
     * @param <R>
     * @param <Id>
     */
    public <R,Id> R queryWithPassThrough (
            String prefixKey, Id id, Class<R> type, Function<Id,R> dbQuery, Long time ,TimeUnit unit){
        String key = prefixKey + id;

        // 从缓存中获取
        String value = stringRedisTemplate.opsForValue().get(key);
        if(StrUtil.isNotBlank(value)){
            return JSONUtil.toBean(value, type);
        }

        // 缓存空值，即‘’
        if(value != null){
            return null;
        }

        // 数据库查询
        R r= dbQuery.apply(id);
        if(r != null){
            // 缓存结果
            String json = JSONUtil.toJsonStr(r);
            setWithPassThough(prefixKey, (Long) id, json, time, unit);
            return r;
        }

        // 缓存空值
        setWithPassThough(prefixKey, (Long) id, "", RedisConstants.CACHE_NULL_TTL, TimeUnit.MINUTES);
        return null;
    }

    public <R,Id> R queryWithLogicExpire (
            String prefixKey, Id id, Class<R> type, Function<Id,R> dbQuery, Long time, TimeUnit unit){
        String key = prefixKey + id;

        // 从缓存中获取
        String json = stringRedisTemplate.opsForValue().get(key);

        if(StrUtil.isBlank(json)) {
            return null;
        }

        // 获取R
        RedisData redisData = JSONUtil.toBean(json, RedisData.class);
        R r = JSONUtil.toBean((JSONObject) redisData.getData(), type);
        LocalDateTime expireTime = redisData.getExpireTime();

        // 判断是否过期
        if(expireTime.isAfter(LocalDateTime.now())){
            return r;
        }

        // 开始重建缓存
        String lockKey = RedisConstants.LOCK_SHOP_KEY + id;
        boolean isLock = tryLock(lockKey);
        if (isLock){
            // 6.3.成功，开启独立线程，实现缓存重建
            CACHE_REBUILD_EXECUTOR.submit(() -> {
                try {
                    // 查询数据库
                    R newR = dbQuery.apply(id);
                    // 重建缓存
                    setWithLogicExpire(prefixKey, (Long) id, newR, unit.toSeconds(time));
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }finally {
                    // 释放锁
                    unlock(lockKey);
                }
            });
        }
        return r;
    }

    private boolean tryLock(String key){
        Boolean flag = stringRedisTemplate.opsForValue().setIfAbsent(key, "1", RedisConstants.LOCK_SHOP_TTL, TimeUnit.SECONDS);
        return Boolean.TRUE.equals(flag);
    }

    private void unlock(String key){
        stringRedisTemplate.opsForValue().getAndDelete(key);
    }

}


