-- NBA 分析预测系统完整数据库结构（一键空库初始化脚本）
CREATE DATABASE IF NOT EXISTS nba_predict DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE nba_predict;
SET FOREIGN_KEY_CHECKS = 0;

-- Table: algorithm_param_snapshot
CREATE TABLE IF NOT EXISTS `algorithm_param_snapshot` (
  `snapshot_id` bigint NOT NULL AUTO_INCREMENT COMMENT '快照ID',
  `version` varchar(20) NOT NULL COMMENT '版本号',
  `param_json` json NOT NULL COMMENT '参数JSON',
  `description` varchar(200) DEFAULT NULL COMMENT '快照说明',
  `mae_score` decimal(5,2) DEFAULT NULL COMMENT '该版本MAE评分',
  `is_current` tinyint DEFAULT '0' COMMENT '是否当前版本(0/1)',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`snapshot_id`),
  KEY `idx_version` (`version`),
  KEY `idx_is_current` (`is_current`)
) ENGINE=InnoDB AUTO_INCREMENT=18 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='算法参数快照表';

-- Table: battle_record
CREATE TABLE IF NOT EXISTS `battle_record` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'ID',
  `team1_id` bigint NOT NULL COMMENT '球队1 ID',
  `team2_id` bigint NOT NULL COMMENT '球队2 ID',
  `season` varchar(10) NOT NULL COMMENT '赛季',
  `total_games` int DEFAULT '0' COMMENT '总交手次数',
  `team1_wins` int DEFAULT '0' COMMENT '球队1胜场',
  `team2_wins` int DEFAULT '0' COMMENT '球队2胜场',
  `team1_avg_score` decimal(5,2) DEFAULT NULL COMMENT '球队1场均得分',
  `team2_avg_score` decimal(5,2) DEFAULT NULL COMMENT '球队2场均得分',
  `avg_score_diff` decimal(5,2) DEFAULT NULL COMMENT '平均分差',
  `team1_home_wins` int DEFAULT '0' COMMENT '球队1主场胜场',
  `team1_away_wins` int DEFAULT '0' COMMENT '球队1客场胜场',
  `last_game_date` date DEFAULT NULL COMMENT '最近交手日期',
  `last_game_score` varchar(20) DEFAULT NULL COMMENT '最近交手比分',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_team_season` (`team1_id`,`team2_id`,`season`),
  KEY `idx_team1` (`team1_id`),
  KEY `idx_team2` (`team2_id`),
  KEY `idx_season` (`season`)
) ENGINE=InnoDB AUTO_INCREMENT=46 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='球队对位战绩表';

-- Table: forum_comment
CREATE TABLE IF NOT EXISTS `forum_comment` (
  `comment_id` bigint NOT NULL AUTO_INCREMENT COMMENT '评论ID',
  `post_id` bigint NOT NULL COMMENT '所属帖子ID',
  `user_id` bigint NOT NULL COMMENT '评论用户ID',
  `parent_id` bigint DEFAULT NULL COMMENT '父评论ID，二级回复',
  `content` text NOT NULL COMMENT '评论内容（支持 emoji）',
  `like_count` int NOT NULL DEFAULT '0' COMMENT '点赞数',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '评论时间',
  `is_deleted` tinyint(1) NOT NULL DEFAULT '0' COMMENT '逻辑删除标志',
  PRIMARY KEY (`comment_id`),
  KEY `idx_forum_comment_post` (`post_id`),
  KEY `idx_forum_comment_parent` (`parent_id`),
  KEY `idx_forum_comment_user` (`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=1529 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='论坛评论';

-- Table: forum_like
CREATE TABLE IF NOT EXISTS `forum_like` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '记录ID',
  `user_id` bigint NOT NULL COMMENT '点赞用户ID',
  `target_type` varchar(10) NOT NULL COMMENT '目标类型：POST / COMMENT',
  `target_id` bigint NOT NULL COMMENT '目标对象ID',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '点赞时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_forum_like` (`user_id`,`target_type`,`target_id`)
) ENGINE=InnoDB AUTO_INCREMENT=1242 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='论坛点赞';

-- Table: forum_post
CREATE TABLE IF NOT EXISTS `forum_post` (
  `post_id` bigint NOT NULL AUTO_INCREMENT COMMENT '帖子ID',
  `user_id` bigint NOT NULL COMMENT '发帖用户ID',
  `title` varchar(200) NOT NULL COMMENT '帖子标题',
  `content` text NOT NULL COMMENT '帖子正文',
  `image_urls` json DEFAULT NULL COMMENT '图片路径数组，支持多图',
  `view_count` int NOT NULL DEFAULT '0' COMMENT '浏览量',
  `like_count` int NOT NULL DEFAULT '0' COMMENT '点赞数',
  `comment_count` int NOT NULL DEFAULT '0' COMMENT '评论数',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发布时间',
  `is_deleted` tinyint(1) NOT NULL DEFAULT '0' COMMENT '逻辑删除标志',
  PRIMARY KEY (`post_id`),
  KEY `idx_forum_post_user` (`user_id`),
  KEY `idx_forum_post_time` (`create_time`)
) ENGINE=InnoDB AUTO_INCREMENT=426 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='论坛帖子';

