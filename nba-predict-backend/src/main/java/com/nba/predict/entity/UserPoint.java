package com.nba.predict.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;

/**
 * 用户积分汇总（表 user_point）
 */
@Data
@TableName("user_point")
public class UserPoint {

    @TableId(type = IdType.INPUT)
    private Long userId;

    private Integer points;

    private Integer totalPredict;

    private Integer hitCount;

    private LocalDate lastCheckin;

    private Integer checkinStreak;
}
