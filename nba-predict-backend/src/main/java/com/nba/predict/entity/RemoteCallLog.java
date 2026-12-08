package com.nba.predict.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 远程调用埋点：记录算法服务每次调用的耗时、参数与异常，用于排障与可用率统计。
 */
@Data
@TableName("remote_call_log")
public class RemoteCallLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 调用方入口，如 predict / task:update_player_team_data */
    private String caller;

    /** HTTP 方法 */
    private String method;

    /** 调用路径 */
    private String path;

    /** 请求参数（脱敏后） */
    private String requestParams;

    /** SUCCESS / FAIL / CIRCUIT_OPEN */
    private String status;

    /** HTTP 状态码，网络异常时为空 */
    private Integer httpStatus;

    /** 耗时（毫秒） */
    private Long durationMs;

    /** 实际重试次数 */
    private Integer retryCount;

    /** 异常信息 */
    private String errorMsg;

    private LocalDateTime createTime;
}
