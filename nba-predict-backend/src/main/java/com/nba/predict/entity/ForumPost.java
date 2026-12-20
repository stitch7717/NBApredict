package com.nba.predict.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 论坛帖子（表 forum_post）
 */
@Data
@TableName("forum_post")
public class ForumPost {

    @TableId(type = IdType.AUTO)
    private Long postId;

    private Long userId;

    private String title;

    private String content;

    /** JSON 数组字符串，例如 ["/api/uploads/forum/20261220/xxx.jpg"] */
    private String imageUrls;

    private Integer viewCount;

    private Integer likeCount;

    private Integer commentCount;

    private LocalDateTime createTime;

    @TableField("is_deleted")
    private Integer isDeleted;
}
