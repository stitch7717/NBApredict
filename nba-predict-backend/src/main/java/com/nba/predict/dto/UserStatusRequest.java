package com.nba.predict.dto;

/** 管理员启用 / 禁用账号：status = 1 正常 / 0 禁用 */
public record UserStatusRequest(Long userId, Integer status) {
}
