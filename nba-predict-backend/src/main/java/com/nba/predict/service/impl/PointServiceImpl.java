package com.nba.predict.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nba.predict.common.ResultCode;
import com.nba.predict.entity.PointLog;
import com.nba.predict.entity.User;
import com.nba.predict.entity.UserPoint;
import com.nba.predict.exception.BusinessException;
import com.nba.predict.mapper.PointLogMapper;
import com.nba.predict.mapper.UserMapper;
import com.nba.predict.mapper.UserPointMapper;
import com.nba.predict.service.PointService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PointServiceImpl implements PointService {

    private static final int CHECKIN_POINTS = 5;
    private static final int ACCURACY_MIN_PREDICTIONS = 5;

    private final UserPointMapper userPointMapper;
    private final PointLogMapper pointLogMapper;
    private final UserMapper userMapper;

    @Override
    public Map<String, Object> getSummary(Long userId) {
        UserPoint up = userId == null ? null : userPointMapper.selectById(userId);
        Map<String, Object> m = new LinkedHashMap<>();
        int points = up == null ? 0 : safe(up.getPoints());
        int total = up == null ? 0 : safe(up.getTotalPredict());
        int hit = up == null ? 0 : safe(up.getHitCount());
        m.put("userId", userId);
        m.put("points", points);
        m.put("totalPredict", total);
        m.put("hitCount", hit);
        m.put("hitRate", hitRate(hit, total));
        m.put("lastCheckin", up == null ? null : up.getLastCheckin());
        m.put("checkinStreak", up == null ? 0 : safe(up.getCheckinStreak()));
        m.put("checkedInToday", up != null && LocalDate.now().equals(up.getLastCheckin()));
        return m;
    }

    @Override
    @Transactional
    public Map<String, Object> checkin(Long userId) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "请先登录");
        }
        LocalDate today = LocalDate.now();
        UserPoint up = userPointMapper.selectById(userId);
        boolean exists = up != null;
        if (up == null) {
            up = new UserPoint();
            up.setUserId(userId);
            up.setPoints(0);
            up.setTotalPredict(0);
            up.setHitCount(0);
            up.setCheckinStreak(0);
        }
        if (today.equals(up.getLastCheckin())) {
            throw new BusinessException(ResultCode.ALREADY_CHECKED_IN);
        }
        int streak = 1;
        if (up.getLastCheckin() != null && up.getLastCheckin().equals(today.minusDays(1))) {
            streak = safe(up.getCheckinStreak()) + 1;
        }
        up.setCheckinStreak(streak);
        up.setLastCheckin(today);
        up.setPoints(safe(up.getPoints()) + CHECKIN_POINTS);
        if (exists) {
            userPointMapper.updateById(up);
        } else {
            userPointMapper.insert(up);
        }

        PointLog logEntry = new PointLog();
        logEntry.setUserId(userId);
        logEntry.setChangeAmount(CHECKIN_POINTS);
        logEntry.setReason("CHECKIN");
        logEntry.setCreateTime(LocalDateTime.now());
        pointLogMapper.insert(logEntry);

        log.info("用户签到: userId={}, streak={}, points={}", userId, streak, up.getPoints());
        Map<String, Object> summary = getSummary(userId);
        summary.put("message", "签到成功，积分 +" + CHECKIN_POINTS);
        return summary;
    }

    @Override
    public List<Map<String, Object>> leaderboardPoints(int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), 100);
        List<UserPoint> rows = userPointMapper.selectList(new LambdaQueryWrapper<UserPoint>()
                .orderByDesc(UserPoint::getPoints)
                .orderByDesc(UserPoint::getHitCount)
                .last("LIMIT " + safeLimit));
        Map<Long, User> users = loadUsers(rows);
        List<Map<String, Object>> result = new ArrayList<>();
        int rank = 1;
        for (UserPoint up : rows) {
            Map<String, Object> m = baseRow(rank++, up, users.get(up.getUserId()));
            m.put("points", safe(up.getPoints()));
            result.add(m);
        }
        return result;
    }

    @Override
    public List<Map<String, Object>> leaderboardAccuracy(int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), 100);
        List<UserPoint> rows = new ArrayList<>(userPointMapper.selectList(new LambdaQueryWrapper<UserPoint>()
                .ge(UserPoint::getTotalPredict, ACCURACY_MIN_PREDICTIONS)));
        rows.sort(Comparator
                .comparingDouble((UserPoint up) -> rate(safe(up.getHitCount()), safe(up.getTotalPredict()))).reversed()
                .thenComparing(Comparator.comparingInt((UserPoint up) -> safe(up.getTotalPredict())).reversed())
                .thenComparing(Comparator.comparingInt((UserPoint up) -> safe(up.getPoints())).reversed()));
        if (rows.size() > safeLimit) {
            rows = rows.subList(0, safeLimit);
        }
        Map<Long, User> users = loadUsers(rows);
        List<Map<String, Object>> result = new ArrayList<>();
        int rank = 1;
        for (UserPoint up : rows) {
            Map<String, Object> m = baseRow(rank++, up, users.get(up.getUserId()));
            m.put("points", safe(up.getPoints()));
            result.add(m);
        }
        return result;
    }

    private Map<String, Object> baseRow(int rank, UserPoint up, User user) {
        Map<String, Object> m = new LinkedHashMap<>();
        int total = safe(up.getTotalPredict());
        int hit = safe(up.getHitCount());
        m.put("rank", rank);
        m.put("userId", up.getUserId());
        String nickname = user == null ? "未知用户"
                : (user.getNickname() != null && !user.getNickname().isBlank() ? user.getNickname() : user.getUsername());
        m.put("nickname", nickname);
        m.put("avatar", user == null ? null : user.getAvatar());
        m.put("totalPredict", total);
        m.put("hitCount", hit);
        m.put("hitRate", hitRate(hit, total));
        m.put("checkinStreak", safe(up.getCheckinStreak()));
        return m;
    }

    private Map<Long, User> loadUsers(List<UserPoint> rows) {
        if (rows.isEmpty()) {
            return Map.of();
        }
        Set<Long> ids = rows.stream().map(UserPoint::getUserId).collect(Collectors.toSet());
        return userMapper.selectBatchIds(ids).stream().collect(Collectors.toMap(User::getUserId, u -> u, (a, b) -> a));
    }

    private double hitRate(int hit, int total) {
        return total <= 0 ? 0.0 : BigDecimal.valueOf((double) hit / total)
                .setScale(4, RoundingMode.HALF_UP).doubleValue();
    }

    private double rate(int hit, int total) {
        return total <= 0 ? 0.0 : (double) hit / total;
    }

    private int safe(Integer v) {
        return v == null ? 0 : v;
    }
}
