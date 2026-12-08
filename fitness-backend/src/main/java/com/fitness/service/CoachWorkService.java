package com.fitness.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fitness.common.BusinessException;
import com.fitness.common.ResultCode;
import com.fitness.dto.CoachRemindRequest;
import com.fitness.entity.CoachMessage;
import com.fitness.entity.CoachStudent;
import com.fitness.mapper.CoachMessageMapper;
import com.fitness.mapper.CoachStudentMapper;
import com.fitness.mapper.CoachWorkMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 教练工作台、风险学员预警与批量催练。
 */
@Service
@RequiredArgsConstructor
public class CoachWorkService {

    private static final String REMIND_PREFIX = "【催练】";
    private static final int REMIND_BATCH_LIMIT = 20;
    private static final int REMIND_CONTENT_LIMIT = 100;

    private static final Map<String, String> TEMPLATES = Map.of(
            "care", "最近几天没看到你训练，身体还好吗？有不适或时间紧张随时和我说，我们一起把节奏调回来。",
            "plan", "这周的训练计划别落下，先完成今天的一节课，做完我帮你看动作细节和强度。",
            "invite", "本周还有可约时段，想上课的话在「我的教练」里直接预约，我这边给你安排。"
    );

    private final CoachWorkMapper workMapper;
    private final CoachStudentMapper coachStudentMapper;
    private final CoachMessageMapper coachMessageMapper;

    /** 工作台聚合：指标 + 待办 + 高风险 Top3 */
    public Map<String, Object> dashboard(Long coachId) {
        Map<String, Object> data = new LinkedHashMap<>();
        Map<String, Object> m = workMapper.dashboard(coachId);
        data.putAll(m == null ? Map.of() : m);

        List<Map<String, Object>> risk = workMapper.riskStudents(coachId);
        data.put("riskCount", risk.size());
        data.put("riskTop", risk.size() > 3 ? new ArrayList<>(risk.subList(0, 3)) : risk);

        long students = toLong(m == null ? null : m.get("studentCount"));
        long active = toLong(m == null ? null : m.get("activeCount"));
        // 活跃率：分母为 0 时返回 null，前端显示「—」而非 0
        data.put("activeRate", students > 0 ? Math.round(active * 1000.0 / students) / 10.0 : null);

        long reply = toLong(m == null ? null : m.get("pendingReply"));
        long apply = toLong(m == null ? null : m.get("pendingApply"));
        long posture = toLong(m == null ? null : m.get("pendingPosture"));
        long booking = toLong(m == null ? null : m.get("pendingBooking"));
        data.put("todoCount", reply + apply + posture + booking);
        return data;
    }

    /** 风险学员列表（7~13 关注 / 14~29 预警 / >=30 流失） */
    public List<Map<String, Object>> riskStudents(Long coachId) {
        List<Map<String, Object>> rows = workMapper.riskStudents(coachId);
        rows.forEach(r -> {
            long days = toLong(r.get("daysNoTrain"));
            String level = days >= 30 ? "流失" : days >= 14 ? "预警" : "关注";
            r.put("riskLevel", level);
        });
        return rows;
    }

    /** 批量催练：<=20 人，24 小时内同一学员最多 1 次 */
    @Transactional
    public Map<String, Object> remind(Long coachId, CoachRemindRequest req) {
        if (req == null || req.getStudentIds() == null || req.getStudentIds().isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请选择要提醒的学员");
        }
        List<Long> ids = req.getStudentIds().stream().distinct().toList();
        if (ids.size() > REMIND_BATCH_LIMIT) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "单次最多提醒 " + REMIND_BATCH_LIMIT + " 人");
        }

        String content = req.getContent();
        if (content == null || content.isBlank()) {
            content = TEMPLATES.getOrDefault(req.getTemplate(), TEMPLATES.get("care"));
        }
        content = content.trim();
        if (content.length() > REMIND_CONTENT_LIMIT) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "提醒文案不超过 " + REMIND_CONTENT_LIMIT + " 字");
        }

        int sent = 0;
        List<Long> skipped = new ArrayList<>();
        LocalDateTime since = LocalDateTime.now().minusHours(24);

        for (Long sid : ids) {
            CoachStudent cs = coachStudentMapper.selectOne(new LambdaQueryWrapper<CoachStudent>()
                    .eq(CoachStudent::getCoachId, coachId)
                    .eq(CoachStudent::getStudentId, sid)
                    .eq(CoachStudent::getStatus, 1).last("LIMIT 1"));
            if (cs == null) continue;

            Long recent = coachMessageMapper.selectCount(new LambdaQueryWrapper<CoachMessage>()
                    .eq(CoachMessage::getCoachId, coachId)
                    .eq(CoachMessage::getStudentId, sid)
                    .eq(CoachMessage::getSenderType, 1)
                    .eq(CoachMessage::getMsgType, 2)
                    .likeRight(CoachMessage::getContent, REMIND_PREFIX)
                    .ge(CoachMessage::getCreateTime, since));
            if (recent != null && recent > 0) {
                skipped.add(sid);
                continue;
            }

            CoachMessage msg = new CoachMessage();
            msg.setCoachId(coachId);
            msg.setStudentId(sid);
            msg.setSenderType(1);
            msg.setMsgType(2);
            msg.setContent(REMIND_PREFIX + content);
            msg.setReadFlag(0);
            coachMessageMapper.insert(msg);
            sent++;
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("sent", sent);
        res.put("skipped", skipped.size());
        res.put("skippedIds", skipped);
        return res;
    }

    private long toLong(Object v) {
        return v instanceof Number n ? n.longValue() : 0L;
    }
}
