package com.hmdp.service;

import com.hmdp.entity.SeckillVoucher;
import com.baomidou.mybatisplus.extension.service.IService;
import com.hmdp.entity.VoucherOrder;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 秒杀优惠券表，与优惠券是一对一关系 服务类
 * </p>
 *
 * @author 虎哥
 * @since 2022-01-04
 */
public interface ISeckillVoucherService extends IService<SeckillVoucher> {

    /**
     *
     * 创建秒杀订单
     * @param voucherOrder
     */
    void createVoucherOrder(VoucherOrder voucherOrder);

    /**
     *
     * 保存秒杀优惠券
     * @param voucherId
     */
    Long saveSeckillVoucher(Long voucherId);
}
