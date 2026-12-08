package com.nba.predict.common.cache;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Redis 缓存读写封装。
 *
 * <p>所有方法都吞掉 Redis 异常并降级为「缓存不可用」：缓存故障时读直接回源数据库，
 * 写直接丢弃，不会让 Redis 抖动把主链路带崩。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RedisCacheService {

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public <T> T get(String key, Class<T> type) {
        try {
            String json = redisTemplate.opsForValue().get(key);
            if (json == null) {
                return null;
            }
            return objectMapper.readValue(json, type);
        } catch (Exception e) {
            log.warn("读取缓存失败，降级回源 key={}: {}", key, e.getMessage());
            return null;
        }
    }

    public <T> T get(String key, TypeReference<T> typeReference) {
        try {
            String json = redisTemplate.opsForValue().get(key);
            if (json == null) {
                return null;
            }
            return objectMapper.readValue(json, typeReference);
        } catch (Exception e) {
            log.warn("读取缓存失败，降级回源 key={}: {}", key, e.getMessage());
            return null;
        }
    }

    public void set(String key, Object value, Duration ttl) {
        try {
            redisTemplate.opsForValue().set(key, objectMapper.writeValueAsString(value), ttl);
        } catch (Exception e) {
            log.warn("写入缓存失败，忽略 key={}: {}", key, e.getMessage());
        }
    }

    public void evict(String key) {
        try {
            redisTemplate.delete(key);
        } catch (Exception e) {
            log.warn("删除缓存失败，忽略 key={}: {}", key, e.getMessage());
        }
    }

    /** 按前缀批量失效（数据更新后调用），使用 SCAN 而非 KEYS，避免阻塞 Redis */
    public void evictByPrefix(String prefix) {
        try (Cursor<String> cursor = redisTemplate.scan(
                ScanOptions.scanOptions().match(prefix + "*").count(200).build())) {
            List<String> keys = new ArrayList<>();
            while (cursor.hasNext()) {
                keys.add(cursor.next());
            }
            if (!keys.isEmpty()) {
                redisTemplate.delete(keys);
                log.info("已失效缓存 {} 个，前缀={}", keys.size(), prefix);
            }
        } catch (Exception e) {
            log.warn("按前缀失效缓存失败 prefix={}: {}", prefix, e.getMessage());
        }
    }
}
