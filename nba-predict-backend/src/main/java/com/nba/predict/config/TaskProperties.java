package com.nba.predict.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 定时任务与远程调用相关配置，对应 application.yml 中的 task.*。
 */
@Data
@Component
@ConfigurationProperties(prefix = "task")
public class TaskProperties {

    /** 数据库锁最长持有时间（秒），到期自动释放 */
    private long lockLeaseSeconds = 900;

    private CircuitBreaker circuitBreaker = new CircuitBreaker();

    @Data
    public static class CircuitBreaker {
        /** 连续失败多少次后打开熔断 */
        private int failureThreshold = 5;
        /** 熔断器打开后冷却多久（秒），冷却结束进入半开 */
        private long openSeconds = 30;
        /** 半开状态下放行的探测次数 */
        private int halfOpenPermits = 2;
    }
}