-- Table: game_record
CREATE TABLE IF NOT EXISTS `game_record` (
  `game_id` bigint NOT NULL AUTO_INCREMENT COMMENT '比赛ID',
  `nba_game_id` varchar(30) NOT NULL COMMENT 'NBA官方比赛ID',
  `season` varchar(10) NOT NULL COMMENT '赛季',
  `game_date` date NOT NULL COMMENT '比赛日期',
  `game_type` varchar(20) NOT NULL COMMENT '比赛类型(常规赛/季后赛/总决赛)',
  `home_team_id` bigint NOT NULL COMMENT '主队ID',
  `away_team_id` bigint NOT NULL COMMENT '客队ID',
  `home_score` int NOT NULL COMMENT '主队得分',
  `away_score` int NOT NULL COMMENT '客队得分',
  `home_q1_score` int DEFAULT NULL COMMENT '主队第一节得分',
  `home_q2_score` int DEFAULT NULL COMMENT '主队第二节得分',
  `home_q3_score` int DEFAULT NULL COMMENT '主队第三节得分',
  `home_q4_score` int DEFAULT NULL COMMENT '主队第四节得分',
  `away_q1_score` int DEFAULT NULL COMMENT '客队第一节得分',
  `away_q2_score` int DEFAULT NULL COMMENT '客队第二节得分',
  `away_q3_score` int DEFAULT NULL COMMENT '客队第三节得分',
  `away_q4_score` int DEFAULT NULL COMMENT '客队第四节得分',
  `overtime` tinyint DEFAULT '0' COMMENT '是否加时(0/1)',
  `home_win` tinyint NOT NULL COMMENT '主队是否获胜(0/1)',
  `score_diff` int NOT NULL COMMENT '分差(主队-客队)',
  `total_score` int NOT NULL COMMENT '总分',
  `is_playoff` tinyint DEFAULT '0' COMMENT '是否季后赛(0/1)',
  `playoff_round` varchar(20) DEFAULT NULL COMMENT '季后赛轮次',
  `series_id` bigint DEFAULT NULL COMMENT '系列赛ID',
  `status` varchar(20) DEFAULT 'FINISHED' COMMENT '状态( scheduled/finished )',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`game_id`),
  UNIQUE KEY `uk_nba_game_id` (`nba_game_id`),
  KEY `idx_game_date` (`game_date`),
  KEY `idx_season` (`season`),
  KEY `idx_home_team` (`home_team_id`),
  KEY `idx_away_team` (`away_team_id`),
  KEY `idx_series` (`series_id`)
) ENGINE=InnoDB AUTO_INCREMENT=49403 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='比赛记录表';

-- Table: injury_record
CREATE TABLE IF NOT EXISTS `injury_record` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `player_id` bigint NOT NULL,
  `team_id` bigint DEFAULT NULL,
  `season` varchar(10) DEFAULT NULL,
  `injury_date` date DEFAULT NULL,
  `return_date` date DEFAULT NULL,
  `games_missed` int DEFAULT NULL,
  `body_part` varchar(50) DEFAULT NULL,
  `description` varchar(200) DEFAULT NULL,
  `source` varchar(30) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_injury` (`player_id`,`injury_date`,`description`(100))
) ENGINE=InnoDB AUTO_INCREMENT=1621 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: odds_data
CREATE TABLE IF NOT EXISTS `odds_data` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'ID',
  `game_id` bigint DEFAULT NULL COMMENT '比赛ID',
  `game_date` date NOT NULL COMMENT '比赛日期',
  `home_team_id` bigint NOT NULL COMMENT '主队ID',
  `away_team_id` bigint NOT NULL COMMENT '客队ID',
  `source_id` bigint NOT NULL COMMENT '数据源ID',
  `home_win_odds` decimal(8,3) DEFAULT NULL COMMENT '主胜赔率(欧赔)',
  `away_win_odds` decimal(8,3) DEFAULT NULL COMMENT '客胜赔率(欧赔)',
  `home_win_prob` decimal(5,3) DEFAULT NULL COMMENT '主胜概率',
  `away_win_prob` decimal(5,3) DEFAULT NULL COMMENT '客胜概率',
  `handicap_line` decimal(5,1) DEFAULT NULL COMMENT '让分盘口(主队让分)',
  `handicap_home_odds` decimal(8,3) DEFAULT NULL COMMENT '让分主胜赔率',
  `handicap_away_odds` decimal(8,3) DEFAULT NULL COMMENT '让分客胜赔率',
  `total_line` decimal(5,1) DEFAULT NULL COMMENT '大小分盘口',
  `over_odds` decimal(8,3) DEFAULT NULL COMMENT '大分赔率',
  `under_odds` decimal(8,3) DEFAULT NULL COMMENT '小分赔率',
  `home_win_coeff` decimal(5,3) DEFAULT NULL COMMENT '主胜修正系数',
  `away_win_coeff` decimal(5,3) DEFAULT NULL COMMENT '客胜修正系数',
  `total_coeff` decimal(5,3) DEFAULT NULL COMMENT '总分修正系数',
  `diff_coeff` decimal(5,3) DEFAULT NULL COMMENT '分差修正系数',
  `data_quality` varchar(20) DEFAULT 'NORMAL' COMMENT '数据质量(NORMAL/ABNORMAL/MISSING)',
  `collect_time` datetime DEFAULT NULL COMMENT '采集时间',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_game_source` (`game_id`,`source_id`),
  KEY `idx_game_date` (`game_date`),
  KEY `idx_source` (`source_id`),
  KEY `idx_home_team` (`home_team_id`),
  KEY `idx_away_team` (`away_team_id`)
) ENGINE=InnoDB AUTO_INCREMENT=18853 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='赔率数据表';

