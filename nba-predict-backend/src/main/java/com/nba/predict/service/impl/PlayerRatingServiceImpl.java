package com.nba.predict.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nba.predict.common.ResultCode;
import com.nba.predict.dto.RatingRequest;
import com.nba.predict.entity.GameRecord;
import com.nba.predict.entity.Player;
import com.nba.predict.entity.PlayerRating;
import com.nba.predict.entity.Team;
import com.nba.predict.exception.BusinessException;
import com.nba.predict.mapper.GameRecordMapper;
import com.nba.predict.mapper.PlayerMapper;
import com.nba.predict.mapper.PlayerRatingMapper;
import com.nba.predict.mapper.TeamMapper;
import com.nba.predict.service.PlayerRatingService;
import com.nba.predict.util.HttpUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class PlayerRatingServiceImpl implements PlayerRatingService {

    private static final double MIN_STARS = 0.5;
    private static final double MAX_STARS = 5.0;

    private final PlayerRatingMapper ratingMapper;
    private final GameRecordMapper gameRecordMapper;
    private final PlayerMapper playerMapper;
    private final TeamMapper teamMapper;
    private final HttpUtil httpUtil;
    private final ObjectMapper objectMapper;

    @Override
    public Map<String, Object> submit(Long userId, RatingRequest request) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "请先登录");
        }
        if (request == null || request.gameId() == null || request.playerId() == null || request.stars() == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "比赛、球员与星级不能为空");
        }
        GameRecord game = gameRecordMapper.selectById(request.gameId());
        if (game == null) {
            throw new BusinessException(ResultCode.GAME_NOT_FOUND);
        }
        if (!"FINISHED".equalsIgnoreCase(game.getStatus())) {
            throw new BusinessException(ResultCode.GAME_NOT_FINISHED);
        }
        Player player = playerMapper.selectById(request.playerId());
        if (player == null) {
            throw new BusinessException(ResultCode.PLAYER_NOT_FOUND);
        }

        double stars = request.stars();
        if (Double.isNaN(stars) || stars < MIN_STARS || stars > MAX_STARS) {
            throw new BusinessException(ResultCode.INVALID_STARS);
        }
        double doubled = stars * 2;
        if (Math.abs(doubled - Math.rint(doubled)) > 1e-6) {
            throw new BusinessException(ResultCode.INVALID_STARS, "评分需为 0.5 星的整数倍");
        }
        BigDecimal starsValue = BigDecimal.valueOf(stars).setScale(1, RoundingMode.HALF_UP);
        BigDecimal scoreValue = BigDecimal.valueOf(doubled).setScale(1, RoundingMode.HALF_UP);

        PlayerRating existing = ratingMapper.selectOne(new LambdaQueryWrapper<PlayerRating>()
                .eq(PlayerRating::getUserId, userId)
                .eq(PlayerRating::getGameId, request.gameId())
                .eq(PlayerRating::getPlayerId, request.playerId()));
        LocalDateTime now = LocalDateTime.now();
        if (existing != null) {
            existing.setStars(starsValue);
            existing.setScore(scoreValue);
            existing.setUpdateTime(now);
            ratingMapper.updateById(existing);
        } else {
            PlayerRating rating = new PlayerRating();
            rating.setUserId(userId);
            rating.setGameId(request.gameId());
            rating.setPlayerId(request.playerId());
            rating.setStars(starsValue);
            rating.setScore(scoreValue);
            rating.setCreateTime(now);
            rating.setUpdateTime(now);
            ratingMapper.insert(rating);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("gameId", request.gameId());
        result.put("playerId", request.playerId());
        result.put("stars", starsValue);
        result.put("score", scoreValue);
        return result;
    }

    @Override
    public Map<String, Object> getGameRatings(Long gameId, Long currentUserId) {
        GameRecord game = gameId == null ? null : gameRecordMapper.selectById(gameId);
        if (game == null) {
            throw new BusinessException(ResultCode.GAME_NOT_FOUND);
        }

        List<PlayerRating> ratings = ratingMapper.selectList(
                new LambdaQueryWrapper<PlayerRating>().eq(PlayerRating::getGameId, gameId));
        Map<Long, List<PlayerRating>> byPlayer = new HashMap<>();
        for (PlayerRating r : ratings) {
            byPlayer.computeIfAbsent(r.getPlayerId(), k -> new ArrayList<>()).add(r);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("gameId", gameId);
        result.put("gameMvpPlayerId", null);
        result.put("homeMvpPlayerId", null);
        result.put("awayMvpPlayerId", null);

        Map<String, Object> boxscore = null;
        try {
            String response = httpUtil.get("/data/games/" + gameId + "/boxscore");
            boxscore = objectMapper.readValue(response, Map.class);
        } catch (Exception e) {
            log.warn("获取比赛球员数据失败（评分页可降级展示）: {}", e.getMessage());
            result.put("degraded", true);
        }

        if (boxscore != null && boxscore.get("homeTeam") instanceof Map<?, ?> homeRaw
                && boxscore.get("awayTeam") instanceof Map<?, ?> awayRaw) {
            Long homeMvp = enrichTeam(homeRaw, byPlayer, currentUserId);
            Long awayMvp = enrichTeam(awayRaw, byPlayer, currentUserId);
            Long gameMvp = pickBetterMvp(homeRaw, awayRaw, byPlayer, homeMvp, awayMvp);
            result.put("homeTeam", homeRaw);
            result.put("awayTeam", awayRaw);
            result.put("homeMvpPlayerId", homeMvp);
            result.put("awayMvpPlayerId", awayMvp);
            result.put("gameMvpPlayerId", gameMvp);
            markGameMvp(homeRaw, awayRaw, gameMvp);
        } else {
            // 兜底：没有 boxscore 时仍返回球队与评分聚合
            Team home = game.getHomeTeamId() == null ? null : teamMapper.selectById(game.getHomeTeamId());
            Team away = game.getAwayTeamId() == null ? null : teamMapper.selectById(game.getAwayTeamId());
            result.put("homeTeam", teamShell(home, game.getHomeTeamId()));
            result.put("awayTeam", teamShell(away, game.getAwayTeamId()));
        }
        return result;
    }

    private Map<String, Object> teamShell(Team team, Long teamId) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("teamId", teamId);
        m.put("teamName", team == null ? null : team.getTeamName());
        m.put("abbreviation", team == null ? null : team.getAbbreviation());
        m.put("players", new ArrayList<>());
        return m;
    }

    /**
     * 为某队球员补充均分 / 评分人数 / 我的评分，并返回该队 MVP 的 playerId。
     */
    private Long enrichTeam(Map<?, ?> teamMap, Map<Long, List<PlayerRating>> byPlayer, Long currentUserId) {
        Object playersObj = teamMap.get("players");
        if (!(playersObj instanceof List<?> players)) {
            return null;
        }
        Long mvpId = null;
        BigDecimal mvpScore = null;
        for (Object item : players) {
            if (!(item instanceof Map<?, ?> player)) {
                continue;
            }
            Long playerId = asLong(player.get("playerId"));
            @SuppressWarnings("unchecked")
            Map<String, Object> mutable = (Map<String, Object>) player;
            if (playerId == null) {
                mutable.put("avgScore", null);
                mutable.put("ratingCount", 0);
                mutable.put("myStars", null);
                mutable.put("isTeamMvp", false);
                mutable.put("isGameMvp", false);
                continue;
            }
            List<PlayerRating> list = byPlayer.getOrDefault(playerId, List.of());
            mutable.put("ratingCount", list.size());
            if (list.isEmpty()) {
                mutable.put("avgScore", null);
                mutable.put("myStars", null);
                mutable.put("isTeamMvp", false);
                mutable.put("isGameMvp", false);
                continue;
            }
            BigDecimal sum = BigDecimal.ZERO;
            BigDecimal myStars = null;
            for (PlayerRating r : list) {
                sum = sum.add(r.getScore() == null ? BigDecimal.ZERO : r.getScore());
                if (currentUserId != null && currentUserId.equals(r.getUserId())) {
                    myStars = r.getStars();
                }
            }
            BigDecimal avg = sum.divide(BigDecimal.valueOf(list.size()), 1, RoundingMode.HALF_UP);
            mutable.put("avgScore", avg);
            mutable.put("myStars", myStars);
            mutable.put("isTeamMvp", false);
            mutable.put("isGameMvp", false);
            if (mvpScore == null || avg.compareTo(mvpScore) > 0) {
                mvpScore = avg;
                mvpId = playerId;
            }
        }
        if (mvpId != null) {
            markTeamMvp(teamMap, mvpId);
        }
        return mvpId;
    }

    private void markTeamMvp(Map<?, ?> teamMap, Long mvpId) {
        Object playersObj = teamMap.get("players");
        if (!(playersObj instanceof List<?> players)) {
            return;
        }
        for (Object item : players) {
            if (item instanceof Map<?, ?> p && mvpId.equals(asLong(p.get("playerId")))) {
                @SuppressWarnings("unchecked")
                Map<String, Object> mutable = (Map<String, Object>) p;
                mutable.put("isTeamMvp", true);
            }
        }
    }

    private Long pickBetterMvp(Map<?, ?> homeRaw, Map<?, ?> awayRaw,
                               Map<Long, List<PlayerRating>> byPlayer, Long homeMvp, Long awayMvp) {
        BigDecimal homeAvg = avgOf(homeMvp, byPlayer);
        BigDecimal awayAvg = avgOf(awayMvp, byPlayer);
        if (homeAvg == null) {
            return awayMvp;
        }
        if (awayAvg == null) {
            return homeMvp;
        }
        return homeAvg.compareTo(awayAvg) >= 0 ? homeMvp : awayMvp;
    }

    private BigDecimal avgOf(Long playerId, Map<Long, List<PlayerRating>> byPlayer) {
        if (playerId == null) {
            return null;
        }
        List<PlayerRating> list = byPlayer.getOrDefault(playerId, List.of());
        if (list.isEmpty()) {
            return null;
        }
        BigDecimal sum = BigDecimal.ZERO;
        for (PlayerRating r : list) {
            sum = sum.add(r.getScore() == null ? BigDecimal.ZERO : r.getScore());
        }
        return sum.divide(BigDecimal.valueOf(list.size()), 1, RoundingMode.HALF_UP);
    }

    private void markGameMvp(Map<?, ?> homeRaw, Map<?, ?> awayRaw, Long gameMvpId) {
        if (gameMvpId == null) {
            return;
        }
        markTeamMvp(homeRaw, gameMvpId);
        markTeamMvp(awayRaw, gameMvpId);
        for (Map<?, ?> team : List.of(homeRaw, awayRaw)) {
            if (team.get("players") instanceof List<?> players) {
                for (Object item : players) {
                    if (item instanceof Map<?, ?> p && gameMvpId.equals(asLong(p.get("playerId")))) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> mutable = (Map<String, Object>) p;
                        mutable.put("isGameMvp", true);
                    }
                }
            }
        }
    }

    private Long asLong(Object value) {
        if (value instanceof Number n) {
            return n.longValue();
        }
        if (value instanceof String s && !s.isBlank()) {
            try {
                return Long.parseLong(s);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}
