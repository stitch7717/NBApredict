package com.nba.predict.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户预测记录（表 user_prediction，UNIQUE(user_id, game_id)）
 */
@Data
@TableName("user_prediction")
public class UserPrediction {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long gameId;

    /** HOME | AWAY */
    private String pick;

    /** PENDING | HIT | MISS */
    private String result;

    /** 结算后写入 +10 / -10 */
    private Integer pointsChange;

    private LocalDateTime createTime;

    private LocalDateTime settleTime;
}