-- Table: odds_source
CREATE TABLE IF NOT EXISTS `odds_source` (
  `source_id` bigint NOT NULL AUTO_INCREMENT COMMENT '数据源ID',
  `source_name` varchar(50) NOT NULL COMMENT '数据源名称',
  `source_code` varchar(20) NOT NULL COMMENT '数据源代码(win007/covers/okooo/oddsportal)',
  `source_url` varchar(200) DEFAULT NULL COMMENT '数据源URL',
  `source_type` varchar(20) NOT NULL COMMENT '采集方式(API/CRAWLER)',
  `mae_score` decimal(5,2) DEFAULT NULL COMMENT 'MAE得分(满分100)',
  `calibration_score` decimal(5,2) DEFAULT NULL COMMENT '市场校准度得分',
  `completeness_score` decimal(5,2) DEFAULT NULL COMMENT '数据完整性得分',
  `timeliness_score` decimal(5,2) DEFAULT NULL COMMENT '更新及时性得分',
  `stability_score` decimal(5,2) DEFAULT NULL COMMENT '稳定性得分',
  `total_score` decimal(5,2) DEFAULT NULL COMMENT '综合评分',
  `priority` int DEFAULT '0' COMMENT '优先级(0-最高)',
  `is_primary` tinyint DEFAULT '0' COMMENT '是否主数据源(0/1)',
  `status` varchar(20) DEFAULT 'ACTIVE' COMMENT '状态(ACTIVE/INACTIVE/ERROR)',
  `last_collect_time` datetime DEFAULT NULL COMMENT '最近采集时间',
  `last_error` varchar(500) DEFAULT NULL COMMENT '最近错误信息',
  `error_count` int DEFAULT '0' COMMENT '连续错误次数',
  `collect_interval` int DEFAULT '30' COMMENT '采集间隔(分钟)',
  `retry_count` int DEFAULT '3' COMMENT '重试次数',
  `timeout` int DEFAULT '10' COMMENT '超时时间(秒)',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`source_id`),
  UNIQUE KEY `uk_source_code` (`source_code`)
) ENGINE=InnoDB AUTO_INCREMENT=7 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='赔率数据源配置表';

-- Table: player
CREATE TABLE IF NOT EXISTS `player` (
  `player_id` bigint NOT NULL AUTO_INCREMENT COMMENT '球员ID',
  `nba_id` varchar(20) NOT NULL COMMENT 'NBA官方球员ID',
  `player_name` varchar(100) NOT NULL COMMENT '球员姓名',
  `player_name_en` varchar(100) NOT NULL COMMENT '球员英文名',
  `position` varchar(10) NOT NULL COMMENT '位置(PG/SG/SF/PF/C)',
  `jersey_number` int DEFAULT NULL COMMENT '球衣号码',
  `team_id` bigint DEFAULT NULL COMMENT '当前球队ID',
  `birth_date` date DEFAULT NULL COMMENT '出生日期',
  `age` int DEFAULT NULL COMMENT '年龄',
  `height` decimal(5,2) DEFAULT NULL COMMENT '身高(cm)',
  `weight` decimal(5,2) DEFAULT NULL COMMENT '体重(kg)',
  `draft_year` int DEFAULT NULL COMMENT '选秀年份',
  `draft_round` int DEFAULT NULL COMMENT '选秀轮次',
  `draft_pick` int DEFAULT NULL COMMENT '选秀顺位',
  `experience` int DEFAULT NULL COMMENT 'NBA赛季数',
  `all_star_count` int DEFAULT '0' COMMENT '全明星次数',
  `all_star_last` int DEFAULT NULL COMMENT '最近一次全明星年份',
  `injury_status` varchar(20) DEFAULT 'HEALTHY' COMMENT '伤病状态(HEALTHY/INJURED/RECOVERY)',
  `injury_type` varchar(100) DEFAULT NULL COMMENT '伤病类型',
  `injury_date` date DEFAULT NULL COMMENT '伤病日期',
  `player_type` varchar(50) DEFAULT NULL COMMENT '球员类型标签(老将/新星/全明星等)',
  `cluster_id` int DEFAULT NULL COMMENT '聚类分类ID',
  `cluster_name` varchar(50) DEFAULT NULL COMMENT '聚类分类名称',
  `status` tinyint DEFAULT '1' COMMENT '状态(1-现役 0-退役)',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `player_role` varchar(30) DEFAULT NULL,
  `impact_score` float DEFAULT NULL,
  `offensive_impact` float DEFAULT NULL,
  `defensive_impact` float DEFAULT NULL,
  `team_dependency` float DEFAULT NULL,
  `stability_score` float DEFAULT NULL,
  `connector_score` float DEFAULT NULL,
  `veteran_score` float DEFAULT NULL,
  PRIMARY KEY (`player_id`),
  UNIQUE KEY `uk_nba_id` (`nba_id`),
  KEY `idx_team_id` (`team_id`),
  KEY `idx_position` (`position`),
  KEY `idx_cluster` (`cluster_id`)
) ENGINE=InnoDB AUTO_INCREMENT=4849 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='球员基础信息表';

