package com.nba.predict.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 积分流水（表 point_log）
 */
@Data
@TableName("point_log")
public class PointLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    /** 积分变化值（正数增加，负数扣减） */
    private Integer changeAmount;

    /** CHECKIN | PREDICT_HIT | PREDICT_MISS */
    private String reason;

    /** 关联记录ID（如 user_prediction.id） */
    private Long refId;

    private LocalDateTime createTime;
}
