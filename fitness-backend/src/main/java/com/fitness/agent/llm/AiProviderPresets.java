package com.fitness.agent.llm;

import java.util.List;

/**
 * 国产主流大模型的 OpenAI 兼容预置。
 * 后台新增配置时按 provider 自动带出 baseUrl 与候选模型，仍可手动改写。
 */
public final class AiProviderPresets {

    public record Preset(String code, String label, String baseUrl, List<String> models, String keyHint) {}

    public static final List<Preset> ALL = List.of(
            new Preset("deepseek", "DeepSeek 深度求索", "https://api.deepseek.com/v1",
                    List.of("deepseek-v4-flash", "deepseek-v4-pro"), "sk-"),
            new Preset("qwen", "通义千问（阿里云百炼）", "https://dashscope.aliyuncs.com/compatible-mode/v1",
                    List.of("qwen-plus", "qwen-max", "qwen-turbo", "qwen-long"), "sk-"),
            new Preset("kimi", "Kimi（月之暗面）", "https://api.moonshot.cn/v1",
                    List.of("moonshot-v1-8k", "moonshot-v1-32k", "moonshot-v1-128k"), "sk-"),
            new Preset("zhipu", "智谱 GLM", "https://open.bigmodel.cn/api/paas/v4",
                    List.of("glm-4-plus", "glm-4-air", "glm-4-flash"), "id.secret"),
            new Preset("doubao", "豆包（火山方舟）", "https://ark.cn-beijing.volces.com/api/v3",
                    List.of("doubao-pro-32k", "doubao-lite-32k"), "填写推理接入点 ID 作为模型名"),
            new Preset("hunyuan", "腾讯混元", "https://api.hunyuan.cloud.tencent.com/v1",
                    List.of("hunyuan-turbo", "hunyuan-large"), "sk-"),
            new Preset("ernie", "文心一言（百度千帆）", "https://qianfan.baidubce.com/v2",
                    List.of("ernie-4.0-8k", "ernie-speed-128k"), "bce-v3/..."),
            new Preset("custom", "自定义（OpenAI 兼容）", "",
                    List.of(), "任何 OpenAI 兼容服务的 Key")
    );

    private AiProviderPresets() {
    }
}