-- Table: player_data
CREATE TABLE IF NOT EXISTS `player_data` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'ID',
  `player_id` bigint NOT NULL COMMENT '球员ID',
  `season` varchar(10) NOT NULL COMMENT '赛季(如2025-26)',
  `team_id` bigint NOT NULL COMMENT '球队ID',
  `games_played` int DEFAULT '0' COMMENT '出场数',
  `games_started` int DEFAULT '0' COMMENT '首发数',
  `minutes_per_game` decimal(5,2) DEFAULT '0.00' COMMENT '场均出场时间',
  `points_per_game` decimal(5,2) DEFAULT '0.00' COMMENT '场均得分',
  `rebounds_per_game` decimal(5,2) DEFAULT '0.00' COMMENT '场均篮板',
  `assists_per_game` decimal(5,2) DEFAULT '0.00' COMMENT '场均助攻',
  `steals_per_game` decimal(5,2) DEFAULT '0.00' COMMENT '场均抢断',
  `blocks_per_game` decimal(5,2) DEFAULT '0.00' COMMENT '场均盖帽',
  `turnovers_per_game` decimal(5,2) DEFAULT '0.00' COMMENT '场均失误',
  `fg_made_per_game` decimal(5,2) DEFAULT '0.00' COMMENT '场均命中数',
  `fg_attempted_per_game` decimal(5,2) DEFAULT '0.00' COMMENT '场均出手数',
  `fg_percentage` decimal(5,3) DEFAULT '0.000' COMMENT '投篮命中率',
  `three_made_per_game` decimal(5,2) DEFAULT '0.00' COMMENT '场均三分命中',
  `three_attempted_per_game` decimal(5,2) DEFAULT '0.00' COMMENT '场均三分出手',
  `three_percentage` decimal(5,3) DEFAULT '0.000' COMMENT '三分命中率',
  `ft_made_per_game` decimal(5,2) DEFAULT '0.00' COMMENT '场均罚球命中',
  `ft_attempted_per_game` decimal(5,2) DEFAULT '0.00' COMMENT '场均罚球出手',
  `ft_percentage` decimal(5,3) DEFAULT '0.000' COMMENT '罚球命中率',
  `per` decimal(5,2) DEFAULT NULL COMMENT '效率值(PER)',
  `true_shooting_pct` decimal(5,3) DEFAULT NULL COMMENT '真实命中率',
  `usage_rate` decimal(5,3) DEFAULT NULL COMMENT '回合占有率',
  `win_shares` decimal(5,2) DEFAULT NULL COMMENT '胜利贡献值',
  `bpm` decimal(5,2) DEFAULT NULL COMMENT '正负值(BPM)',
  `vorp` decimal(5,2) DEFAULT NULL COMMENT '不可替代值(VORP)',
  `isolation_pct` decimal(5,3) DEFAULT NULL COMMENT '单打占比',
  `pick_roll_pct` decimal(5,3) DEFAULT NULL COMMENT '挡拆占比',
  `spot_up_pct` decimal(5,3) DEFAULT NULL COMMENT '定点投篮占比',
  `post_up_pct` decimal(5,3) DEFAULT NULL COMMENT '背身单打占比',
  `points_std` decimal(5,2) DEFAULT NULL COMMENT '得分标准差',
  `points_cv` decimal(5,3) DEFAULT NULL COMMENT '得分变异系数',
  `vs_pg_efficiency` decimal(5,2) DEFAULT NULL COMMENT '对位PG效率',
  `vs_sg_efficiency` decimal(5,2) DEFAULT NULL COMMENT '对位SG效率',
  `vs_sf_efficiency` decimal(5,2) DEFAULT NULL COMMENT '对位SF效率',
  `vs_pf_efficiency` decimal(5,2) DEFAULT NULL COMMENT '对位PF效率',
  `vs_c_efficiency` decimal(5,2) DEFAULT NULL COMMENT '对位C效率',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `offensive_rating` float DEFAULT NULL,
  `defensive_rating` float DEFAULT NULL,
  `net_rating` float DEFAULT NULL,
  `assist_pct` float DEFAULT NULL,
  `rebound_pct` float DEFAULT NULL,
  `steal_pct` float DEFAULT NULL,
  `block_pct` float DEFAULT NULL,
  `turnover_pct` float DEFAULT NULL,
  `effective_fg_pct` float DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_player_season` (`player_id`,`season`),
  KEY `idx_season` (`season`),
  KEY `idx_team` (`team_id`)
) ENGINE=InnoDB AUTO_INCREMENT=32772 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='球员赛季数据表';

-- Table: player_matchup
CREATE TABLE IF NOT EXISTS `player_matchup` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'ID',
  `game_id` bigint NOT NULL COMMENT '比赛ID',
  `game_date` date NOT NULL COMMENT '比赛日期',
  `season` varchar(10) NOT NULL COMMENT '赛季',
  `offense_player_id` bigint NOT NULL COMMENT '进攻球员ID',
  `offense_team_id` bigint NOT NULL COMMENT '进攻球员球队ID',
  `offense_rank` int DEFAULT NULL COMMENT '队内得分排名',
  `defense_player_id` bigint NOT NULL COMMENT '防守球员ID',
  `defense_team_id` bigint NOT NULL COMMENT '防守球员球队ID',
  `position_diff` varchar(10) DEFAULT NULL COMMENT '位置差异',
  `matchup_minutes` int DEFAULT NULL COMMENT '对位时间(秒)',
  `offense_points` int DEFAULT NULL COMMENT '对位时得分',
  `offense_attempts` int DEFAULT NULL COMMENT '对位时出手',
  `offense_made` int DEFAULT NULL COMMENT '对位时命中',
  `offense_efficiency` decimal(5,2) DEFAULT NULL COMMENT '对位进攻效率',
  `defense_efficiency` decimal(5,2) DEFAULT NULL COMMENT '对位防守效率',
  `net_efficiency` decimal(5,2) DEFAULT NULL COMMENT '净效率',
  `per_score` decimal(5,2) DEFAULT NULL COMMENT 'PER评分',
  `ts_score` decimal(5,3) DEFAULT NULL COMMENT '真实命中率评分',
  `usage_score` decimal(5,3) DEFAULT NULL COMMENT '回合占有率评分',
  `composite_score` decimal(5,2) DEFAULT NULL COMMENT '综合评分',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_game` (`game_id`),
  KEY `idx_game_date` (`game_date`),
  KEY `idx_offense_player` (`offense_player_id`),
  KEY `idx_defense_player` (`defense_player_id`),
  KEY `idx_season` (`season`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='箭头人物对位数据表';

-- Table: player_rating
CREATE TABLE IF NOT EXISTS `player_rating` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '记录ID',
  `user_id` bigint NOT NULL COMMENT '评分用户ID',
  `game_id` bigint NOT NULL COMMENT '比赛ID（game_record.game_id）',
  `player_id` bigint NOT NULL COMMENT '被评球员ID',
  `stars` decimal(2,1) NOT NULL COMMENT '星级评分 0.5~5.0',
  `score` decimal(3,1) NOT NULL COMMENT '折算分 0~10，score = stars × 2',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '首次评分时间',
  `update_time` datetime DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_player_rating` (`user_id`,`game_id`,`player_id`),
  KEY `idx_player_rating_game` (`game_id`,`player_id`)
) ENGINE=InnoDB AUTO_INCREMENT=222 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='球员评分';

-- Table: player_roster
CREATE TABLE IF NOT EXISTS `player_roster` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `player_id` bigint NOT NULL,
  `team_id` bigint NOT NULL,
  `season` varchar(10) NOT NULL,
  `position` varchar(10) DEFAULT NULL,
  `jersey_number` int DEFAULT NULL,
  `height` float DEFAULT NULL,
  `weight` float DEFAULT NULL,
  `age` int DEFAULT NULL,
  `experience` int DEFAULT NULL,
  `games_played` int DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_player_team_season` (`player_id`,`team_id`,`season`),
  KEY `idx_team_season` (`team_id`,`season`)
) ENGINE=InnoDB AUTO_INCREMENT=6418 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: point_log
CREATE TABLE IF NOT EXISTS `point_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '流水ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `change_amount` int NOT NULL COMMENT '积分变化值（正数增加，负数扣减）',
  `reason` varchar(20) NOT NULL COMMENT '原因：CHECKIN / PREDICT_HIT / PREDICT_MISS',
  `ref_id` bigint DEFAULT NULL COMMENT '关联记录ID（如 user_prediction.id）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '变动时间',
  PRIMARY KEY (`id`),
  KEY `idx_point_log_user` (`user_id`,`create_time`)
) ENGINE=InnoDB AUTO_INCREMENT=946 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='积分流水';

-- Table: predict_record
CREATE TABLE IF NOT EXISTS `predict_record` (
  `predict_id` bigint NOT NULL AUTO_INCREMENT COMMENT '预测ID',
  `predict_type` varchar(20) NOT NULL COMMENT '预测类型(PLAYER/TEAM)',
  `game_id` bigint DEFAULT NULL COMMENT '比赛ID',
  `game_date` date DEFAULT NULL COMMENT '比赛日期',
  `player_id` bigint DEFAULT NULL COMMENT '球员ID',
  `opponent_player_id` bigint DEFAULT NULL COMMENT '对位球员ID',
  `home_team_id` bigint DEFAULT NULL COMMENT '主队ID',
  `away_team_id` bigint DEFAULT NULL COMMENT '客队ID',
  `scene` varchar(20) DEFAULT NULL COMMENT '比赛场景(常规赛/季后赛/关键战)',
  `use_odds` tinyint DEFAULT '0' COMMENT '是否使用赔率融合(0/1)',
  `odds_source_id` bigint DEFAULT NULL COMMENT '赔率数据源ID',
  `predict_points_low` decimal(5,2) DEFAULT NULL COMMENT '预测得分-拉胯区间',
  `predict_points_mid` decimal(5,2) DEFAULT NULL COMMENT '预测得分-常规区间',
  `predict_points_high` decimal(5,2) DEFAULT NULL COMMENT '预测得分-爆发区间',
  `predict_fg_pct` decimal(5,3) DEFAULT NULL COMMENT '预测命中率',
  `predict_home_score` int DEFAULT NULL COMMENT '预测主队得分(系统)',
  `predict_away_score` int DEFAULT NULL COMMENT '预测客队得分(系统)',
  `predict_total_score` int DEFAULT NULL COMMENT '预测总分(系统)',
  `predict_score_diff` int DEFAULT NULL COMMENT '预测分差(系统)',
  `predict_home_score_odds` int DEFAULT NULL COMMENT '预测主队得分(融合)',
  `predict_away_score_odds` int DEFAULT NULL COMMENT '预测客队得分(融合)',
  `predict_total_score_odds` int DEFAULT NULL COMMENT '预测总分(融合)',
  `predict_score_diff_odds` int DEFAULT NULL COMMENT '预测分差(融合)',
  `all_star_coeff` decimal(5,3) DEFAULT NULL COMMENT '全明星系数',
  `veteran_coeff` decimal(5,3) DEFAULT NULL COMMENT '老将系数',
  `injury_coeff` decimal(5,3) DEFAULT NULL COMMENT '伤病系数',
  `clutch_coeff` decimal(5,3) DEFAULT NULL COMMENT '关键球系数',
  `home_coeff` decimal(5,3) DEFAULT NULL COMMENT '主场系数',
  `fatigue_coeff` decimal(5,3) DEFAULT NULL COMMENT '疲劳系数',
  `odds_coeff` decimal(5,3) DEFAULT NULL COMMENT '赔率修正系数',
  `total_coeff` decimal(5,3) DEFAULT NULL COMMENT '总修正系数',
  `real_points` int DEFAULT NULL COMMENT '真实得分(球员)',
  `real_fg_pct` decimal(5,3) DEFAULT NULL COMMENT '真实命中率',
  `real_home_score` int DEFAULT NULL COMMENT '真实主队得分',
  `real_away_score` int DEFAULT NULL COMMENT '真实客队得分',
  `real_total_score` int DEFAULT NULL COMMENT '真实总分',
  `real_score_diff` int DEFAULT NULL COMMENT '真实分差',
  `error_points` decimal(5,2) DEFAULT NULL COMMENT '得分误差',
  `error_total` int DEFAULT NULL COMMENT '总分误差',
  `error_diff` int DEFAULT NULL COMMENT '分差误差',
  `status` varchar(20) DEFAULT 'PENDING' COMMENT '状态(PENDING/FINISHED/CALIBRATED)',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `analysis_text` text COMMENT '预测分析报告文本',
  `analysis_signals` json DEFAULT NULL COMMENT '分析依据结构化数据',
  PRIMARY KEY (`predict_id`),
  KEY `idx_predict_type` (`predict_type`),
  KEY `idx_game_date` (`game_date`),
  KEY `idx_player` (`player_id`),
  KEY `idx_home_team` (`home_team_id`),
  KEY `idx_away_team` (`away_team_id`),
  KEY `idx_status` (`status`),
  KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB AUTO_INCREMENT=149 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='预测记录表';

-- Table: remote_call_log
CREATE TABLE IF NOT EXISTS `remote_call_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `caller` varchar(100) DEFAULT NULL COMMENT '调用来源：接口入口或定时任务名',
  `method` varchar(10) NOT NULL COMMENT 'HTTP 方法',
  `path` varchar(200) NOT NULL COMMENT '调用路径',
  `request_params` text COMMENT '请求参数',
  `status` varchar(20) NOT NULL COMMENT 'SUCCESS / FAIL / CIRCUIT_OPEN',
  `http_status` int DEFAULT NULL COMMENT 'HTTP 状态码',
  `duration_ms` bigint DEFAULT NULL COMMENT '耗时（毫秒）',
  `retry_count` int DEFAULT '0' COMMENT '实际重试次数',
  `error_msg` text COMMENT '异常信息',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_path_time` (`path`,`create_time`),
  KEY `idx_status_time` (`status`,`create_time`),
  KEY `idx_caller` (`caller`)
) ENGINE=InnoDB AUTO_INCREMENT=170 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='远程调用埋点日志';

-- Table: schedule_task_lock
CREATE TABLE IF NOT EXISTS `schedule_task_lock` (
  `task_name` varchar(100) NOT NULL COMMENT '任务名（与 schedule_task_log.task_name 一致）',
  `locked_by` varchar(128) NOT NULL COMMENT '持有者：调度实例ID#fireInstanceId',
  `locked_at` datetime NOT NULL COMMENT '加锁时间',
  `expire_at` datetime NOT NULL COMMENT '锁过期时间，到期自动失效（防实例宕机卡死任务）',
  `fire_instance_id` varchar(128) DEFAULT NULL COMMENT 'Quartz 触发实例 ID',
  PRIMARY KEY (`task_name`),
  KEY `idx_expire_at` (`expire_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='定时任务业务锁';

