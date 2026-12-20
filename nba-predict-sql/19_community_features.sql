-- ============================================================
-- 19. 社区与用户体系扩展表（论坛 / 用户预测 / 球员评分 / 积分 / 关注）
-- 对应：开题报告「应用功能模块与用户体系」、论文表 4.10–4.16 与 5.5–5.7
-- 执行前：动库前必须先 mysqldump
-- 用法：mysql -u root -p nba_predict < nba-predict-sql/19_community_features.sql
-- 说明：本脚本可重复执行（CREATE TABLE IF NOT EXISTS + 条件加列）
-- ============================================================

SET NAMES utf8mb4;

-- ------------------------------------------------------------
-- 0. sys_user.status 账号状态（1 正常 / 0 禁用）—— 幂等加列
-- ------------------------------------------------------------
SET @has_status := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'sys_user'
      AND COLUMN_NAME = 'status'
);
SET @ddl_status := IF(
    @has_status = 0,
    'ALTER TABLE sys_user ADD COLUMN status TINYINT NOT NULL DEFAULT 1 COMMENT ''账号状态：1正常 0禁用'' AFTER role',
    'SELECT ''sys_user.status already exists'' AS info'
);
PREPARE stmt_status FROM @ddl_status;
EXECUTE stmt_status;
DEALLOCATE PREPARE stmt_status;

-- ------------------------------------------------------------
-- 1. 论坛帖子表（论文表 4.10）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS forum_post (
    post_id        BIGINT       NOT NULL AUTO_INCREMENT COMMENT '帖子ID',
    user_id        BIGINT       NOT NULL COMMENT '发帖用户ID',
    title          VARCHAR(200) NOT NULL COMMENT '帖子标题',
    content        TEXT         NOT NULL COMMENT '帖子正文',
    image_urls     JSON         NULL COMMENT '图片路径数组，支持多图',
    view_count     INT          NOT NULL DEFAULT 0 COMMENT '浏览量',
    like_count     INT          NOT NULL DEFAULT 0 COMMENT '点赞数',
    comment_count  INT          NOT NULL DEFAULT 0 COMMENT '评论数',
    create_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发布时间',
    is_deleted     TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除标志',
    PRIMARY KEY (post_id),
    KEY idx_forum_post_user (user_id),
    KEY idx_forum_post_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='论坛帖子';

-- ------------------------------------------------------------
-- 2. 论坛评论表（论文表 4.11，parent_id 支持二级回复）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS forum_comment (
    comment_id  BIGINT     NOT NULL AUTO_INCREMENT COMMENT '评论ID',
    post_id     BIGINT     NOT NULL COMMENT '所属帖子ID',
    user_id     BIGINT     NOT NULL COMMENT '评论用户ID',
    parent_id   BIGINT     NULL COMMENT '父评论ID，二级回复',
    content     TEXT       NOT NULL COMMENT '评论内容（支持 emoji）',
    like_count  INT        NOT NULL DEFAULT 0 COMMENT '点赞数',
    create_time DATETIME   NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '评论时间',
    is_deleted  TINYINT(1) NOT NULL DEFAULT 0 COMMENT '逻辑删除标志',
    PRIMARY KEY (comment_id),
    KEY idx_forum_comment_post (post_id),
    KEY idx_forum_comment_parent (parent_id),
    KEY idx_forum_comment_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='论坛评论';

-- ------------------------------------------------------------
-- 3. 论坛点赞表（论文表 4.12，唯一约束防重复点赞）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS forum_like (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '记录ID',
    user_id     BIGINT      NOT NULL COMMENT '点赞用户ID',
    target_type VARCHAR(10) NOT NULL COMMENT '目标类型：POST / COMMENT',
    target_id   BIGINT      NOT NULL COMMENT '目标对象ID',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '点赞时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_forum_like (user_id, target_type, target_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='论坛点赞';

-- ------------------------------------------------------------
-- 4. 用户预测表（论文表 4.13，同一用户同一场只能预测一次）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS user_prediction (
    id             BIGINT      NOT NULL AUTO_INCREMENT COMMENT '记录ID',
    user_id        BIGINT      NOT NULL COMMENT '用户ID',
    game_id        BIGINT      NOT NULL COMMENT '比赛ID（game_record.game_id）',
    pick           VARCHAR(10) NOT NULL COMMENT '预测方向：HOME / AWAY',
    result         VARCHAR(10) NOT NULL DEFAULT 'PENDING' COMMENT '结果：PENDING / HIT / MISS',
    points_change  INT         NULL COMMENT '结算后写入 +10 或 -10',
    create_time    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '提交时间',
    settle_time    DATETIME    NULL COMMENT '结算时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_prediction (user_id, game_id),
    KEY idx_user_prediction_game (game_id),
    KEY idx_user_prediction_result (result)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户预测记录';

-- ------------------------------------------------------------
-- 5. 球员评分表（论文表 4.14，0.5~5.0 星，score = stars × 2）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS player_rating (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '记录ID',
    user_id     BIGINT       NOT NULL COMMENT '评分用户ID',
    game_id     BIGINT       NOT NULL COMMENT '比赛ID（game_record.game_id）',
    player_id   BIGINT       NOT NULL COMMENT '被评球员ID',
    stars       DECIMAL(2,1) NOT NULL COMMENT '星级评分 0.5~5.0',
    score       DECIMAL(3,1) NOT NULL COMMENT '折算分 0~10，score = stars × 2',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '首次评分时间',
    update_time DATETIME     NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_player_rating (user_id, game_id, player_id),
    KEY idx_player_rating_game (game_id, player_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='球员评分';

-- ------------------------------------------------------------
-- 6. 用户积分汇总表（论文表 4.15）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS user_point (
    user_id         BIGINT NOT NULL COMMENT '用户ID',
    points          INT    NOT NULL DEFAULT 0 COMMENT '当前积分',
    total_predict   INT    NOT NULL DEFAULT 0 COMMENT '累计预测场次',
    hit_count       INT    NOT NULL DEFAULT 0 COMMENT '累计命中场次',
    last_checkin    DATE   NULL COMMENT '最近签到日期',
    checkin_streak  INT    NOT NULL DEFAULT 0 COMMENT '连续签到天数',
    PRIMARY KEY (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户积分汇总';

-- ------------------------------------------------------------
-- 7. 积分流水表（论文表 4.16，管理员仅可删除异常流水、不可修改）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS point_log (
    id             BIGINT      NOT NULL AUTO_INCREMENT COMMENT '流水ID',
    user_id        BIGINT      NOT NULL COMMENT '用户ID',
    change_amount  INT         NOT NULL COMMENT '积分变化值（正数增加，负数扣减）',
    reason         VARCHAR(20) NOT NULL COMMENT '原因：CHECKIN / PREDICT_HIT / PREDICT_MISS',
    ref_id         BIGINT      NULL COMMENT '关联记录ID（如 user_prediction.id）',
    create_time    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '变动时间',
    PRIMARY KEY (id),
    KEY idx_point_log_user (user_id, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='积分流水';

-- ------------------------------------------------------------
-- 8. 关注球队表（个人中心「我的关注」，论文 4.3 节提到的辅助表）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS user_favorite (
    id          BIGINT   NOT NULL AUTO_INCREMENT COMMENT '记录ID',
    user_id     BIGINT   NOT NULL COMMENT '用户ID',
    team_id     BIGINT   NOT NULL COMMENT '球队ID',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '关注时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_favorite (user_id, team_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户关注球队';
