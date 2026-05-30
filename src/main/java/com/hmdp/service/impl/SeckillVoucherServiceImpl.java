package com.hmdp.service.impl;

import com.hmdp.constant.ExceptionConstant;
import com.hmdp.constant.VoucherOrderConstant;
import com.hmdp.entity.SeckillVoucher;
import com.hmdp.entity.Voucher;
import com.hmdp.entity.VoucherOrder;
import com.hmdp.exception.VoucherOrderBussinessException;
import com.hmdp.mapper.SeckillVoucherMapper;
import com.hmdp.mapper.VoucherMapper;
import com.hmdp.mapper.VoucherOrderMapper;
import com.hmdp.service.ISeckillVoucherService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.utils.RedisConstants;
import com.hmdp.utils.RedisWorkers;
import com.hmdp.utils.UserHolder;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.aop.framework.AopContext;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.PostConstruct;
import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.concurrent.*;

/**
 * <p>
 * 秒杀优惠券表，与优惠券是一对一关系 服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2022-01-04
 */
@Service
@Slf4j
public class SeckillVoucherServiceImpl extends ServiceImpl<SeckillVoucherMapper, SeckillVoucher> implements ISeckillVoucherService {


    @Resource
    private SeckillVoucherMapper seckillVoucherMapper;

    @Resource
    private RedisWorkers redisWorkers;

    @Resource
    private VoucherMapper voucherMapper;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private RedissonClient redissonClient;

    @Resource
    private VoucherOrderMapper voucherOrderMapper;

    // 当前代理对象
    private ISeckillVoucherService proxy;

    // 阻塞队列
    private BlockingQueue<VoucherOrder> ORDER_BLOCKING_QUEUE = new ArrayBlockingQueue<>(1024*1024);

    // 线程池
    private ExecutorService EXECUTOR_SERVICE = Executors.newSingleThreadExecutor();

    // lua脚本加载
    private static final DefaultRedisScript<Long> SECKILL_SCRIPT;

    static {
        SECKILL_SCRIPT = new DefaultRedisScript<>();
        SECKILL_SCRIPT.setLocation(new ClassPathResource("seckill.lua"));
        SECKILL_SCRIPT.setResultType(Long.class);
    }


    /**
     * 初始化
     * 提交秒杀任务
     */
    @PostConstruct
    private void init(){
        EXECUTOR_SERVICE.submit(new SeckillVoucherRunnable());
    }

    /**
     * 秒杀优惠券
     * 任务处理
     */
    private class SeckillVoucherRunnable implements Runnable{
        @Override
        public void run() {
            while (true){
                try {
                    // 从阻塞队列取出订单
                    VoucherOrder voucherOrder = ORDER_BLOCKING_QUEUE.take();
                    log.info("从阻塞队列中取出订单");

                    /*// 获取优惠券
                    Voucher voucher = voucherMapper.selectById(voucherOrder.getVoucherId());
                    if(voucher.getBeginTime().isAfter(LocalDateTime.now())){
                        throw new VoucherOrderBussinessException(ExceptionConstant.NOT_STARTED);
                    }
                    if(voucher.getEndTime().isBefore(LocalDateTime.now())){
                        throw new VoucherOrderBussinessException(ExceptionConstant.ENDED);
                    }
                    if(voucher.getStock() <= 0){
                        throw new VoucherOrderBussinessException(ExceptionConstant.STOCK_NOT_ENOUGH);
                    }*/

                    // 创建订单，修改数据
                    proxy.createVoucherOrder(voucherOrder);
                    //createVoucherOrder(voucherOrder);


                } catch (InterruptedException e) {
                    throw new RuntimeException(e);
                }
            }
        }
    }

    /**
     *
     *
     * @param voucherOrder
     */
    @Transactional
    @Override
    public void createVoucherOrder(VoucherOrder voucherOrder) {

        // 获取分布式锁
        RLock rLock = redissonClient.getLock(RedisConstants.LOCK_ORDER_KEY);
        try {
            // 实现一人一单

            // 加锁
            boolean lock = rLock.tryLock();
            if(!lock){
                throw new VoucherOrderBussinessException(ExceptionConstant.REPEAT_BUY);
            }

            // 获取数据库的订单
            VoucherOrder orderDB = voucherOrderMapper.get(voucherOrder);
            if(orderDB != null){
                throw new VoucherOrderBussinessException(ExceptionConstant.REPEAT_BUY);
            }

            // 扣除库存
            boolean success = seckillVoucherMapper.updateStockById(voucherOrder.getVoucherId());
            if(!success){
                throw new VoucherOrderBussinessException(ExceptionConstant.STOCK_NOT_ENOUGH);
            }

            // 创建订单
            voucherOrderMapper.save(voucherOrder);
        } finally {
            // 解锁
            rLock.unlock();
        }
    }


    /**
     * 保存秒杀优惠券
     * @param voucherId
     */
    @Override
    public Long saveSeckillVoucher(Long voucherId) {

        Long userId = UserHolder.getUser().getId();

        Long result = stringRedisTemplate.execute(
                SECKILL_SCRIPT,
                Collections.emptyList(),
                voucherId.toString(), userId.toString()
        );

        if(result == 1L){
            throw new VoucherOrderBussinessException(ExceptionConstant.STOCK_NOT_ENOUGH);
        }else if(result == 2L){
            throw new VoucherOrderBussinessException(ExceptionConstant.REPEAT_BUY);
        }

        VoucherOrder voucherOrder = VoucherOrder.builder()
                .userId(userId)
                .id(redisWorkers.nextId(VoucherOrderConstant.VOUCHER_ORDER))
                .voucherId(voucherId)
                .build();

        // 获取代理对象
        proxy = (ISeckillVoucherService) AopContext.currentProxy();

        // 交给阻塞队列处理
        ORDER_BLOCKING_QUEUE.add(voucherOrder);



        return voucherOrder.getId();
    }
}
