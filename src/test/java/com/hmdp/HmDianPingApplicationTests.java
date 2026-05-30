package com.hmdp;

import com.hmdp.mapper.ShopMapper;
import com.hmdp.service.IShopService;
import com.hmdp.utils.RedisConstants;
import com.hmdp.utils.RedisUtil;
import com.hmdp.utils.RedisWorkers;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import javax.annotation.Resource;

@SpringBootTest
class HmDianPingApplicationTests {

    @Resource
    private RedisUtil redisUtil;

    @Resource
    private ShopMapper shopMapper;

    @Resource
    private RedisWorkers redisWorkers;

    @Test
    void myTest(){

        redisUtil.setWithLogicExpire(RedisConstants.CACHE_SHOP_KEY,1L,shopMapper.getById(1L),100L);
    }

    @Test
    void testNextId(){
        System.out.println(redisWorkers.nextId("test"));

    }


}
