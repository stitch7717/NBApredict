package com.nba.predict.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nba.predict.common.ResultCode;
import com.nba.predict.dto.PredictionSubmitRequest;
import com.nba.predict.entity.GameRecord;
import com.nba.predict.entity.PointLog;
import com.nba.predict.entity.Team;
import com.nba.predict.entity.UserPoint;
import com.nba.predict.entity.UserPrediction;
import com.nba.predict.exception.BusinessException;
import com.nba.predict.mapper.GameRecordMapper;
import com.nba.predict.mapper.PointLogMapper;
import com.nba.predict.mapper.TeamMapper;
import com.nba.predict.mapper.UserPointMapper;
import com.nba.predict.mapper.UserPredictionMapper;
import com.nba.predict.service.UserPredictionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserPredictionServiceImpl implements UserPredictionService {

    private static final String PICK_HOME = "HOME";
    private static final String PICK_AWAY = "AWAY";
    private static final String STATUS_PENDING = "PENDING";
    private static final String STATUS_HIT = "HIT";
    private static final String STATUS_MISS = "MISS";
    private static final int HIT_POINTS = 10;
    private static final int MISS_POINTS = -10;

    private final UserPredictionMapper predictionMapper;
    private final UserPointMapper userPointMapper;
    private final PointLogMapper pointLogMapper;
    private final GameRecordMapper gameRecordMapper;
    private final TeamMapper teamMapper;

    @Override
    public UserPrediction submit(Long userId, PredictionSubmitRequest request) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "请先登录");
        }
        if (request == null || request.gameId() == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "比赛ID不能为空");
        }
        String pick = request.pick() == null ? "" : request.pick().trim().toUpperCase();
        if (!PICK_HOME.equals(pick) && !PICK_AWAY.equals(pick)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "预测方向只能是 HOME 或 AWAY");
        }
        GameRecord game = gameRecordMapper.selectById(request.gameId());
        if (game == null) {
            throw new BusinessException(ResultCode.GAME_NOT_FOUND);
        }
        if (!"SCHEDULED".equalsIgnoreCase(game.getStatus())) {
            throw new BusinessException(ResultCode.GAME_ALREADY_STARTED);
        }

        UserPrediction existing = predictionMapper.selectOne(new LambdaQueryWrapper<UserPrediction>()
                .eq(UserPrediction::getUserId, userId)
                .eq(UserPrediction::getGameId, request.gameId()));
        if (existing != null) {
            throw new BusinessException(ResultCode.ALREADY_PREDICTED);
        }

        UserPrediction prediction = new UserPrediction();
        prediction.setUserId(userId);
        prediction.setGameId(request.gameId());
        prediction.setPick(pick);
        prediction.setResult(STATUS_PENDING);
        prediction.setCreateTime(LocalDateTime.now());
        predictionMapper.insert(prediction);
        log.info("用户提交预测: userId={}, gameId={}, pick={}", userId, request.gameId(), pick);
        return prediction;
    }

    @Override
    public List<Map<String, Object>> listMy(Long userId) {
        List<UserPrediction> list = predictionMapper.selectList(new LambdaQueryWrapper<UserPrediction>()
                .eq(UserPrediction::getUserId, userId)
                .orderByDesc(UserPrediction::getCreateTime));
        if (list.isEmpty()) {
            return new ArrayList<>();
        }
        Set<Long> gameIds = list.stream().map(UserPrediction::getGameId).collect(Collectors.toSet());
        Map<Long, GameRecord> games = gameRecordMapper.selectBatchIds(gameIds).stream()
                .collect(Collectors.toMap(GameRecord::getGameId, g -> g, (a, b) -> a));
        Set<Long> teamIds = new java.util.HashSet<>();
        for (GameRecord g : games.values()) {
            if (g.getHomeTeamId() != null) teamIds.add(g.getHomeTeamId());
            if (g.getAwayTeamId() != null) teamIds.add(g.getAwayTeamId());
        }
        Map<Long, Team> teams = teamIds.isEmpty() ? Collections.emptyMap()
                : teamMapper.selectBatchIds(teamIds).stream().collect(Collectors.toMap(Team::getTeamId, t -> t, (a, b) -> a));

        List<Map<String, Object>> result = new ArrayList<>();
        for (UserPrediction p : list) {
            result.add(toMap(p, games.get(p.getGameId()), teams));
        }
        return result;
    }

    @Override
    public Map<String, Object> getMyGamePrediction(Long userId, Long gameId) {
        if (userId == null || gameId == null) {
            return null;
        }
        UserPrediction p = predictionMapper.selectOne(new LambdaQueryWrapper<UserPrediction>()
                .eq(UserPrediction::getUserId, userId)
                .eq(UserPrediction::getGameId, gameId));
        if (p == null) {
            return null;
        }
        GameRecord game = gameRecordMapper.selectById(gameId);
        Map<Long, Team> teams = new HashMap<>();
        if (game != null) {
            if (game.getHomeTeamId() != null) {
                Team t = teamMapper.selectById(game.getHomeTeamId());
                if (t != null) teams.put(t.getTeamId(), t);
            }
            if (game.getAwayTeamId() != null) {
                Team t = teamMapper.selectById(game.getAwayTeamId());
                if (t != null) teams.put(t.getTeamId(), t);
            }
        }
        return toMap(p, game, teams);
    }

    @Override
    @Transactional
    public Map<String, Object> settleAll() {
        List<UserPrediction> pending = predictionMapper.selectList(new LambdaQueryWrapper<UserPrediction>()
                .eq(UserPrediction::getResult, STATUS_PENDING));
        int settled = 0;
        int hit = 0;
        int miss = 0;
        for (UserPrediction p : pending) {
            GameRecord game = gameRecordMapper.selectById(p.getGameId());
            if (game == null || !"FINISHED".equalsIgnoreCase(game.getStatus())
                    || game.getHomeScore() == null || game.getAwayScore() == null) {
                continue;
            }
            boolean homeWon = game.getHomeWin() != null
                    ? game.getHomeWin() == 1
                    : game.getHomeScore() > game.getAwayScore();
            boolean pickHome = PICK_HOME.equalsIgnoreCase(p.getPick());
            boolean isHit = (pickHome && homeWon) || (!pickHome && !homeWon);
            int delta = isHit ? HIT_POINTS : MISS_POINTS;

            String targetResult = isHit ? STATUS_HIT : STATUS_MISS;
            int updated = predictionMapper.update(null, new LambdaUpdateWrapper<UserPrediction>()
                    .eq(UserPrediction::getId, p.getId())
                    .eq(UserPrediction::getResult, STATUS_PENDING)
                    .set(UserPrediction::getResult, targetResult)
                    .set(UserPrediction::getPointsChange, delta)
                    .set(UserPrediction::getSettleTime, LocalDateTime.now()));
            if (updated != 1) {
                // 已被并发任务结算，跳过防重复加减分
                continue;
            }

            upsertUserPoint(p.getUserId(), delta, isHit);
            insertPointLog(p.getUserId(), delta, isHit ? "PREDICT_HIT" : "PREDICT_MISS", p.getId());

            settled++;
            if (isHit) {
                hit++;
            } else {
                miss++;
            }
        }
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("settled", settled);
        summary.put("hit", hit);
        summary.put("miss", miss);
        if (settled > 0) {
            log.info("用户预测结算完成: settled={}, hit={}, miss={}", settled, hit, miss);
        }
        return summary;
    }

    private void upsertUserPoint(Long userId, int delta, boolean isHit) {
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
        up.setPoints(safe(up.getPoints()) + delta);
        up.setTotalPredict(safe(up.getTotalPredict()) + 1);
        up.setHitCount(safe(up.getHitCount()) + (isHit ? 1 : 0));
        if (exists) {
            userPointMapper.updateById(up);
        } else {
            userPointMapper.insert(up);
        }
    }

    private void insertPointLog(Long userId, int delta, String reason, Long refId) {
        PointLog logEntry = new PointLog();
        logEntry.setUserId(userId);
        logEntry.setChangeAmount(delta);
        logEntry.setReason(reason);
        logEntry.setRefId(refId);
        logEntry.setCreateTime(LocalDateTime.now());
        pointLogMapper.insert(logEntry);
    }

    private Map<String, Object> toMap(UserPrediction p, GameRecord game, Map<Long, Team> teams) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("gameId", p.getGameId());
        m.put("pick", p.getPick());
        m.put("result", p.getResult());
        m.put("pointsChange", p.getPointsChange());
        m.put("createTime", p.getCreateTime());
        m.put("settleTime", p.getSettleTime());
        if (game != null) {
            m.put("gameDate", game.getGameDate());
            m.put("season", game.getSeason());
            m.put("gameStatus", game.getStatus());
            m.put("homeTeamId", game.getHomeTeamId());
            m.put("awayTeamId", game.getAwayTeamId());
            m.put("homeScore", game.getHomeScore());
            m.put("awayScore", game.getAwayScore());
            Team home = teams.get(game.getHomeTeamId());
            Team away = teams.get(game.getAwayTeamId());
            m.put("homeTeamName", home == null ? null : home.getTeamName());
            m.put("awayTeamName", away == null ? null : away.getTeamName());
            m.put("homeAbbr", home == null ? null : home.getAbbreviation());
            m.put("awayAbbr", away == null ? null : away.getAbbreviation());
        }
        return m;
    }

    private int safe(Integer v) {
        return v == null ? 0 : v;
    }
}
