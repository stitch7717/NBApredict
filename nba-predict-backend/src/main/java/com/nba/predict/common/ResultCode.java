package com.nba.predict.common;

import lombok.Getter;

/**
 * 响应状态码
 */
@Getter
public enum ResultCode {

    // 成功
    SUCCESS(200, "操作成功"),

    // 客户端错误 4xx
    BAD_REQUEST(400, "请求参数错误"),
    UNAUTHORIZED(401, "未授权"),
    FORBIDDEN(403, "禁止访问"),
    NOT_FOUND(404, "资源不存在"),
    METHOD_NOT_ALLOWED(405, "请求方法不允许"),
    PARAM_ERROR(400, "参数校验失败"),

    // 服务端错误 5xx
    INTERNAL_ERROR(500, "服务器内部错误"),
    SERVICE_UNAVAILABLE(503, "服务不可用"),

    // 业务错误 1xxx
    PLAYER_NOT_FOUND(1001, "球员不存在"),
    TEAM_NOT_FOUND(1002, "球队不存在"),
    GAME_NOT_FOUND(1003, "比赛不存在"),
    ODDS_SOURCE_NOT_FOUND(1004, "数据源不存在"),
    PREDICT_FAILED(1005, "预测计算失败"),
    DATA_NOT_FOUND(1006, "数据不存在"),
    STAR_NOT_FOUND(1007, "系列赛之星不存在"),
    USER_NOT_FOUND(1008, "用户不存在"),
    USERNAME_EXISTS(1009, "用户名已存在"),
    LOGIN_FAILED(1010, "用户名或密码错误"),
    ROLE_MISMATCH(1011, "账号类型与所选入口不符"),
    DATA_CONFLICT(1012, "数据冲突，请勿重复提交"),
    ACCOUNT_DISABLED(1013, "账号不可用（已被禁用）"),
    FORUM_POST_NOT_FOUND(1014, "帖子不存在"),
    FORUM_COMMENT_NOT_FOUND(1015, "评论不存在"),
    INVALID_FILE_TYPE(1016, "文件类型不支持"),
    SENSITIVE_WORD(1017, "内容包含敏感词，请修改后重试"),
    ALREADY_CHECKED_IN(1018, "今日已签到"),
    GAME_ALREADY_STARTED(1019, "比赛已开始或已结束，无法预测"),
    ALREADY_PREDICTED(1020, "已提交过该场比赛"),
    GAME_NOT_FINISHED(1021, "仅已结束的比赛可评分"),
    INVALID_STARS(1022, "评分需在 0.5~5.0 星之间"),
    ALREADY_CALIBRATED(1023, "该记录已校准"),
    ADMIN_PROTECTED(1024, "不能操作自己或其他管理员账号"),
    POINT_LOG_NOT_FOUND(1025, "积分流水不存在"),
    RATING_NOT_FOUND(1026, "评分记录不存在"),

    // 算法层错误 2xxx
    ALGORITHM_ERROR(2001, "算法调用失败"),
    ALGORITHM_TIMEOUT(2002, "算法调用超时"),
    ALGORITHM_DEGRADED(2003, "算法服务降级"),

    // 数据源错误 3xxx
    DATASOURCE_ERROR(3001, "数据源采集失败"),
    DATASOURCE_SWITCHED(3002, "数据源已自动切换");

    private final int code;
    private final String message;

    ResultCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
