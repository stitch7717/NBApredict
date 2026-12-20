package com.nba.predict.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 球员评分（表 player_rating，UNIQUE(user_id, game_id, player_id)）
 */
@Data
@TableName("player_rating")
public class PlayerRating {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long gameId;

    private Long playerId;

    /** 星级评分 0.5~5.0，可选半星 */
    private BigDecimal stars;

    /** 折算分 0~10，score = stars × 2 */
    private BigDecimal score;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
