package com.nba.predict.util;

import com.nba.predict.config.TaskProperties;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * 轻量级熔断器（CLOSED → OPEN → HALF_OPEN）。
 *
 * <p>算法服务（Python FastAPI）不可用时，连续失败达到阈值即打开熔断，冷却期内直接快速失败，
 * 由调用方走降级返回，避免把线程池和数据库连接拖死在超时等待上。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CircuitBreaker {

    public enum State { CLOSED, OPEN, HALF_OPEN }

    private final TaskProperties taskProperties;

    private final AtomicInteger consecutiveFailures = new AtomicInteger(0);
    private final AtomicInteger halfOpenPermits = new AtomicInteger(0);

    @Getter
    private volatile State state = State.CLOSED;

    private volatile long openUntil = 0L;

    /** 是否允许发起真实调用 */
    public boolean allowRequest() {
        if (state == State.CLOSED) {
            return true;
        }
        long now = System.currentTimeMillis();
        if (state == State.OPEN) {
            if (now < openUntil) {
                return false;
            }
            synchronized (this) {
                if (state == State.OPEN && System.currentTimeMillis() >= openUntil) {
                    state = State.HALF_OPEN;
                    halfOpenPermits.set(taskProperties.getCircuitBreaker().getHalfOpenPermits());
                    log.warn("熔断器进入半开状态，放行 {} 次探测请求", halfOpenPermits.get());
                }
            }
        }
        // HALF_OPEN：只放行有限次探测
        return halfOpenPermits.getAndDecrement() > 0;
    }

    public void recordSuccess() {
        consecutiveFailures.set(0);
        if (state != State.CLOSED) {
            state = State.CLOSED;
            log.info("熔断器恢复为关闭状态");
        }
    }

    public void recordFailure() {
        int failures = consecutiveFailures.incrementAndGet();
        int threshold = taskProperties.getCircuitBreaker().getFailureThreshold();
        if (state == State.HALF_OPEN || failures >= threshold) {
            openUntil = System.currentTimeMillis() + taskProperties.getCircuitBreaker().getOpenSeconds() * 1000L;
            if (state != State.OPEN) {
                log.warn("熔断器打开：连续失败 {} 次，冷却 {} 秒", failures,
                        taskProperties.getCircuitBreaker().getOpenSeconds());
            }
            state = State.OPEN;
        }
    }

    public int consecutiveFailures() {
        return consecutiveFailures.get();
    }
}
