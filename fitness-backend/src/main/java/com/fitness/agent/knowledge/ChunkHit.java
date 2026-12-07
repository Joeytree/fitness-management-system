package com.fitness.agent.knowledge;

import lombok.Data;

/**
 * 检索命中项（含原始全文得分）
 */
@Data
public class ChunkHit {
    private Long id;
    private Integer sourceType;
    private Long sourceId;
    private Integer chunkNo;
    private String title;
    private String content;
    private String keywords;
    private Integer charLen;
    private Double score;
    /** 问题与条目标题互为包含关系时为 true（精确命中），直接给满分 */
    private boolean exactMatch;

    /** 综合置信度（由 KnowledgeRetriever 填充）：精确命中=1；有关键词命中则信任全文分；
     *  无关键词命中则大幅降权，用于压掉跨域误召回。 */
    private Double adjusted;

    public void setExactMatch(boolean exactMatch) {
        this.exactMatch = exactMatch;
    }

    public boolean isExactMatch() {
        return exactMatch;
    }

    /** 对外使用的置信度：优先取综合分 */
    public double adjustedConfidence() {
        return adjusted == null ? confidence() : adjusted;
    }

    /** 归一化置信度：标题覆盖率高→1.0；其余 score/(score+6)，上限 0.84，
     *  保证只有「问法基本就是这条目」才会直接作答，其余走受控生成。 */
    public double confidence() {
        if (exactMatch) return 1d;
        double sc = score == null ? 0d : score;
        if (sc <= 0) return 0d;
        return Math.min(0.84d, sc / (sc + 6d));
    }
}