-- Table: schedule_task_log
CREATE TABLE IF NOT EXISTS `schedule_task_log` (
  `log_id` bigint NOT NULL AUTO_INCREMENT COMMENT '日志ID',
  `task_name` varchar(100) NOT NULL COMMENT '任务名称',
  `task_group` varchar(50) DEFAULT NULL COMMENT '任务分组',
  `execute_time` datetime NOT NULL COMMENT '执行时间',
  `finish_time` datetime DEFAULT NULL COMMENT '完成时间',
  `duration` int DEFAULT NULL COMMENT '执行时长(秒)',
  `execute_status` varchar(20) NOT NULL COMMENT '执行状态(SUCCESS/FAIL/RUNNING)',
  `result` text COMMENT '执行结果',
  `error_msg` text COMMENT '错误信息',
  `retry_count` int DEFAULT '0' COMMENT '重试次数',
  `max_retry` int DEFAULT '1' COMMENT '最大重试次数',
  `trigger_type` varchar(20) DEFAULT NULL COMMENT '触发类型(SCHEDULED/MANUAL)',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`log_id`),
  KEY `idx_task_name` (`task_name`),
  KEY `idx_execute_time` (`execute_time`),
  KEY `idx_status` (`execute_status`)
) ENGINE=InnoDB AUTO_INCREMENT=148 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='定时任务日志表';

