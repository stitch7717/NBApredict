package com.nba.predict.service;

import com.nba.predict.common.PageResult;
import com.nba.predict.dto.PlayerSaveRequest;
import com.nba.predict.dto.ResetPasswordRequest;
import com.nba.predict.dto.TeamSaveRequest;
import com.nba.predict.dto.UserStatusRequest;
import com.nba.predict.entity.User;

import java.util.Map;

public interface AdminService {

    PageResult<User> listUsers(int page, int size, String keyword);

    void updateUserStatus(Long currentUserId, UserStatusRequest request);

    void resetPassword(Long currentUserId, ResetPasswordRequest request);

    PageResult<Map<String, Object>> listRatings(int page, int size, Long gameId);

    void deleteRating(Long id);

    PageResult<Map<String, Object>> listPointLogs(int page, int size, Long userId);

    void deletePointLog(Long id);

    Long saveTeam(TeamSaveRequest request);

    Long savePlayer(PlayerSaveRequest request);
}
