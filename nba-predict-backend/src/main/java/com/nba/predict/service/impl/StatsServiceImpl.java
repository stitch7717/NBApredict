package com.nba.predict.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nba.predict.entity.ForumComment;
import com.nba.predict.entity.ForumLike;
import com.nba.predict.entity.ForumPost;
import com.nba.predict.entity.UserPrediction;
import com.nba.predict.mapper.ForumCommentMapper;
import com.nba.predict.mapper.ForumLikeMapper;
import com.nba.predict.mapper.ForumPostMapper;
import com.nba.predict.mapper.UserMapper;
import com.nba.predict.mapper.UserPredictionMapper;
import com.nba.predict.service.StatsService;
import com.nba.predict.util.HttpUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class StatsServiceImpl implements StatsService {

    private final HttpUtil httpUtil;
    private final ObjectMapper objectMapper;
    private final UserPredictionMapper predictionMapper;
    private final UserMapper userMapper;
    private final ForumPostMapper postMapper;
    private final ForumCommentMapper commentMapper;
    private final ForumLikeMapper likeMapper;

    @Override
    public Map<String, Object> modelMetrics() {
        try {
            String response = httpUtil.get("/data/stats/model");
            return objectMapper.readValue(response, Map.class);
        } catch (Exception e) {
            log.warn("获取模型指标失败: {}", e.getMessage());
            Map<String, Object> fallback = new LinkedHashMap<>();
            fallback.put("degraded", true);
            fallback.put("message", "算法服务暂不可用，无法获取模型指标");
            return fallback;
        }
    }

    @Override
    public Map<String, Object> personalStats(Long userId, String range) {
        String r = range == null ? "all" : range.trim().toLowerCase();
        LocalDateTime start = switch (r) {
            case "7" -> LocalDateTime.now().minusDays(7);
            case "30" -> LocalDateTime.now().minusDays(30);
            default -> null;
        };
        LambdaQueryWrapper<UserPrediction> wrapper = new LambdaQueryWrapper<UserPrediction>()
                .eq(UserPrediction::getUserId, userId);
        if (start != null) {
            wrapper.ge(UserPrediction::getCreateTime, start);
        }
        List<UserPrediction> rows = predictionMapper.selectList(wrapper);
        int total = rows.size();
        int settled = 0;
        int hit = 0;
        int miss = 0;
        for (UserPrediction p : rows) {
            if ("HIT".equalsIgnoreCase(p.getResult())) {
                settled++;
                hit++;
            } else if ("MISS".equalsIgnoreCase(p.getResult())) {
                settled++;
                miss++;
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("range", r);
        result.put("totalPredict", total);
        result.put("settled", settled);
        result.put("hitCount", hit);
        result.put("missCount", miss);
        double rate = settled <= 0 ? 0.0 : BigDecimal.valueOf((double) hit / settled)
                .setScale(4, RoundingMode.HALF_UP).doubleValue();
        result.put("hitRate", rate);
        return result;
    }

    @Override
    public Map<String, Object> communityStats() {
        LocalDateTime todayStart = LocalDate.now().atStartOfDay();

        Long todayPosts = postMapper.selectCount(new LambdaQueryWrapper<ForumPost>()
                .eq(ForumPost::getIsDeleted, 0)
                .ge(ForumPost::getCreateTime, todayStart));
        Long todayComments = commentMapper.selectCount(new LambdaQueryWrapper<ForumComment>()
                .eq(ForumComment::getIsDeleted, 0)
                .ge(ForumComment::getCreateTime, todayStart));

        Set<Long> activeUsers = new HashSet<>();
        List<ForumPost> posts = postMapper.selectList(new LambdaQueryWrapper<ForumPost>()
                .eq(ForumPost::getIsDeleted, 0).ge(ForumPost::getCreateTime, todayStart));
        posts.forEach(p -> activeUsers.add(p.getUserId()));
        List<ForumComment> comments = commentMapper.selectList(new LambdaQueryWrapper<ForumComment>()
                .eq(ForumComment::getIsDeleted, 0).ge(ForumComment::getCreateTime, todayStart));
        comments.forEach(c -> activeUsers.add(c.getUserId()));
        List<ForumLike> likes = likeMapper.selectList(new LambdaQueryWrapper<ForumLike>()
                .ge(ForumLike::getCreateTime, todayStart));
        likes.forEach(l -> activeUsers.add(l.getUserId()));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("todayPosts", todayPosts == null ? 0 : todayPosts);
        result.put("todayComments", todayComments == null ? 0 : todayComments);
        result.put("todayActiveUsers", activeUsers.size());
        result.put("totalPosts", postMapper.selectCount(new LambdaQueryWrapper<ForumPost>().eq(ForumPost::getIsDeleted, 0)));
        result.put("totalComments", commentMapper.selectCount(new LambdaQueryWrapper<ForumComment>().eq(ForumComment::getIsDeleted, 0)));
        result.put("totalUsers", userMapper.selectCount(null));
        return result;
    }
}