-- Table: series_star
CREATE TABLE IF NOT EXISTS `series_star` (
  `star_id` bigint NOT NULL AUTO_INCREMENT COMMENT '之星ID',
  `series_id` bigint NOT NULL COMMENT '系列赛ID',
  `player_id` bigint NOT NULL COMMENT '球员ID',
  `team_id` bigint NOT NULL COMMENT '球队ID',
  `opponent_team_id` bigint NOT NULL COMMENT '对手球队ID',
  `season` varchar(10) NOT NULL COMMENT '赛季',
  `avg_score` decimal(5,2) DEFAULT NULL COMMENT '系列赛场均得分',
  `avg_fg_pct` decimal(5,3) DEFAULT NULL COMMENT '系列赛命中率',
  `score_up` decimal(5,2) DEFAULT NULL COMMENT '得分提升幅度',
  `hit_rate_up` decimal(5,3) DEFAULT NULL COMMENT '命中率提升幅度',
  `judge_threshold_score` decimal(5,2) DEFAULT '5.00' COMMENT '得分提升阈值',
  `judge_threshold_pct` decimal(5,3) DEFAULT '0.100' COMMENT '命中率提升阈值',
  `is_star` tinyint DEFAULT '0' COMMENT '是否为系列赛之星(0/1)',
  `key_game_id` bigint DEFAULT NULL COMMENT '关键场次比赛ID',
  `key_game_score` int DEFAULT NULL COMMENT '关键场次得分',
  `key_game_fg_pct` decimal(5,3) DEFAULT NULL COMMENT '关键场次命中率',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`star_id`),
  UNIQUE KEY `uk_series_player` (`series_id`,`player_id`),
  KEY `idx_player` (`player_id`),
  KEY `idx_team` (`team_id`),
  KEY `idx_season` (`season`),
  KEY `idx_is_star` (`is_star`)
) ENGINE=InnoDB AUTO_INCREMENT=58 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系列赛之星表';

