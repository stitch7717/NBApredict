package com.nba.predict.common;

/**
 * 远程调用上下文：标记当前调用来源（接口入口 / 定时任务名），用于埋点归因。
 */
public final class CallContext {

    private static final ThreadLocal<String> CALLER = ThreadLocal.withInitial(() -> "api");

    private CallContext() {
    }

    public static void set(String caller) {
        CALLER.set(caller == null ? "api" : caller);
    }

    public static String get() {
        return CALLER.get();
    }

    public static void clear() {
        CALLER.remove();
    }
}
