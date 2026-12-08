package com.nba.predict.common;

import org.springframework.beans.BeansException;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.stereotype.Component;

/**
 * Spring 上下文持有者。
 *
 * <p>Quartz 的 Job 实例由 JobFactory 通过无参构造创建，不走 Spring 的构造器注入，
 * 因此在 Job 中通过本类按类型取 Bean，避免依赖注入语义带来的空指针风险。</p>
 */
@Component
public class SpringContextHolder implements ApplicationContextAware {

    private static ApplicationContext context;

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        SpringContextHolder.context = applicationContext;
    }

    public static <T> T getBean(Class<T> type) {
        if (context == null) {
            throw new IllegalStateException("Spring 上下文尚未初始化");
        }
        return context.getBean(type);
    }

    public static ApplicationContext getContext() {
        return context;
    }
}