-- Table: sys_user
CREATE TABLE IF NOT EXISTS `sys_user` (
  `user_id` bigint NOT NULL AUTO_INCREMENT,
  `username` varchar(50) NOT NULL COMMENT '登录名',
  `password_hash` varchar(100) NOT NULL COMMENT 'BCrypt 哈希，禁止明文',
  `nickname` varchar(50) DEFAULT NULL,
  `avatar` varchar(255) DEFAULT NULL,
  `role` varchar(20) NOT NULL DEFAULT 'USER' COMMENT 'ADMIN | USER',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '账号状态：1正常 0禁用',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`user_id`),
  UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB AUTO_INCREMENT=871 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统用户';

-- Table: system_config
CREATE TABLE IF NOT EXISTS `system_config` (
  `config_id` bigint NOT NULL AUTO_INCREMENT COMMENT '配置ID',
  `config_group` varchar(50) NOT NULL COMMENT '配置分组(COEFFICIENT/OPTIMIZATION/DATASOURCE/SYSTEM)',
  `config_key` varchar(100) NOT NULL COMMENT '配置键',
  `config_value` varchar(500) NOT NULL COMMENT '配置值',
  `config_type` varchar(20) DEFAULT 'STRING' COMMENT '值类型(STRING/NUMBER/BOOLEAN/JSON)',
  `description` varchar(200) DEFAULT NULL COMMENT '配置说明',
  `min_value` decimal(10,4) DEFAULT NULL COMMENT '最小值(数值类型)',
  `max_value` decimal(10,4) DEFAULT NULL COMMENT '最大值(数值类型)',
  `default_value` varchar(500) DEFAULT NULL COMMENT '默认值',
  `is_system` tinyint DEFAULT '0' COMMENT '是否系统配置(不可删除)',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`config_id`),
  UNIQUE KEY `uk_group_key` (`config_group`,`config_key`)
) ENGINE=InnoDB AUTO_INCREMENT=20 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统配置表';

-- Table: team
CREATE TABLE IF NOT EXISTS `team` (
  `team_id` bigint NOT NULL AUTO_INCREMENT COMMENT '球队ID',
  `nba_id` varchar(20) NOT NULL COMMENT 'NBA官方球队ID',
  `team_name` varchar(50) NOT NULL COMMENT '球队名称',
  `team_name_en` varchar(50) NOT NULL COMMENT '球队英文名',
  `abbreviation` varchar(10) NOT NULL COMMENT '球队缩写',
  `conference` varchar(10) NOT NULL COMMENT '分区(East/West)',
  `division` varchar(20) NOT NULL COMMENT '赛区',
  `city` varchar(50) DEFAULT NULL COMMENT '城市',
  `arena` varchar(100) DEFAULT NULL COMMENT '主场球馆',
  `defense_type` varchar(50) DEFAULT NULL COMMENT '防守体系类型',
  `offense_type` varchar(50) DEFAULT NULL COMMENT '进攻风格类型',
  `defense_cluster` int DEFAULT NULL COMMENT '防守聚类ID',
  `offense_cluster` int DEFAULT NULL COMMENT '进攻聚类ID',
  `strength_level` varchar(20) DEFAULT NULL COMMENT '实力等级(强/中/弱)',
  `strength_score` decimal(5,2) DEFAULT NULL COMMENT '实力评分',
  `tag_resilience` tinyint DEFAULT '0' COMMENT '韧性标签(0/1)',
  `tag_slow_start` tinyint DEFAULT '0' COMMENT '慢热标签(0/1)',
  `tag_core_depend` tinyint DEFAULT '0' COMMENT '核心依赖标签(0/1)',
  `home_win_rate` decimal(5,3) DEFAULT NULL COMMENT '主场胜率',
  `away_win_rate` decimal(5,3) DEFAULT NULL COMMENT '客场胜率',
  `status` tinyint DEFAULT '1' COMMENT '状态(1-活跃 0-不活跃)',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`team_id`),
  UNIQUE KEY `uk_nba_id` (`nba_id`),
  UNIQUE KEY `uk_abbreviation` (`abbreviation`),
  KEY `idx_conference` (`conference`),
  KEY `idx_defense_cluster` (`defense_cluster`),
  KEY `idx_offense_cluster` (`offense_cluster`)
) ENGINE=InnoDB AUTO_INCREMENT=31 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='球队基础信息表';

