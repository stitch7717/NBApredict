package com.nba.predict.dto;

/** 管理员重置用户密码 */
public record ResetPasswordRequest(Long userId, String newPassword) {
}
