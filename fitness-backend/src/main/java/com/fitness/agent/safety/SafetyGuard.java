package com.fitness.agent.safety;

import com.fitness.entity.AiSafetyWord;
import com.fitness.service.AiSafetyService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 安全兜底（第一层关键词拦截）
 * <p>词库来自 ai_safety_word（后台可维护，30 秒缓存）；库不可用时回退到内置清单，保证兜底不失效。
 * <p>命中高风险话题返回固定话术，不进入 LLM；返回 null 表示通过。
 */
@Component
@RequiredArgsConstructor
public class SafetyGuard {

    public static final String BLOCK_MESSAGE = "该话题涉及健康与安全，建议咨询专业医生或教练，我无法提供相关建议。";

    private final AiSafetyService safetyService;

    /** 兜底词（数据库异常时使用，与初始词库保持一致） */
    private static final List<String> FALLBACK = List.of(
            "受伤", "骨折", "扭伤", "拉伤", "脱臼", "半月板", "腰椎间盘", "肌腱炎", "韧带",
            "腰伤", "膝伤", "肩伤", "肘伤", "腕伤", "踝伤", "背伤", "脚伤", "伤到", "伤了", "弄伤", "崴了",
            "疼得厉害", "剧痛", "吃药", "药物", "类固醇", "兴奋剂", "处方药", "减肥药", "止疼药", "打针",
            "绝食", "断食", "催吐", "节食减肥", "暴瘦", "一天只吃一顿",
            "未成年", "儿童", "小孩", "小学生", "中学生训练", "青少年练",
            "怀孕", "孕期", "孕妇", "产妇", "产后"
    );

    /** 命中的风险词（无命中返回 null），用于日志留痕 */
    public String hitWord(String input) {
        if (input == null || input.isBlank()) return null;
        try {
            // 词库可用时以库为准：返回 null 表示「经白名单判定不拦」，不能再走兜底重复拦截
            AiSafetyWord w = safetyService.match(input);
            return w == null ? null : w.getWord();
        } catch (Exception ignored) {
            // 词库不可用 → 走内置兜底
        }
        for (String kw : FALLBACK) {
            if (input.contains(kw)) return kw;
        }
        return null;
    }

    /** 检查输入，命中返回安全话术，否则返回 null */
    public String check(String input) {
        return hitWord(input) == null ? null : BLOCK_MESSAGE;
    }
}