-- Table: team_data
CREATE TABLE IF NOT EXISTS `team_data` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'ID',
  `team_id` bigint NOT NULL COMMENT '球队ID',
  `season` varchar(10) NOT NULL COMMENT '赛季',
  `wins` int DEFAULT '0' COMMENT '胜场',
  `losses` int DEFAULT '0' COMMENT '负场',
  `win_percentage` decimal(5,3) DEFAULT '0.000' COMMENT '胜率',
  `home_wins` int DEFAULT '0' COMMENT '主场胜场',
  `home_losses` int DEFAULT '0' COMMENT '主场负场',
  `away_wins` int DEFAULT '0' COMMENT '客场胜场',
  `away_losses` int DEFAULT '0' COMMENT '客场负场',
  `points_per_game` decimal(5,2) DEFAULT '0.00' COMMENT '场均得分',
  `assists_per_game` decimal(5,2) DEFAULT '0.00' COMMENT '场均助攻',
  `rebounds_per_game` decimal(5,2) DEFAULT '0.00' COMMENT '场均篮板',
  `offensive_rebounds` decimal(5,2) DEFAULT '0.00' COMMENT '场均进攻篮板',
  `turnovers_per_game` decimal(5,2) DEFAULT '0.00' COMMENT '场均失误',
  `fg_percentage` decimal(5,3) DEFAULT '0.000' COMMENT '投篮命中率',
  `three_percentage` decimal(5,3) DEFAULT '0.000' COMMENT '三分命中率',
  `ft_percentage` decimal(5,3) DEFAULT '0.000' COMMENT '罚球命中率',
  `pace` decimal(5,2) DEFAULT NULL COMMENT '比赛节奏',
  `offensive_rating` decimal(5,2) DEFAULT NULL COMMENT '进攻效率',
  `opponent_points` decimal(5,2) DEFAULT '0.00' COMMENT '对手场均得分',
  `opponent_fg_percentage` decimal(5,3) DEFAULT NULL COMMENT '对手投篮命中率',
  `opponent_three_pct` decimal(5,3) DEFAULT NULL COMMENT '对手三分命中率',
  `defensive_rating` decimal(5,2) DEFAULT NULL COMMENT '防守效率',
  `steals_per_game` decimal(5,2) DEFAULT '0.00' COMMENT '场均抢断',
  `blocks_per_game` decimal(5,2) DEFAULT '0.00' COMMENT '场均盖帽',
  `fast_break_points` decimal(5,2) DEFAULT NULL COMMENT '快攻得分',
  `points_in_paint` decimal(5,2) DEFAULT NULL COMMENT '内线得分',
  `second_chance_points` decimal(5,2) DEFAULT NULL COMMENT '二次进攻得分',
  `bench_points` decimal(5,2) DEFAULT NULL COMMENT '替补得分',
  `points_std` decimal(5,2) DEFAULT NULL COMMENT '得分标准差',
  `points_cv` decimal(5,3) DEFAULT NULL COMMENT '得分变异系数',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `recent_win_rate` float DEFAULT NULL,
  `momentum` float DEFAULT NULL,
  `home_ppg` float DEFAULT '0',
  `away_ppg` float DEFAULT '0',
  `net_rating` float DEFAULT NULL,
  `assist_pct` float DEFAULT NULL,
  `rebound_pct` float DEFAULT NULL,
  `effective_fg_pct` float DEFAULT NULL,
  `true_shooting_pct` float DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_team_season` (`team_id`,`season`),
  KEY `idx_season` (`season`)
) ENGINE=InnoDB AUTO_INCREMENT=1508 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='球队赛季数据表';

-- Table: team_shooting_zones
CREATE TABLE IF NOT EXISTS `team_shooting_zones` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `team_id` bigint NOT NULL COMMENT '球队ID',
  `season` varchar(10) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '赛季',
  `zone` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '距离分区: at_rim/3_10/10_16/16_3p/3p',
  `fg_made` int DEFAULT '0' COMMENT '命中数',
  `fg_attempted` int DEFAULT '0' COMMENT '出手数',
  `fg_percentage` decimal(5,3) DEFAULT '0.000' COMMENT '该区命中率',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_team_season_zone` (`team_id`,`season`,`zone`),
  KEY `idx_team` (`team_id`)
) ENGINE=InnoDB AUTO_INCREMENT=151 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='球队分距离投篮命中数据(bbref)';

-- Table: user_favorite
CREATE TABLE IF NOT EXISTS `user_favorite` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '记录ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `team_id` bigint NOT NULL COMMENT '球队ID',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '关注时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_favorite` (`user_id`,`team_id`)
) ENGINE=InnoDB AUTO_INCREMENT=126 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户关注球队';

-- Table: user_point
CREATE TABLE IF NOT EXISTS `user_point` (
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `points` int NOT NULL DEFAULT '0' COMMENT '当前积分',
  `total_predict` int NOT NULL DEFAULT '0' COMMENT '累计预测场次',
  `hit_count` int NOT NULL DEFAULT '0' COMMENT '累计命中场次',
  `last_checkin` date DEFAULT NULL COMMENT '最近签到日期',
  `checkin_streak` int NOT NULL DEFAULT '0' COMMENT '连续签到天数',
  PRIMARY KEY (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户积分汇总';

-- Table: user_prediction
CREATE TABLE IF NOT EXISTS `user_prediction` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '记录ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `game_id` bigint NOT NULL COMMENT '比赛ID（game_record.game_id）',
  `pick` varchar(10) NOT NULL COMMENT '预测方向：HOME / AWAY',
  `result` varchar(10) NOT NULL DEFAULT 'PENDING' COMMENT '结果：PENDING / HIT / MISS',
  `points_change` int DEFAULT NULL COMMENT '结算后写入 +10 或 -10',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '提交时间',
  `settle_time` datetime DEFAULT NULL COMMENT '结算时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_prediction` (`user_id`,`game_id`),
  KEY `idx_user_prediction_game` (`game_id`),
  KEY `idx_user_prediction_result` (`result`)
) ENGINE=InnoDB AUTO_INCREMENT=791 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户预测记录';

SET FOREIGN_KEY_CHECKS = 1;