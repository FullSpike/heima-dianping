package com.hmdp.service.impl;

import com.hmdp.constant.ExceptionConstant;
import com.hmdp.entity.Shop;
import com.hmdp.exception.ShopException;
import com.hmdp.mapper.ShopMapper;
import com.hmdp.service.IShopService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.utils.RedisConstants;
import com.hmdp.utils.RedisUtil;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.io.Serializable;
import java.util.concurrent.TimeUnit;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@Service
public class ShopServiceImpl extends ServiceImpl<ShopMapper, Shop> implements IShopService {

    @Resource
    private RedisUtil redisUtil;

    @Override
    public Shop getById(Serializable id) {
        // 缓存穿透
        /*Shop shop = redisUtil.queryWithPassThrough(
                RedisConstants.CACHE_SHOP_KEY,
                id,
                Shop.class,
                super::getById,
                RedisConstants.CACHE_SHOP_TTL,
                TimeUnit.MINUTES
        );*/

        // 缓存击穿,热点key要先预热
        Shop shop = redisUtil.queryWithLogicExpire(
                RedisConstants.CACHE_SHOP_KEY,
                id,
                Shop.class,
                super::getById,
                RedisConstants.CACHE_SHOP_TTL,
                TimeUnit.SECONDS
        );

        if(shop == null) {
            throw new ShopException(ExceptionConstant.SHOP_NOT_FOUND);
        }
        return shop;
    }
}
