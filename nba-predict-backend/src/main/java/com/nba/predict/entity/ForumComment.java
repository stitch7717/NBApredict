package com.nba.predict.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 论坛评论（表 forum_comment，parent_id 支持二级回复）
 */
@Data
@TableName("forum_comment")
public class ForumComment {

    @TableId(type = IdType.AUTO)
    private Long commentId;

    private Long postId;

    private Long userId;

    /** 父评论ID，null 为一级评论 */
    private Long parentId;

    private String content;

    private Integer likeCount;

    private LocalDateTime createTime;

    @TableField("is_deleted")
    private Integer isDeleted;
}
