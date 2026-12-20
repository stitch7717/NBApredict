package com.nba.predict.util;

import com.nba.predict.common.ResultCode;
import com.nba.predict.exception.BusinessException;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 敏感词过滤：读取 classpath:sensitive-words.txt（每行一个词，# 开头为注释）。
 */
@Slf4j
@Component
public class SensitiveWordFilter {

    private final List<String> words = new ArrayList<>();

    @PostConstruct
    public void load() {
        ClassPathResource resource = new ClassPathResource("sensitive-words.txt");
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String word = line.trim();
                if (!word.isEmpty() && !word.startsWith("#")) {
                    words.add(word.toLowerCase(Locale.ROOT));
                }
            }
            log.info("已加载敏感词 {} 个", words.size());
        } catch (Exception e) {
            log.warn("敏感词词表加载失败，使用内置兜底词: {}", e.getMessage());
            words.addAll(List.of("赌博", "博彩", "色情", "暴力", "诈骗", "fuck"));
        }
    }

    /** 命中敏感词则抛业务异常（内容不合规，不入库） */
    public void check(String... texts) {
        if (texts == null) {
            return;
        }
        for (String text : texts) {
            if (text == null) {
                continue;
            }
            String lower = text.toLowerCase(Locale.ROOT);
            for (String word : words) {
                if (!word.isEmpty() && lower.contains(word)) {
                    throw new BusinessException(ResultCode.SENSITIVE_WORD);
                }
            }
        }
    }
}
