package com.hmdp.mapper;

import com.hmdp.entity.VoucherOrder;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
public interface VoucherOrderMapper extends BaseMapper<VoucherOrder> {

    /**
     * 根据用户id和优惠券id查询订单
     * @param voucherOrder
     * @return
     */
    VoucherOrder get(VoucherOrder voucherOrder);

    /**
     *
     * 保存订单
     * @param voucherOrder
     */
    void save(VoucherOrder voucherOrder);
}
