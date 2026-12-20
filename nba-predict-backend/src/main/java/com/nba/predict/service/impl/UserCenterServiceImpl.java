package com.nba.predict.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nba.predict.common.ResultCode;
import com.nba.predict.entity.ForumPost;
import com.nba.predict.entity.Team;
import com.nba.predict.entity.User;
import com.nba.predict.entity.UserFavorite;
import com.nba.predict.exception.BusinessException;
import com.nba.predict.mapper.ForumPostMapper;
import com.nba.predict.mapper.TeamMapper;
import com.nba.predict.mapper.UserFavoriteMapper;
import com.nba.predict.mapper.UserMapper;
import com.nba.predict.service.PointService;
import com.nba.predict.service.UserCenterService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserCenterServiceImpl implements UserCenterService {

    private final UserMapper userMapper;
    private final UserFavoriteMapper favoriteMapper;
    private final TeamMapper teamMapper;
    private final ForumPostMapper forumPostMapper;
    private final PointService pointService;

    @Override
    public Map<String, Object> getProfile(Long userId) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "请先登录");
        }
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }
        Map<String, Object> profile = new LinkedHashMap<>();
        Map<String, Object> userInfo = new LinkedHashMap<>();
        userInfo.put("userId", user.getUserId());
        userInfo.put("username", user.getUsername());
        userInfo.put("nickname", user.getNickname());
        userInfo.put("avatar", user.getAvatar());
        userInfo.put("role", user.getRole());
        userInfo.put("createTime", user.getCreateTime());
        profile.put("user", userInfo);
        profile.put("points", pointService.getSummary(userId));
        profile.put("favoriteCount", favoriteMapper.selectCount(
                new LambdaQueryWrapper<UserFavorite>().eq(UserFavorite::getUserId, userId)));
        profile.put("postCount", forumPostMapper.selectCount(
                new LambdaQueryWrapper<ForumPost>().eq(ForumPost::getUserId, userId).eq(ForumPost::getIsDeleted, 0)));
        return profile;
    }

    @Override
    public List<Map<String, Object>> listFavorites(Long userId) {
        List<UserFavorite> favorites = favoriteMapper.selectList(
                new LambdaQueryWrapper<UserFavorite>().eq(UserFavorite::getUserId, userId)
                        .orderByDesc(UserFavorite::getCreateTime));
        if (favorites.isEmpty()) {
            return new ArrayList<>();
        }
        List<Long> teamIds = favorites.stream().map(UserFavorite::getTeamId).collect(Collectors.toList());
        Map<Long, Team> teams = teamMapper.selectBatchIds(teamIds).stream()
                .collect(Collectors.toMap(Team::getTeamId, t -> t, (a, b) -> a));
        List<Map<String, Object>> result = new ArrayList<>();
        for (UserFavorite fav : favorites) {
            Team team = teams.get(fav.getTeamId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("teamId", fav.getTeamId());
            m.put("favoriteTime", fav.getCreateTime());
            if (team != null) {
                m.put("teamName", team.getTeamName());
                m.put("teamNameEn", team.getTeamNameEn());
                m.put("abbreviation", team.getAbbreviation());
                m.put("conference", team.getConference());
                m.put("division", team.getDivision());
                m.put("city", team.getCity());
                m.put("arena", team.getArena());
            }
            result.add(m);
        }
        return result;
    }

    @Override
    public void addFavorite(Long userId, Long teamId) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "请先登录");
        }
        if (teamId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "球队ID不能为空");
        }
        if (teamMapper.selectById(teamId) == null) {
            throw new BusinessException(ResultCode.TEAM_NOT_FOUND);
        }
        Long exists = favoriteMapper.selectCount(new LambdaQueryWrapper<UserFavorite>()
                .eq(UserFavorite::getUserId, userId)
                .eq(UserFavorite::getTeamId, teamId));
        if (exists != null && exists > 0) {
            return;
        }
        UserFavorite fav = new UserFavorite();
        fav.setUserId(userId);
        fav.setTeamId(teamId);
        fav.setCreateTime(LocalDateTime.now());
        try {
            favoriteMapper.insert(fav);
        } catch (DuplicateKeyException ignored) {
            // 并发重复关注：唯一约束兜底，幂等返回
        }
    }

    @Override
    public void removeFavorite(Long userId, Long teamId) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "请先登录");
        }
        favoriteMapper.delete(new LambdaQueryWrapper<UserFavorite>()
                .eq(UserFavorite::getUserId, userId)
                .eq(UserFavorite::getTeamId, teamId));
    }
}
