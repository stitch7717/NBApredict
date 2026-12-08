package com.nba.predict.scheduler;

import com.nba.predict.util.HttpUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * 模型优化类任务（权重自动优化、数据源评估）。
 *
 * <p>调度由 Quartz 触发，业务动作与锁、日志解耦在 {@link TaskRunner}。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OptimizationTask {

    public static final String TASK_WEIGHT = "weight_optimization";
    public static final String TASK_DATASOURCE = "datasource_evaluation";

    private final HttpUtil httpUtil;
    private final TaskRunner taskRunner;

    /** 每周一 04:00：权重自动优化 */
    public boolean runWeightOptimization(String triggerType, String owner) {
        return taskRunner.run(TASK_WEIGHT, "OPTIMIZATION", triggerType, owner, () -> {
            Map<String, Object> request = new HashMap<>();
            request.put("type", "weight");
            return httpUtil.post("/algorithm/config/optimize", request);
        });
    }

    /** 每周一 05:00：数据源质量评估 */
    public boolean runDataSourceEvaluation(String triggerType, String owner) {
        return taskRunner.run(TASK_DATASOURCE, "OPTIMIZATION", triggerType, owner,
                () -> httpUtil.get("/algorithm/datasource/evaluate"));
    }
}
