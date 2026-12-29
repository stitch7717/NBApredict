package com.nba.predict.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nba.predict.common.CallContext;
import com.nba.predict.config.AlgorithmConfig;
import com.nba.predict.entity.RemoteCallLog;
import com.nba.predict.mapper.RemoteCallLogMapper;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 算法服务（Python FastAPI）HTTP 客户端。
 *
 * <p>治理能力：连接/读取超时 → 失败重试 → 熔断快速失败 → 调用埋点。
 * 熔断打开或调用失败时抛 {@link IOException}，由各业务 Service 捕获后走降级返回，
 * 主业务链路不受影响。</p>
 */
@Slf4j
@Component
public class HttpUtil {

    private final AlgorithmConfig algorithmConfig;
    private final ObjectMapper objectMapper;
    private final OkHttpClient httpClient;
    private final CircuitBreaker circuitBreaker;
    private final RemoteCallLogMapper remoteCallLogMapper;

    public HttpUtil(AlgorithmConfig algorithmConfig,
                    ObjectMapper objectMapper,
                    CircuitBreaker circuitBreaker,
                    RemoteCallLogMapper remoteCallLogMapper) {
        this.algorithmConfig = algorithmConfig;
        this.objectMapper = objectMapper;
        this.circuitBreaker = circuitBreaker;
        this.remoteCallLogMapper = remoteCallLogMapper;
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(algorithmConfig.getConnectTimeout(), TimeUnit.MILLISECONDS)
                .readTimeout(algorithmConfig.getReadTimeout(), TimeUnit.MILLISECONDS)
                .writeTimeout(10, TimeUnit.SECONDS)
                .build();
    }

    /** GET 请求 */
    public String get(String path) throws IOException {
        return execute(withInternalToken(new Request.Builder()
                .url(algorithmConfig.getBaseUrl() + path))
                .get()
                .build(), path, null);
    }

    /** GET 请求带参数 */
    public String get(String path, Map<String, String> params) throws IOException {
        HttpUrl.Builder urlBuilder = HttpUrl.parse(algorithmConfig.getBaseUrl() + path).newBuilder();
        if (params != null) {
            params.forEach(urlBuilder::addQueryParameter);
        }
        return execute(withInternalToken(new Request.Builder()
                .url(urlBuilder.build()))
                .get()
                .build(), path, params == null ? null : objectMapper.writeValueAsString(params));
    }

    /** POST 请求 */
    public String post(String path, Object body) throws IOException {
        String json = objectMapper.writeValueAsString(body);
        RequestBody requestBody = RequestBody.create(json, MediaType.parse("application/json; charset=utf-8"));
        return execute(withInternalToken(new Request.Builder()
                .url(algorithmConfig.getBaseUrl() + path))
                .post(requestBody)
                .build(), path, json);
    }

    private Request.Builder withInternalToken(Request.Builder builder) {
        String token = algorithmConfig.getInternalToken();
        if (token != null && !token.isBlank()) {
            builder.header("X-Internal-Token", token);
        }
        return builder;
    }

    /** 熔断器当前状态，供监控接口读取 */
    public CircuitBreaker getCircuitBreaker() {
        return circuitBreaker;
    }

    private String execute(Request request, String path, String requestParams) throws IOException {
        long start = System.currentTimeMillis();
        String method = request.method();

        // 1) 熔断器打开：直接快速失败，不占用线程与连接
        if (!circuitBreaker.allowRequest()) {
            record(method, path, requestParams, "CIRCUIT_OPEN", null,
                    System.currentTimeMillis() - start, 0, "熔断器打开，快速失败");
            throw new IOException("算法服务熔断中，稍后重试");
        }

        // 2) 带重试的真实调用
        int maxRetry = algorithmConfig.getRetryCount();
        IOException lastException = null;
        Integer lastStatus = null;
        int attempts = 0;

        for (int i = 0; i <= maxRetry; i++) {
            attempts = i + 1;
            try (Response response = httpClient.newCall(request).execute()) {
                lastStatus = response.code();
                if (response.isSuccessful() && response.body() != null) {
                    String body = response.body().string();
                    circuitBreaker.recordSuccess();
                    record(method, path, requestParams, "SUCCESS", lastStatus,
                            System.currentTimeMillis() - start, i, null);
                    return body;
                }
                lastException = new IOException("请求失败: " + response.code());
            } catch (IOException e) {
                lastException = e;
                if (i < maxRetry) {
                    log.warn("算法调用失败，第{}次重试: {}", i + 1, e.getMessage());
                    try {
                        Thread.sleep(algorithmConfig.getRetryInterval());
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
        }

        circuitBreaker.recordFailure();
        record(method, path, requestParams, "FAIL", lastStatus,
                System.currentTimeMillis() - start, attempts - 1,
                lastException == null ? "未知错误" : lastException.getMessage());
        throw lastException;
    }

    private void record(String method, String path, String requestParams, String status,
                        Integer httpStatus, long durationMs, int retryCount, String errorMsg) {
        try {
            RemoteCallLog entity = new RemoteCallLog();
            entity.setCaller(CallContext.get());
            entity.setMethod(method);
            entity.setPath(path);
            entity.setRequestParams(truncate(requestParams, 2000));
            entity.setStatus(status);
            entity.setHttpStatus(httpStatus);
            entity.setDurationMs(durationMs);
            entity.setRetryCount(retryCount);
            entity.setErrorMsg(truncate(errorMsg, 1000));
            entity.setCreateTime(LocalDateTime.now());
            remoteCallLogMapper.insert(entity);
        } catch (Exception e) {
            // 埋点失败不能影响主链路
            log.warn("记录远程调用埋点失败: {}", e.getMessage());
        }
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
