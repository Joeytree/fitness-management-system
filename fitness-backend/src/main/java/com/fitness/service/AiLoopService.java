package com.fitness.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fitness.common.BusinessException;
import com.fitness.common.PageResult;
import com.fitness.common.ResultCode;
import com.fitness.dto.KnowledgeQaRequest;
import com.fitness.entity.AiHandoff;
import com.fitness.entity.AiQaFeedback;
import com.fitness.entity.AiQaLog;
import com.fitness.entity.AiUnknownQuestion;
import com.fitness.entity.CoachStudent;
import com.fitness.mapper.AiHandoffMapper;
import com.fitness.mapper.AiQaFeedbackMapper;
import com.fitness.mapper.AiQaLogMapper;
import com.fitness.mapper.AiUnknownQuestionMapper;
import com.fitness.mapper.CoachStudentMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 反馈闭环：答案反馈 → 采纳成草稿；未命中池 → 草稿/人工/忽略；转人工工单 → 教练回复。
 */
@Service
@RequiredArgsConstructor
public class AiLoopService {

    private final AiQaFeedbackMapper feedbackMapper;
    private final AiQaLogMapper logMapper;
    private final AiUnknownQuestionMapper unknownMapper;
    private final AiHandoffMapper handoffMapper;
    private final CoachStudentMapper coachStudentMapper;
    private final KnowledgeQaService qaService;

    // ---------------------------------------------------------------- 用户端
    @Transactional
    public void feedback(Long userId, Long logId, Integer type, String reasonCode, String content) {
        if (logId == null) throw new BusinessException(ResultCode.BAD_REQUEST, "缺少问答记录");
        if (type == null || type < 1 || type > 3) throw new BusinessException(ResultCode.BAD_REQUEST, "反馈类型不合法");
        AiQaLog log = logMapper.selectById(logId);
        if (log == null) throw new BusinessException(ResultCode.NOT_FOUND, "问答记录不存在");
        if (!log.getUserId().equals(userId)) throw new BusinessException(ResultCode.FORBIDDEN, "无权评价该回答");

        AiQaFeedback exist = feedbackMapper.selectOne(new LambdaQueryWrapper<AiQaFeedback>()
                .eq(AiQaFeedback::getLogId, logId).eq(AiQaFeedback::getUserId, userId).last("LIMIT 1"));
        if (exist != null) {
            exist.setType(type);
            exist.setReasonCode(reasonCode);
            exist.setContent(content);
            feedbackMapper.updateById(exist);
        } else {
            AiQaFeedback fb = new AiQaFeedback();
            fb.setLogId(logId);
            fb.setUserId(userId);
            fb.setType(type);
            fb.setReasonCode(reasonCode);
            fb.setContent(content);
            fb.setStatus(0);
            fb.setCreateTime(LocalDateTime.now());
            feedbackMapper.insert(fb);
        }
        log.setFeedback(type == 1 ? 1 : 2);
        logMapper.updateById(log);
    }

    @Transactional
    public Long handoff(Long userId, Long logId, String reason) {
        AiQaLog log = logId == null ? null : logMapper.selectById(logId);
        if (log == null) throw new BusinessException(ResultCode.NOT_FOUND, "问答记录不存在");
        if (!log.getUserId().equals(userId)) throw new BusinessException(ResultCode.FORBIDDEN, "无权操作该记录");

        AiHandoff exist = handoffMapper.selectOne(new LambdaQueryWrapper<AiHandoff>()
                .eq(AiHandoff::getLogId, logId)
                .eq(AiHandoff::getUserId, userId)
                .in(AiHandoff::getStatus, 0, 1)
                .last("LIMIT 1"));
        if (exist != null) return exist.getId();

        AiHandoff ho = new AiHandoff();
        ho.setLogId(logId);
        ho.setUserId(userId);
        ho.setQuestion(log.getQuestion());
        ho.setAiAnswer(log.getAnswer());
        // 已绑定教练则自动派单；未绑定留待分配（管理员指派），避免工单黑洞
        ho.setCoachId(resolveCoach(userId));
        ho.setStatus(0);
        ho.setCreateTime(LocalDateTime.now());
        handoffMapper.insert(ho);
        log.setHandoff(1);
        logMapper.updateById(log);
        return ho.getId();
    }

    /** 取学员当前绑定教练（coach_student.status=1），无绑定返回 null */
    private Long resolveCoach(Long userId) {
        CoachStudent bind = coachStudentMapper.selectOne(new LambdaQueryWrapper<CoachStudent>()
                .eq(CoachStudent::getStudentId, userId)
                .eq(CoachStudent::getStatus, 1)
                .last("LIMIT 1"));
        return bind == null ? null : bind.getCoachId();
    }

    // ---------------------------------------------------------------- 后台：反馈
    public PageResult<AiQaFeedback> pageFeedback(Integer status, long page, long pageSize) {
        LambdaQueryWrapper<AiQaFeedback> w = new LambdaQueryWrapper<AiQaFeedback>().orderByDesc(AiQaFeedback::getId);
        if (status != null) w.eq(AiQaFeedback::getStatus, status);
        Page<AiQaFeedback> r = feedbackMapper.selectPage(new Page<>(page, pageSize), w);
        return PageResult.of(r.getRecords(), r.getTotal(), page, pageSize);
    }

