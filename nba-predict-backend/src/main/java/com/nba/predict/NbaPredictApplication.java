package com.nba.predict;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 启动类。
 *
 * <p>定时任务已从 Spring @Scheduled 迁移到 Quartz（JDBC JobStore 持久化 + 集群），
 * 任务定义与触发器存放在 QRTZ_* 表中，可在运行时通过 /api/task/** 接口运维，
 * 因此不再需要 @EnableScheduling。</p>
 */
@SpringBootApplication
@MapperScan("com.nba.predict.mapper")
public class NbaPredictApplication {

    public static void main(String[] args) {
        SpringApplication.run(NbaPredictApplication.class, args);
    }
}
