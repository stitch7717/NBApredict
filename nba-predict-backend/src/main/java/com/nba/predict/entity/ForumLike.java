package com.nba.predict.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 论坛点赞（表 forum_like，UNIQUE(user_id, target_type, target_id) 防重复）
 */
@Data
@TableName("forum_like")
public class ForumLike {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    /** POST | COMMENT */
    private String targetType;

    private Long targetId;

    private LocalDateTime createTime;
}
