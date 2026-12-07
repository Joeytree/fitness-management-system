package com.fitness.service;

import com.fitness.common.BusinessException;
import com.fitness.common.ResultCode;
import com.fitness.entity.KnowledgeChunk;
import com.fitness.entity.KnowledgeDoc;
import com.fitness.entity.KnowledgeQa;
import com.fitness.mapper.KnowledgeChunkMapper;
import com.fitness.mapper.KnowledgeDocMapper;
import com.fitness.mapper.KnowledgeQaMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * F-03 引用详情：用户点开答案引用卡片时查看原文。
 * <p>只返回已发布内容（FAQ status=1 / 文档 status=2 / 切片 status=1），下架即不可查看。
 */
@Service
@RequiredArgsConstructor
public class AiCitationService {

    private final KnowledgeChunkMapper chunkMapper;
    private final KnowledgeDocMapper docMapper;
    private final KnowledgeQaMapper qaMapper;

    public Map<String, Object> detail(Long chunkId) {
        if (chunkId == null) throw new BusinessException(ResultCode.BAD_REQUEST, "缺少引用标识");
        KnowledgeChunk c = chunkMapper.selectById(chunkId);
        if (c == null || c.getStatus() == null || c.getStatus() != 1) {
            throw new BusinessException(ResultCode.NOT_FOUND, "引用内容不存在或已下线");
        }
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("chunkId", c.getId());
        d.put("sourceType", c.getSourceType());
        d.put("title", c.getTitle());
        d.put("content", c.getContent());

        if (c.getSourceType() != null && c.getSourceType() == 2) {
            KnowledgeDoc doc = docMapper.selectById(c.getSourceId());
            if (doc == null || doc.getStatus() == null || doc.getStatus() != 2) {
                throw new BusinessException(ResultCode.NOT_FOUND, "引用文档已下线");
            }
            d.put("category", doc.getCategory());
            d.put("source", doc.getTitle());
            d.put("docTitle", doc.getTitle());
        } else {
            KnowledgeQa qa = qaMapper.selectById(c.getSourceId());
            if (qa == null || qa.getStatus() == null || qa.getStatus() != 1) {
                throw new BusinessException(ResultCode.NOT_FOUND, "引用知识已下线");
            }
            d.put("category", qa.getCategory());
            d.put("source", qa.getSource());
            d.put("question", qa.getQuestion());
            d.put("answer", qa.getAnswer());
        }
        d.put("disclaimer", "以上内容仅供一般性参考，具体请结合自身情况或咨询专业人士。");
        return d;
    }
}
