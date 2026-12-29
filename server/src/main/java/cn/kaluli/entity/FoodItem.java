package cn.kaluli.entity;

import java.math.BigDecimal;

/**
 * 一顿饭中保存在 food_items 数组内的食物明细。
 *
 * @param name 食物名称
 * @param weight 重量，单位为克，未知时为空
 * @param calories 单项热量，单位为千卡，未知时为空
 */
public record FoodItem(String name, BigDecimal weight, BigDecimal calories) {}
