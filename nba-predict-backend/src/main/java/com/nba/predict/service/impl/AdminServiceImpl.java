package com.nba.predict.service.impl;

import cn.hutool.crypto.digest.BCrypt;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nba.predict.common.AppConstants;
import com.nba.predict.common.PageResult;
import com.nba.predict.common.ResultCode;
import com.nba.predict.dto.PlayerSaveRequest;
import com.nba.predict.dto.ResetPasswordRequest;
import com.nba.predict.dto.TeamSaveRequest;
import com.nba.predict.dto.UserStatusRequest;
import com.nba.predict.entity.Player;
import com.nba.predict.entity.PlayerRating;
import com.nba.predict.entity.PointLog;
import com.nba.predict.entity.Team;
import com.nba.predict.entity.User;
import com.nba.predict.entity.UserPoint;
import com.nba.predict.exception.BusinessException;
import com.nba.predict.mapper.PlayerMapper;
import com.nba.predict.mapper.PlayerRatingMapper;
import com.nba.predict.mapper.PointLogMapper;
import com.nba.predict.mapper.TeamMapper;
import com.nba.predict.mapper.UserMapper;
import com.nba.predict.mapper.UserPointMapper;
import com.nba.predict.service.AdminService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminServiceImpl implements AdminService {

    private final UserMapper userMapper;
    private final PlayerRatingMapper ratingMapper;
    private final PointLogMapper pointLogMapper;
    private final UserPointMapper userPointMapper;
    private final TeamMapper teamMapper;
    private final PlayerMapper playerMapper;

    @Override
    public PageResult<User> listUsers(int page, int size, String keyword) {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(User::getUsername, kw).or().like(User::getNickname, kw));
        }
        wrapper.orderByAsc(User::getUserId);
        Page<User> result = userMapper.selectPage(new Page<>(page, size), wrapper);
        return PageResult.of(result.getTotal(), page, size, result.getRecords());
    }

    @Override
    public void updateUserStatus(Long currentUserId, UserStatusRequest request) {
        if (request == null || request.userId() == null || request.status() == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "用户ID与状态不能为空");
        }
        if (request.status() != 0 && request.status() != 1) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "状态只能是 1（正常）或 0（禁用）");
        }
        User target = userMapper.selectById(request.userId());
        if (target == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }
        if (target.getUserId().equals(currentUserId)) {
            throw new BusinessException(ResultCode.ADMIN_PROTECTED, "不能封禁自己");
        }
        if (AppConstants.ROLE_ADMIN.equalsIgnoreCase(target.getRole())) {
            throw new BusinessException(ResultCode.ADMIN_PROTECTED, "不能操作其他管理员账号");
        }
        target.setStatus(request.status());
        userMapper.updateById(target);
        log.info("管理员修改用户状态: operator={}, userId={}, status={}", currentUserId, target.getUserId(), request.status());
    }

    @Override
    public void resetPassword(Long currentUserId, ResetPasswordRequest request) {
        if (request == null || request.userId() == null || !StringUtils.hasText(request.newPassword())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "用户ID与新密码不能为空");
        }
        if (request.newPassword().length() < 6 || request.newPassword().length() > 64) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "密码长度需在 6~64 之间");
        }
        User target = userMapper.selectById(request.userId());
        if (target == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }
        if (AppConstants.ROLE_ADMIN.equalsIgnoreCase(target.getRole())) {
            throw new BusinessException(ResultCode.ADMIN_PROTECTED, "不能重置管理员账号密码");
        }
        target.setPasswordHash(BCrypt.hashpw(request.newPassword()));
        userMapper.updateById(target);
        log.info("管理员重置用户密码: operator={}, userId={}", currentUserId, target.getUserId());
    }

    @Override
    public PageResult<Map<String, Object>> listRatings(int page, int size, Long gameId) {
        LambdaQueryWrapper<PlayerRating> wrapper = new LambdaQueryWrapper<>();
        if (gameId != null) {
            wrapper.eq(PlayerRating::getGameId, gameId);
        }
        wrapper.orderByDesc(PlayerRating::getId);
        Page<PlayerRating> result = ratingMapper.selectPage(new Page<>(page, size), wrapper);
        List<PlayerRating> records = result.getRecords();
        Set<Long> userIds = records.stream().map(PlayerRating::getUserId).collect(Collectors.toSet());
        Set<Long> playerIds = records.stream().map(PlayerRating::getPlayerId).collect(Collectors.toSet());
        Map<Long, User> users = userIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(userIds).stream().collect(Collectors.toMap(User::getUserId, u -> u, (a, b) -> a));
        Map<Long, Player> players = playerIds.isEmpty() ? Map.of()
                : playerMapper.selectBatchIds(playerIds).stream().collect(Collectors.toMap(Player::getPlayerId, p -> p, (a, b) -> a));
        List<Map<String, Object>> list = new ArrayList<>();
        for (PlayerRating r : records) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("userId", r.getUserId());
            User u = users.get(r.getUserId());
            m.put("userName", u == null ? null : (StringUtils.hasText(u.getNickname()) ? u.getNickname() : u.getUsername()));
            m.put("gameId", r.getGameId());
            m.put("playerId", r.getPlayerId());
            Player p = players.get(r.getPlayerId());
            m.put("playerName", p == null ? null : p.getPlayerName());
            m.put("stars", r.getStars());
            m.put("score", r.getScore());
            m.put("createTime", r.getCreateTime());
            list.add(m);
        }
        return PageResult.of(result.getTotal(), page, size, list);
    }

    @Override
    public void deleteRating(Long id) {
        PlayerRating rating = id == null ? null : ratingMapper.selectById(id);
        if (rating == null) {
            throw new BusinessException(ResultCode.RATING_NOT_FOUND);
        }
        ratingMapper.deleteById(id);
        log.info("管理员删除异常评分: ratingId={}", id);
    }

    @Override
    public PageResult<Map<String, Object>> listPointLogs(int page, int size, Long userId) {
        LambdaQueryWrapper<PointLog> wrapper = new LambdaQueryWrapper<>();
        if (userId != null) {
            wrapper.eq(PointLog::getUserId, userId);
        }
        wrapper.orderByDesc(PointLog::getCreateTime);
        Page<PointLog> result = pointLogMapper.selectPage(new Page<>(page, size), wrapper);
        List<PointLog> records = result.getRecords();
        Set<Long> userIds = records.stream().map(PointLog::getUserId).collect(Collectors.toSet());
        Map<Long, User> users = userIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(userIds).stream().collect(Collectors.toMap(User::getUserId, u -> u, (a, b) -> a));
        List<Map<String, Object>> list = new ArrayList<>();
        for (PointLog pl : records) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", pl.getId());
            m.put("userId", pl.getUserId());
            User u = users.get(pl.getUserId());
            m.put("userName", u == null ? null : (StringUtils.hasText(u.getNickname()) ? u.getNickname() : u.getUsername()));
            m.put("changeAmount", pl.getChangeAmount());
            m.put("reason", pl.getReason());
            m.put("refId", pl.getRefId());
            m.put("createTime", pl.getCreateTime());
            list.add(m);
        }
        return PageResult.of(result.getTotal(), page, size, list);
    }

    @Override
    @Transactional
    public void deletePointLog(Long id) {
        PointLog logEntry = id == null ? null : pointLogMapper.selectById(id);
        if (logEntry == null) {
            throw new BusinessException(ResultCode.POINT_LOG_NOT_FOUND);
        }
        pointLogMapper.deleteById(id);

        UserPoint up = userPointMapper.selectById(logEntry.getUserId());
        if (up != null) {
            int points = safe(up.getPoints()) - safe(logEntry.getChangeAmount());
            up.setPoints(points);
            String reason = logEntry.getReason() == null ? "" : logEntry.getReason();
            if ("PREDICT_HIT".equalsIgnoreCase(reason) || "PREDICT_MISS".equalsIgnoreCase(reason)) {
                up.setTotalPredict(Math.max(0, safe(up.getTotalPredict()) - 1));
                if ("PREDICT_HIT".equalsIgnoreCase(reason)) {
                    up.setHitCount(Math.max(0, safe(up.getHitCount()) - 1));
                }
            }
            userPointMapper.updateById(up);
        }
        log.info("管理员删除积分流水并同步汇总: logId={}, userId={}", id, logEntry.getUserId());
    }

    @Override
    public Long saveTeam(TeamSaveRequest request) {
        if (request == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "请求不能为空");
        }
        if (request.teamId() != null) {
            Team team = teamMapper.selectById(request.teamId());
            if (team == null) {
                throw new BusinessException(ResultCode.TEAM_NOT_FOUND);
            }
            applyTeamFields(team, request);
            teamMapper.updateById(team);
            return team.getTeamId();
        }
        if (!StringUtils.hasText(request.teamName())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "球队名称不能为空");
        }
        Team team = new Team();
        applyTeamFields(team, request);
        if (team.getStatus() == null) {
            team.setStatus(1);
        }
        teamMapper.insert(team);
        log.info("管理员新增球队: teamId={}, name={}", team.getTeamId(), team.getTeamName());
        return team.getTeamId();
    }

    private void applyTeamFields(Team team, TeamSaveRequest r) {
        if (StringUtils.hasText(r.nbaId())) team.setNbaId(r.nbaId().trim());
        if (StringUtils.hasText(r.teamName())) team.setTeamName(r.teamName().trim());
        if (StringUtils.hasText(r.teamNameEn())) team.setTeamNameEn(r.teamNameEn().trim());
        if (StringUtils.hasText(r.abbreviation())) team.setAbbreviation(r.abbreviation().trim().toUpperCase());
        if (StringUtils.hasText(r.conference())) team.setConference(r.conference().trim());
        if (StringUtils.hasText(r.division())) team.setDivision(r.division().trim());
        if (StringUtils.hasText(r.city())) team.setCity(r.city().trim());
        if (StringUtils.hasText(r.arena())) team.setArena(r.arena().trim());
        if (StringUtils.hasText(r.defenseType())) team.setDefenseType(r.defenseType().trim());
        if (StringUtils.hasText(r.offenseType())) team.setOffenseType(r.offenseType().trim());
        if (StringUtils.hasText(r.strengthLevel())) team.setStrengthLevel(r.strengthLevel().trim());
        if (r.status() != null) team.setStatus(r.status());
    }

    @Override
    public Long savePlayer(PlayerSaveRequest request) {
        if (request == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "请求不能为空");
        }
        if (request.teamId() != null && teamMapper.selectById(request.teamId()) == null) {
            throw new BusinessException(ResultCode.TEAM_NOT_FOUND);
        }
        if (request.playerId() != null) {
            Player player = playerMapper.selectById(request.playerId());
            if (player == null) {
                throw new BusinessException(ResultCode.PLAYER_NOT_FOUND);
            }
            applyPlayerFields(player, request);
            playerMapper.updateById(player);
            return player.getPlayerId();
        }
        if (!StringUtils.hasText(request.playerName())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "球员姓名不能为空");
        }
        Player player = new Player();
        applyPlayerFields(player, request);
        if (!StringUtils.hasText(player.getNbaId())) {
            player.setNbaId("manual_" + System.currentTimeMillis());
        }
        if (!StringUtils.hasText(player.getPlayerNameEn())) {
            player.setPlayerNameEn(player.getPlayerName());
        }
        if (player.getStatus() == null) {
            player.setStatus(1);
        }
        playerMapper.insert(player);
        log.info("管理员新增球员: playerId={}, name={}", player.getPlayerId(), player.getPlayerName());
        return player.getPlayerId();
    }

    private void applyPlayerFields(Player player, PlayerSaveRequest r) {
        if (StringUtils.hasText(r.nbaId())) player.setNbaId(r.nbaId().trim());
        if (StringUtils.hasText(r.playerName())) player.setPlayerName(r.playerName().trim());
        if (StringUtils.hasText(r.playerNameEn())) player.setPlayerNameEn(r.playerNameEn().trim());
        if (StringUtils.hasText(r.position())) player.setPosition(r.position().trim());
        if (r.jerseyNumber() != null) player.setJerseyNumber(r.jerseyNumber());
        if (r.teamId() != null) player.setTeamId(r.teamId());
        if (r.age() != null) player.setAge(r.age());
        if (r.height() != null) player.setHeight(r.height());
        if (r.weight() != null) player.setWeight(r.weight());
        if (r.experience() != null) player.setExperience(r.experience());
        if (r.status() != null) player.setStatus(r.status());
    }

    private int safe(Integer v) {
        return v == null ? 0 : v;
    }
}