    /** 采纳：按原问题 + 纠错内容生成知识草稿；忽略：仅留痕 */
    @Transactional
    public Long handleFeedback(Long id, Integer status, Long adminId, String note) {
        AiQaFeedback fb = feedbackMapper.selectById(id);
        if (fb == null) throw new BusinessException(ResultCode.NOT_FOUND, "反馈不存在");
        fb.setStatus(status);
        fb.setHandlerId(adminId);
        fb.setHandleTime(LocalDateTime.now());
        fb.setHandleNote(note);
        Long qaId = null;
        if (status != null && status == 1) {
            AiQaLog log = logMapper.selectById(fb.getLogId());
            if (log != null) {
                KnowledgeQaRequest req = new KnowledgeQaRequest();
                req.setCategory("待分类");
                req.setQuestion(log.getQuestion());
                String answer = StringUtils.hasText(fb.getContent()) ? fb.getContent() : log.getAnswer();
                req.setAnswer(StringUtils.hasText(answer) ? answer : "待补充标准答复");
                req.setSource("用户反馈采纳");
                req.setStatus(0);
                qaId = qaService.create(req, adminId);
                fb.setHandleNote((note == null ? "" : note + "；") + "生成知识草稿 #" + qaId);
            }
        }
        feedbackMapper.updateById(fb);
        return qaId;
    }

    // ---------------------------------------------------------------- 后台：未命中
    public PageResult<AiUnknownQuestion> pageUnknown(Integer status, long page, long pageSize) {
        LambdaQueryWrapper<AiUnknownQuestion> w = new LambdaQueryWrapper<AiUnknownQuestion>()
                .orderByDesc(AiUnknownQuestion::getLastTime);
        if (status != null) w.eq(AiUnknownQuestion::getStatus, status);
        Page<AiUnknownQuestion> r = unknownMapper.selectPage(new Page<>(page, pageSize), w);
        return PageResult.of(r.getRecords(), r.getTotal(), page, pageSize);
    }

    /** handleType: 1 转草稿 2 转人工 3 忽略 */
    @Transactional
    public Long handleUnknown(Long id, Integer handleType, Long adminId, String note) {
        AiUnknownQuestion u = unknownMapper.selectById(id);
        if (u == null) throw new BusinessException(ResultCode.NOT_FOUND, "问题不存在");
        u.setHandleType(handleType);
        u.setHandleNote(note);
        u.setAssigneeId(adminId);
        Long created = null;
        if (handleType != null && handleType == 1) {
            KnowledgeQaRequest req = new KnowledgeQaRequest();
            req.setCategory("待分类");
            req.setQuestion(u.getQuestion());
            req.setAnswer("待补充标准答复（来源于未命中问题池）");
            req.setStatus(0);
            created = qaService.create(req, adminId);
            u.setStatus(1);
            u.setHandleNote("生成知识草稿 #" + created);
        } else if (handleType != null && handleType == 2) {
            AiHandoff ho = new AiHandoff();
            ho.setQuestion(u.getQuestion());
            ho.setUserId(0L);
            ho.setStatus(0);
            ho.setCreateTime(LocalDateTime.now());
            handoffMapper.insert(ho);
            created = ho.getId();
            u.setStatus(2);
            u.setHandleNote("转人工工单 #" + created);
        } else {
            u.setStatus(3);
        }
        unknownMapper.updateById(u);
        return created;
    }

    // ---------------------------------------------------------------- 后台：工单
    public PageResult<AiHandoff> pageHandoff(Integer status, long page, long pageSize) {
        LambdaQueryWrapper<AiHandoff> w = new LambdaQueryWrapper<AiHandoff>().orderByDesc(AiHandoff::getId);
        if (status != null) w.eq(AiHandoff::getStatus, status);
        Page<AiHandoff> r = handoffMapper.selectPage(new Page<>(page, pageSize), w);
        return PageResult.of(r.getRecords(), r.getTotal(), page, pageSize);
    }

    @Transactional
    public void acceptHandoff(Long id, Long coachId) {
        AiHandoff ho = requireHandoff(id);
        ho.setCoachId(coachId);
        ho.setStatus(1);
        handoffMapper.updateById(ho);
    }

    @Transactional
    public void replyHandoff(Long id, String answer, Long coachId) {
        if (!StringUtils.hasText(answer)) throw new BusinessException(ResultCode.BAD_REQUEST, "回复内容不能为空");
        AiHandoff ho = requireHandoff(id);
        ho.setCoachAnswer(answer);
        ho.setCoachId(coachId);
        ho.setStatus(2);
        ho.setReplyTime(LocalDateTime.now());
        handoffMapper.updateById(ho);
    }

    @Transactional
    public void closeHandoff(Long id) {
        AiHandoff ho = requireHandoff(id);
        ho.setStatus(3);
        handoffMapper.updateById(ho);
    }

    private AiHandoff requireHandoff(Long id) {
        AiHandoff ho = handoffMapper.selectById(id);
        if (ho == null) throw new BusinessException(ResultCode.NOT_FOUND, "工单不存在");
        return ho;
    }

    /** 用户查看自己的工单（小程序「我的提问」用） */
    public List<AiHandoff> myHandoffs(Long userId) {
        return handoffMapper.selectList(new LambdaQueryWrapper<AiHandoff>()
                .eq(AiHandoff::getUserId, userId).orderByDesc(AiHandoff::getId).last("LIMIT 20"));
    }
}
