package com.massage.ai.tokenizer;

import org.springframework.ai.content.MediaContent;
import org.springframework.ai.tokenizer.TokenCountEstimator;
import org.springframework.stereotype.Component;

/**
 * 客服场景 token 估算器（贴合百炼 qwen 中英混合特征）：
 * <ul>
 *   <li>中文（CJK）：1 汉字 ≈ 1 token</li>
 *   <li>英文/数字：约 3-4 字符 ≈ 1 token（取 0.3）</li>
 *   <li>标点/空白：按英文系数粗算</li>
 * </ul>
 * 明确说明：估算用于预算裁剪（粗粒度闸门），±15% 误差可接受；
 * 上线后用响应真实 usage 校准系数（Trace 已埋 usage，可离线回归）。
 * 选型理由：JTokkitTokenCountEstimator 按 OpenAI GPT 词表估算，对 qwen 偏差更大，且引入 jtokkit 依赖。
 */
@Component
public class ChatTokenCountEstimator implements TokenCountEstimator {

    /** 中文字符占位：1 汉字≈1 token */
    private static final double CJK_WEIGHT = 1.0;
    /** 非中文（英文/数字/标点/空白）：约 3.3 字符≈1 token */
    private static final double OTHER_WEIGHT = 0.3;

    @Override
    public int estimate(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        int cjk = 0;
        int other = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (isCjk(c)) {
                cjk++;
            } else {
                other++;
            }
        }
        return Math.max(1, (int) Math.ceil(cjk * CJK_WEIGHT + other * OTHER_WEIGHT));
    }

    @Override
    public int estimate(MediaContent content) {
        return content == null ? 0 : estimate(content.getText());
    }

    @Override
    public int estimate(Iterable<MediaContent> contents) {
        int total = 0;
        if (contents != null) {
            for (MediaContent content : contents) {
                total += estimate(content);
            }
        }
        return total;
    }

    private boolean isCjk(char c) {
        Character.UnicodeScript script = Character.UnicodeScript.of(c);
        return script == Character.UnicodeScript.HAN
                || script == Character.UnicodeScript.HIRAGANA
                || script == Character.UnicodeScript.KATAKANA
                || script == Character.UnicodeScript.HANGUL;
    }
}
