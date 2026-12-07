package com.fitness.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fitness.agent.dto.AiCourseAction;
import com.fitness.agent.dto.AiCourseResult;
import com.fitness.agent.dto.AiPlanCourse;
import com.fitness.agent.rule.PlanAssembler;
import com.fitness.common.BusinessException;
import com.fitness.common.PageResult;
import com.fitness.common.ResultCode;
import com.fitness.dto.CoachPlanAssignRequest;
import com.fitness.dto.CoachPlanRequest;
import com.fitness.entity.Admin;
import com.fitness.entity.CheckIn;
import com.fitness.entity.CoachFeedback;
import com.fitness.entity.CoachMessage;
import com.fitness.entity.CoachPosture;
import com.fitness.entity.CoachStudent;
import com.fitness.entity.Course;
import com.fitness.entity.CourseAction;
import com.fitness.entity.PlanCourse;
import com.fitness.entity.TrainingPlan;
import com.fitness.entity.TrainingRecord;
import com.fitness.entity.User;
import com.fitness.mapper.AdminMapper;
import com.fitness.mapper.CheckInMapper;
import com.fitness.mapper.CoachFeedbackMapper;
import com.fitness.mapper.CoachMessageMapper;
import com.fitness.mapper.CoachPostureMapper;
import com.fitness.mapper.CoachStudentMapper;
import com.fitness.mapper.CourseActionMapper;
import com.fitness.mapper.CourseMapper;
import com.fitness.mapper.PlanCourseMapper;
import com.fitness.mapper.TrainingPlanMapper;
import com.fitness.mapper.TrainingRecordMapper;
import com.fitness.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 教练-学员交互服务：绑定关系、学员管理、计划管理、训练监督、沟通反馈
 */
@Service
@RequiredArgsConstructor
public class CoachService {

    /** 教练名下学员上限 */
    public static final int MAX_STUDENTS = 50;

    private final CoachStudentMapper coachStudentMapper;
    private final AdminCoachService adminCoachService;
    private final CoachMarketService coachMarketService;
    private final UserMapper userMapper;
    private final AdminMapper adminMapper;
    private final TrainingRecordMapper trainingRecordMapper;
    private final PlanAssembler planAssembler;
    private final CourseMapper courseMapper;
    private final CourseActionMapper courseActionMapper;
    private final TrainingPlanMapper planMapper;
    private final PlanCourseMapper planCourseMapper;
    private final CheckInMapper checkInMapper;
    private final CoachFeedbackMapper coachFeedbackMapper;
    private final CoachMessageMapper coachMessageMapper;
    private final CoachPostureMapper coachPostureMapper;

    // ------------------------------------------------------------------
    // 绑定关系（M1）
    // ------------------------------------------------------------------

    /**
     * 教练邀请学员（通过手机号或用户 ID），写入待确认记录
     */
    @Transactional
    public void invite(Long coachId, String phone, Long studentId) {
        Long sid = resolveStudentId(phone, studentId);

        // 排他校验：该学员已有绑定或待确认邀请
        CoachStudent existing = findAny(sid);
        if (existing != null) {
            if (existing.getStatus() != null && existing.getStatus() == 1) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "该学员已绑定其他教练，请先解绑");
            }
            throw new BusinessException(ResultCode.BAD_REQUEST, "该学员已有待处理邀请");
        }

        // 学员数上限校验（按档案配置，默认 50）
        long bound = countBound(coachId);
        int limit = adminCoachService.maxStudentsOf(coachId);
        if (bound >= limit) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "名下学员已达 " + limit + " 人上限");
        }

        CoachStudent cs = new CoachStudent();
        cs.setCoachId(coachId);
        cs.setStudentId(sid);
        cs.setStatus(0);
        coachStudentMapper.insert(cs);
    }

    /** 学员接受教练邀请 */
    @Transactional
    public void accept(Long studentId, Long coachId) {
        CoachStudent cs = coachStudentMapper.selectOne(new LambdaQueryWrapper<CoachStudent>()
                .eq(CoachStudent::getStudentId, studentId)
                .eq(CoachStudent::getCoachId, coachId)
                .eq(CoachStudent::getStatus, 0));
        if (cs == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "邀请不存在或已处理");
        }
        cs.setStatus(1);
        coachStudentMapper.updateById(cs);
    }

    /** 学员拒绝邀请（物理删除待确认记录） */
    @Transactional
    public void reject(Long studentId, Long coachId) {
        coachStudentMapper.delete(new LambdaQueryWrapper<CoachStudent>()
                .eq(CoachStudent::getStudentId, studentId)
                .eq(CoachStudent::getCoachId, coachId)
                .eq(CoachStudent::getStatus, 0));
    }

    /** 教练移除学员（解绑，物理删除） */
    @Transactional
    public void removeStudent(Long coachId, Long studentId) {
        coachStudentMapper.delete(new LambdaQueryWrapper<CoachStudent>()
                .eq(CoachStudent::getCoachId, coachId)
                .eq(CoachStudent::getStudentId, studentId));
    }

    /** 学员主动退出绑定 */
    @Transactional
    public void unbind(Long studentId) {
        coachStudentMapper.delete(new LambdaQueryWrapper<CoachStudent>()
                .eq(CoachStudent::getStudentId, studentId));
    }

    /** 已绑定学员数（status=1） */
    public long countBound(Long coachId) {
        Long c = coachStudentMapper.selectCount(new LambdaQueryWrapper<CoachStudent>()
                .eq(CoachStudent::getCoachId, coachId)
                .eq(CoachStudent::getStatus, 1));
        return c == null ? 0 : c;
    }

    /** 教练是否已绑定该学员（status=1） */
    public boolean isBound(Long coachId, Long studentId) {
        Long c = coachStudentMapper.selectCount(new LambdaQueryWrapper<CoachStudent>()
                .eq(CoachStudent::getCoachId, coachId)
                .eq(CoachStudent::getStudentId, studentId)
                .eq(CoachStudent::getStatus, 1));
        return c != null && c > 0;
    }

    /**
     * 隔离校验：教练必须已绑定该学员，否则抛越权异常；返回绑定关系
     */
    /** 学员未读聚合：未读消息 + 待处理教练邀请 */
    public java.util.Map<String, Object> unreadCounts(Long studentId) {
        long msgs = coachMessageMapper.selectCount(new LambdaQueryWrapper<CoachMessage>()
                .eq(CoachMessage::getStudentId, studentId).eq(CoachMessage::getReadFlag, 0));
        long invites = coachStudentMapper.selectCount(new LambdaQueryWrapper<CoachStudent>()
                .eq(CoachStudent::getStudentId, studentId).eq(CoachStudent::getStatus, 0)
                .eq(CoachStudent::getInitiator, 1));
        java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
        m.put("messages", msgs);
        m.put("invites", invites);
        m.put("total", msgs + invites);
        return m;
    }

    /** 学员标记全部消息已读 */
    public void markAllRead(Long studentId) {
        List<CoachMessage> list = coachMessageMapper.selectList(new LambdaQueryWrapper<CoachMessage>()
                .eq(CoachMessage::getStudentId, studentId).eq(CoachMessage::getReadFlag, 0));
        for (CoachMessage cm : list) {
            cm.setReadFlag(1);
            coachMessageMapper.updateById(cm);
        }
    }

    /** 学员端提交的绑定申请（教练端待办） */
    public java.util.List<java.util.Map<String, Object>> marketApplies(Long coachId) {
        return coachMarketService.coachApplies(coachId);
    }

    public void handleMarketApply(Long coachId, Long id, boolean accept) {
        coachMarketService.handleApply(coachId, id, accept);
    }

    /** 教练端：我的档案（无档案时自动建空档案） */
    public java.util.Map<String, Object> myProfile(Long coachId) {
        return adminCoachService.myProfile(coachId);
    }

    /** 教练端：提交档案，重新进入待审 */
    @Transactional
    public void submitProfile(Long coachId, com.fitness.dto.CoachProfileRequest req) {
        adminCoachService.submitByCoach(coachId, req);
    }

    public CoachStudent requireBound(Long coachId, Long studentId) {
        CoachStudent cs = coachStudentMapper.selectOne(new LambdaQueryWrapper<CoachStudent>()
                .eq(CoachStudent::getCoachId, coachId)
                .eq(CoachStudent::getStudentId, studentId)
                .eq(CoachStudent::getStatus, 1));
        if (cs == null) {
            throw new BusinessException(ResultCode.FORBIDDEN, "仅可访问名下已绑定学员的数据");
        }
        return cs;
    }

    /**
     * 学员端「我的教练绑定状态」：待确认邀请列表 + 已绑定教练
     */
    public Map<String, Object> getMyBinding(Long studentId) {
        List<CoachStudent> pending = coachStudentMapper.selectList(new LambdaQueryWrapper<CoachStudent>()
                .eq(CoachStudent::getStudentId, studentId)
                .eq(CoachStudent::getStatus, 0));
        CoachStudent bound = coachStudentMapper.selectOne(new LambdaQueryWrapper<CoachStudent>()
                .eq(CoachStudent::getStudentId, studentId)
                .eq(CoachStudent::getStatus, 1));

        Map<String, Object> data = new HashMap<>();
        data.put("invitations", pending.stream().map(cs -> {
            Map<String, Object> m = new HashMap<>();
            m.put("coachId", cs.getCoachId());
            m.put("coachName", coachName(cs.getCoachId()));
            m.put("initiator", cs.getInitiator());
            m.put("note", cs.getApplyNote());
            m.put("createTime", cs.getCreateTime());
            return m;
        }).toList());
        if (bound != null) {
            Map<String, Object> m = new HashMap<>();
            m.put("coachId", bound.getCoachId());
            m.put("coachName", coachName(bound.getCoachId()));
            m.put("groupName", bound.getGroupName());
            m.put("createTime", bound.getCreateTime());
            data.put("bound", m);
        } else {
            data.put("bound", null);
        }
        return data;
    }

    private String coachName(Long coachId) {
        Admin a = adminMapper.selectById(coachId);
        if (a == null) {
            return null;
        }
        return StringUtils.hasText(a.getNickname()) ? a.getNickname() : a.getUsername();
    }

    // ------------------------------------------------------------------
    // 学员管理（M2）
    // ------------------------------------------------------------------

    /** 教练名下学员列表（分页 + 关键词/分组筛选） */
    public PageResult<Map<String, Object>> listStudents(Long coachId, String keyword, String group, long page, long pageSize) {
        LambdaQueryWrapper<CoachStudent> w = new LambdaQueryWrapper<CoachStudent>()
                .eq(CoachStudent::getCoachId, coachId)
                .eq(CoachStudent::getStatus, 1);
        if (StringUtils.hasText(group)) {
            w.eq(CoachStudent::getGroupName, group);
        }
        if (StringUtils.hasText(keyword)) {
            List<Long> matched = userMapper.selectList(new LambdaQueryWrapper<User>()
                            .and(q -> q.like(User::getPhone, keyword).or().like(User::getNickname, keyword)))
                    .stream().map(User::getId).toList();
            if (matched.isEmpty()) {
                return PageResult.of(List.of(), 0, page, pageSize);
            }
            w.in(CoachStudent::getStudentId, matched);
        }
        w.orderByDesc(CoachStudent::getId);
        Page<CoachStudent> p = coachStudentMapper.selectPage(new Page<>(page, pageSize), w);
        List<Map<String, Object>> list = p.getRecords().stream().map(cs -> {
            User u = userMapper.selectById(cs.getStudentId());
            Map<String, Object> m = new HashMap<>();
            m.put("studentId", cs.getStudentId());
            m.put("nickname", u == null ? null : u.getNickname());
            m.put("avatar", u == null ? null : u.getAvatar());
            m.put("goal", u == null ? null : u.getGoal());
            m.put("level", u == null ? null : u.getLevel());
            m.put("tags", u == null ? null : u.getTags());
            m.put("groupName", cs.getGroupName());
            m.put("bindTime", cs.getCreateTime());
            m.put("trainCount", trainCount(cs.getStudentId()));
            m.put("recentTrainTime", recentTrainTime(cs.getStudentId()));
            return m;
        }).toList();
        return PageResult.of(list, p.getTotal(), page, pageSize);
    }

    /** 学员档案（目标/水平/禁忌/训练概览，手机号脱敏） */
    public Map<String, Object> getStudentProfile(Long coachId, Long studentId) {
        requireBound(coachId, studentId);
        User u = userMapper.selectById(studentId);
        if (u == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "学员不存在");
        }
        Map<String, Object> m = new HashMap<>();
        m.put("studentId", studentId);
        m.put("nickname", u.getNickname());
        m.put("avatar", u.getAvatar());
        m.put("phone", maskPhone(u.getPhone()));
        m.put("goal", u.getGoal());
        m.put("level", u.getLevel());
        m.put("tags", u.getTags());
        m.put("contraindication", u.getContraindication());
        m.put("preferParts", u.getPreferParts());
        m.put("trainCount", trainCount(studentId));
        m.put("recentTrainTime", recentTrainTime(studentId));
        m.put("totalDuration", totalDuration(studentId));
        return m;
    }

    /** 设置学员分组标签 */
    @Transactional
    public void setGroup(Long coachId, Long studentId, String groupName) {
        CoachStudent cs = requireBound(coachId, studentId);
        cs.setGroupName(groupName);
        coachStudentMapper.updateById(cs);
    }

    // ------------------------------------------------------------------
    // 计划管理（M3，按课程粒度）
    // ------------------------------------------------------------------

    public List<TrainingPlan> listTemplates(Long coachId) {
        return planMapper.selectList(new LambdaQueryWrapper<TrainingPlan>()
                .eq(TrainingPlan::getCoachId, coachId)
                .eq(TrainingPlan::getIsTemplate, 1)
                .orderByDesc(TrainingPlan::getId));
    }

    @Transactional
    public TrainingPlan createTemplate(Long coachId, CoachPlanRequest req) {
        TrainingPlan plan = new TrainingPlan();
        plan.setCoachId(coachId);
        plan.setName(req.getName());
        plan.setGoal(req.getGoal());
        plan.setLevel(req.getLevel());
        plan.setTags(req.getTags());
        plan.setIsTemplate(1);
        planMapper.insert(plan);
        savePlanCourses(plan.getId(), req.getCourses());
        return plan;
    }

    @Transactional
    public TrainingPlan updateTemplate(Long coachId, Long id, CoachPlanRequest req) {
        TrainingPlan plan = requireTemplate(coachId, id);
        plan.setName(req.getName());
        plan.setGoal(req.getGoal());
        plan.setLevel(req.getLevel());
        plan.setTags(req.getTags());
        planMapper.updateById(plan);
        planCourseMapper.delete(new LambdaQueryWrapper<PlanCourse>().eq(PlanCourse::getPlanId, id));
        savePlanCourses(id, req.getCourses());
        return plan;
    }

    @Transactional
    public void deleteTemplate(Long coachId, Long id) {
        requireTemplate(coachId, id);
        planMapper.deleteById(id);
        planCourseMapper.delete(new LambdaQueryWrapper<PlanCourse>().eq(PlanCourse::getPlanId, id));
    }

    /** 指派计划给绑定学员（单/批量），逐人返回结果明细 */
    @Transactional
    public List<Map<String, Object>> assign(Long coachId, CoachPlanAssignRequest req) {
        List<Map<String, Object>> results = new ArrayList<>();
        for (Long sid : req.getStudentIds()) {
            Map<String, Object> r = new HashMap<>();
            r.put("studentId", sid);
            try {
                requireBound(coachId, sid);
                TrainingPlan plan;
                if (req.getTemplateId() != null) {
                    plan = copyTemplateToStudent(coachId, sid, req.getTemplateId());
                } else if (req.getPlanDetail() != null) {
                    plan = buildPlan(coachId, sid, req.getPlanDetail());
                } else {
                    throw new BusinessException(ResultCode.BAD_REQUEST, "请指定模板或计划内容");
                }
                r.put("success", true);
                r.put("planId", plan.getId());
            } catch (BusinessException e) {
                r.put("success", false);
                r.put("message", e.getMessage());
            }
            results.add(r);
        }
        return results;
    }

    public List<Map<String, Object>> listAssigned(Long coachId, Long studentId) {
        LambdaQueryWrapper<TrainingPlan> w = new LambdaQueryWrapper<TrainingPlan>()
                .eq(TrainingPlan::getCoachId, coachId)
                .eq(TrainingPlan::getIsTemplate, 0);
        if (studentId != null) {
            w.eq(TrainingPlan::getUserId, studentId);
        }
        w.orderByDesc(TrainingPlan::getId);
        return planMapper.selectList(w).stream().map(p -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", p.getId());
            m.put("studentId", p.getUserId());
            m.put("name", p.getName());
            m.put("goal", p.getGoal());
            m.put("level", p.getLevel());
            m.put("tags", p.getTags());
            m.put("updateTime", p.getUpdateTime());
            User stu = userMapper.selectById(p.getUserId());
            m.put("studentName", stu == null ? null : stu.getNickname());
            return m;
        }).toList();
    }

    @Transactional
    public TrainingPlan adjustPlan(Long coachId, Long id, CoachPlanRequest req) {
        TrainingPlan plan = planMapper.selectById(id);
        if (plan == null || !coachId.equals(plan.getCoachId())
                || (plan.getIsTemplate() != null && plan.getIsTemplate() == 1)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "仅可调整自己指派的计划");
        }
        plan.setName(req.getName());
        plan.setGoal(req.getGoal());
        plan.setLevel(req.getLevel());
        plan.setTags(req.getTags());
        planMapper.updateById(plan);
        planCourseMapper.delete(new LambdaQueryWrapper<PlanCourse>().eq(PlanCourse::getPlanId, id));
        savePlanCourses(id, req.getCourses());
        return plan;
    }

    /** 周期化学习计划：复用 AI 私教规则引擎生成多周计划并指派给学员 */
    @Transactional
    public Map<String, Object> generateCyclePlan(Long coachId, Long studentId, Integer goal,
                                                 Integer level, Integer weeks, List<String> equipment) {
        requireBound(coachId, studentId);
        User stu = userMapper.selectById(studentId);
        int g = goal != null ? goal : (stu != null && stu.getGoal() != null ? stu.getGoal() : 1);
        int l = level != null ? level : (stu != null && stu.getLevel() != null ? stu.getLevel() : 1);
        int wks = weeks != null ? weeks : PlanAssembler.DEFAULT_WEEKS;
        List<String> contra = splitContra(stu);

        List<AiPlanCourse> pcs = planAssembler.assemble(g, l, equipment, null, contra, null, wks);
        TrainingPlan plan = new TrainingPlan();
        plan.setUserId(studentId);
        plan.setCoachId(coachId);
        plan.setName("教练周期计划(" + wks + "周)");
        plan.setGoal(g);
        plan.setLevel(l);
        plan.setTags("教练周期计划," + wks + "周");
        plan.setIsTemplate(0);
        planMapper.insert(plan);

        List<Map<String, Object>> days = new ArrayList<>();
        for (AiPlanCourse pc : pcs) {
            Long courseId = saveCoachCourse(studentId, pc.getCourse(), g, l);
            PlanCourse rel = new PlanCourse();
            rel.setPlanId(plan.getId());
            rel.setCourseId(courseId);
            rel.setDayNo(pc.getDayNo());
            rel.setWeek(pc.getWeek());
            rel.setSort(pc.getDayNo());
            planCourseMapper.insert(rel);

            Map<String, Object> d = new HashMap<>();
            d.put("dayNo", pc.getDayNo());
            d.put("week", pc.getWeek());
            d.put("courseId", courseId);
            d.put("courseName", pc.getCourse().getName());
            days.add(d);
        }
        Map<String, Object> data = new HashMap<>();
        data.put("planId", plan.getId());
        data.put("name", plan.getName());
        data.put("days", days);
        return data;
    }

    private TrainingPlan requireTemplate(Long coachId, Long id) {
        TrainingPlan plan = planMapper.selectById(id);
        if (plan == null || plan.getIsTemplate() == null || plan.getIsTemplate() != 1
                || !coachId.equals(plan.getCoachId())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "模板不存在");
        }
        return plan;
    }

    private TrainingPlan copyTemplateToStudent(Long coachId, Long studentId, Long templateId) {
        TrainingPlan t = requireTemplate(coachId, templateId);
        TrainingPlan plan = new TrainingPlan();
        plan.setUserId(studentId);
        plan.setCoachId(coachId);
        plan.setName(t.getName());
        plan.setGoal(t.getGoal());
        plan.setLevel(t.getLevel());
        plan.setCycle(t.getCycle());
        plan.setTags(t.getTags());
        plan.setCover(t.getCover());
        plan.setIsTemplate(0);
        planMapper.insert(plan);
        for (PlanCourse tc : planCourseMapper.selectList(new LambdaQueryWrapper<PlanCourse>()
                .eq(PlanCourse::getPlanId, templateId).orderByAsc(PlanCourse::getDayNo).orderByAsc(PlanCourse::getSort))) {
            PlanCourse pc = new PlanCourse();
            pc.setPlanId(plan.getId());
            pc.setCourseId(tc.getCourseId());
            pc.setDayNo(tc.getDayNo());
            pc.setWeek(tc.getWeek());
            pc.setSort(tc.getSort());
            planCourseMapper.insert(pc);
        }
        return plan;
    }

    private TrainingPlan buildPlan(Long coachId, Long studentId, CoachPlanRequest detail) {
        TrainingPlan plan = new TrainingPlan();
        plan.setUserId(studentId);
        plan.setCoachId(coachId);
        plan.setName(detail.getName());
        plan.setGoal(detail.getGoal());
        plan.setLevel(detail.getLevel());
        plan.setTags(detail.getTags());
        plan.setIsTemplate(0);
        planMapper.insert(plan);
        savePlanCourses(plan.getId(), detail.getCourses());
        return plan;
    }

    private void savePlanCourses(Long planId, List<CoachPlanRequest.CourseItem> courses) {
        for (CoachPlanRequest.CourseItem item : courses) {
            PlanCourse pc = new PlanCourse();
            pc.setPlanId(planId);
            pc.setCourseId(item.getCourseId());
            pc.setDayNo(item.getDayNo() == null ? 1 : item.getDayNo());
            pc.setWeek(item.getWeek());
            pc.setSort(item.getSort() == null ? 0 : item.getSort());
            planCourseMapper.insert(pc);
        }
    }

    /** 教练生成课程落库（course + course_action），归属学员、status=4 仅本人可见 */
    private Long saveCoachCourse(Long studentId, AiCourseResult result, int goal, int level) {
        Course c = new Course();
        c.setName(result.getName());
        c.setCategory(goalName(goal));
        c.setPart(result.getCoveredParts() != null && !result.getCoveredParts().isEmpty()
                ? result.getCoveredParts().get(0) : "全身");
        c.setIntro(result.getNote());
        c.setDifficulty(level);
        c.setDuration(result.getDuration());
        c.setCalorie(result.getCalorie());
        c.setUserId(studentId);
        c.setStatus(4);
        c.setViewCount(0);
        c.setFavoriteCount(0);
        c.setLikeCount(0);
        courseMapper.insert(c);

        int sort = 1;
        if (result.getActions() != null) {
            for (AiCourseAction a : result.getActions()) {
                if (a.getActionId() == null) {
                    continue;
                }
                CourseAction ca = new CourseAction();
                ca.setCourseId(c.getId());
                ca.setActionId(a.getActionId());
                ca.setSort(sort++);
                ca.setSets(a.getSets());
                ca.setReps(a.getReps());
                courseActionMapper.insert(ca);
            }
        }
        return c.getId();
    }

    private String goalName(int goal) {
        return switch (goal) {
            case 2 -> "减脂";
            case 3 -> "塑形";
            default -> "增肌";
        };
    }

    private List<String> splitContra(User stu) {
        List<String> contra = new ArrayList<>();
        if (stu != null && stu.getContraindication() != null && !stu.getContraindication().isBlank()) {
            for (String c : stu.getContraindication().split(",")) {
                String t = c.trim();
                if (!t.isEmpty()) {
                    contra.add(t);
                }
            }
        }
        return contra;
    }

    // ------------------------------------------------------------------
    // 训练监督（M4）
    // ------------------------------------------------------------------

    public List<TrainingRecord> listRecords(Long coachId, Long studentId) {
        requireBound(coachId, studentId);
        return trainingRecordMapper.selectList(new LambdaQueryWrapper<TrainingRecord>()
                .eq(TrainingRecord::getUserId, studentId)
                .orderByDesc(TrainingRecord::getStartTime));
    }

    public Map<String, Object> checkin(Long coachId, Long studentId) {
        requireBound(coachId, studentId);
        List<CheckIn> list = checkInMapper.selectList(new LambdaQueryWrapper<CheckIn>()
                .eq(CheckIn::getUserId, studentId).orderByDesc(CheckIn::getCheckDate));
        List<LocalDate> dates = list.stream().map(CheckIn::getCheckDate).distinct().sorted().toList();
        Map<String, Object> data = new HashMap<>();
        data.put("dates", dates);
        data.put("total", dates.size());
        data.put("streak", consecutiveDays(list.stream().map(CheckIn::getCheckDate).distinct().toList()));
        return data;
    }

    public Map<String, Object> completeRate(Long coachId, Long studentId, Long planId) {
        requireBound(coachId, studentId);
        Long should = planCourseMapper.selectCount(new LambdaQueryWrapper<PlanCourse>()
                .eq(PlanCourse::getPlanId, planId));
        LambdaQueryWrapper<TrainingRecord> w = new LambdaQueryWrapper<TrainingRecord>()
                .eq(TrainingRecord::getUserId, studentId);
        if (planId != null) {
            w.eq(TrainingRecord::getPlanId, planId);
        }
        Long done = trainingRecordMapper.selectCount(w);
        int shouldVal = should == null ? 0 : should.intValue();
        int doneVal = done == null ? 0 : done.intValue();
        Map<String, Object> data = new HashMap<>();
        data.put("should", shouldVal);
        data.put("done", doneVal);
        data.put("rate", shouldVal > 0 ? Math.round(doneVal * 1000.0 / shouldVal) / 10.0 : 0);
        return data;
    }

    private int consecutiveDays(List<LocalDate> dates) {
        if (dates == null || dates.isEmpty()) {
            return 0;
        }
        Set<LocalDate> set = new HashSet<>(dates);
        LocalDate cursor = dates.get(dates.size() - 1);
        int streak = 0;
        while (set.contains(cursor)) {
            streak++;
            cursor = cursor.minusDays(1);
        }
        return streak;
    }

    // ------------------------------------------------------------------
    // 沟通反馈（M5）
    // ------------------------------------------------------------------

    public List<CoachFeedback> listFeedback(Long coachId, Long studentId) {
        LambdaQueryWrapper<CoachFeedback> w = new LambdaQueryWrapper<CoachFeedback>()
                .eq(CoachFeedback::getCoachId, coachId);
        if (studentId != null) {
            w.eq(CoachFeedback::getStudentId, studentId);
        }
        w.orderByDesc(CoachFeedback::getId);
        return coachFeedbackMapper.selectList(w);
    }

    public void replyFeedback(Long coachId, Long feedbackId, String reply) {
        CoachFeedback f = coachFeedbackMapper.selectById(feedbackId);
        if (f == null || !coachId.equals(f.getCoachId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权点评该反馈");
        }
        f.setReply(reply);
        f.setReplyTime(LocalDateTime.now());
        coachFeedbackMapper.updateById(f);
    }

    public void submitFeedback(Long studentId, Long recordId, Integer difficulty, String content) {
        CoachStudent cs = requireBoundCoach(studentId);
        CoachFeedback f = new CoachFeedback();
        f.setCoachId(cs.getCoachId());
        f.setStudentId(studentId);
        f.setRecordId(recordId);
        f.setDifficulty(difficulty);
        f.setContent(content);
        coachFeedbackMapper.insert(f);
    }

    public List<CoachFeedback> listMyFeedback(Long studentId) {
        return coachFeedbackMapper.selectList(new LambdaQueryWrapper<CoachFeedback>()
                .eq(CoachFeedback::getStudentId, studentId).orderByDesc(CoachFeedback::getId));
    }

    public List<CoachMessage> listMessages(Long coachId, Long studentId) {
        // 把学员发来的未读标记已读
        coachMessageMapper.selectList(new LambdaQueryWrapper<CoachMessage>()
                        .eq(CoachMessage::getCoachId, coachId)
                        .eq(CoachMessage::getStudentId, studentId)
                        .eq(CoachMessage::getSenderType, 2)
                        .eq(CoachMessage::getReadFlag, 0))
                .forEach(m -> {
                    m.setReadFlag(1);
                    coachMessageMapper.updateById(m);
                });
        return coachMessageMapper.selectList(new LambdaQueryWrapper<CoachMessage>()
                .eq(CoachMessage::getCoachId, coachId)
                .eq(CoachMessage::getStudentId, studentId)
                .orderByAsc(CoachMessage::getId));
    }

    public void sendMessage(Long coachId, Long studentId, String content, String image) {
        requireBound(coachId, studentId);
        CoachMessage m = new CoachMessage();
        m.setCoachId(coachId);
        m.setStudentId(studentId);
        m.setSenderType(1);
        m.setContent(content);
        m.setImage(image);
        m.setReadFlag(0);
        coachMessageMapper.insert(m);
    }

    public List<CoachMessage> listMyMessages(Long studentId) {
        CoachStudent cs = requireBoundCoach(studentId);
        // 纯读取，不自动置已读：首页轮询也调用本接口，避免误清未读红点；已读由 PUT /messages/read 显式触发
        return coachMessageMapper.selectList(new LambdaQueryWrapper<CoachMessage>()
                .eq(CoachMessage::getCoachId, cs.getCoachId())
                .eq(CoachMessage::getStudentId, studentId)
                .orderByAsc(CoachMessage::getId));
    }

    public void sendMessageToCoach(Long studentId, String content, String image) {
        CoachStudent cs = requireBoundCoach(studentId);
        CoachMessage m = new CoachMessage();
        m.setCoachId(cs.getCoachId());
        m.setStudentId(studentId);
        m.setSenderType(2);
        m.setContent(content);
        m.setImage(image);
        m.setReadFlag(0);
        coachMessageMapper.insert(m);
    }

    public List<CoachPosture> listPostures(Long coachId, Long studentId) {
        LambdaQueryWrapper<CoachPosture> w = new LambdaQueryWrapper<CoachPosture>()
                .eq(CoachPosture::getCoachId, coachId);
        if (studentId != null) {
            w.eq(CoachPosture::getStudentId, studentId);
        }
        w.orderByDesc(CoachPosture::getId);
        return coachPostureMapper.selectList(w);
    }

    public void replyPosture(Long coachId, Long postureId, String reply, String replyImage) {
        CoachPosture p = coachPostureMapper.selectById(postureId);
        if (p == null || !coachId.equals(p.getCoachId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权点评该姿势记录");
        }
        p.setReply(reply);
        p.setReplyImage(replyImage);
        p.setReplyTime(LocalDateTime.now());
        coachPostureMapper.updateById(p);
    }

    public void submitPosture(Long studentId, Integer mediaType, String mediaUrls, String description) {
        CoachStudent cs = requireBoundCoach(studentId);
        CoachPosture p = new CoachPosture();
        p.setCoachId(cs.getCoachId());
        p.setStudentId(studentId);
        p.setMediaType(mediaType);
        p.setMediaUrls(mediaUrls);
        p.setDescription(description);
        coachPostureMapper.insert(p);
    }

    public List<CoachPosture> listMyPostures(Long studentId) {
        return coachPostureMapper.selectList(new LambdaQueryWrapper<CoachPosture>()
                .eq(CoachPosture::getStudentId, studentId).orderByDesc(CoachPosture::getId));
    }

    private CoachStudent requireBoundCoach(Long studentId) {
        CoachStudent cs = coachStudentMapper.selectOne(new LambdaQueryWrapper<CoachStudent>()
                .eq(CoachStudent::getStudentId, studentId)
                .eq(CoachStudent::getStatus, 1));
        if (cs == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "尚未绑定教练");
        }
        return cs;
    }

    // ------------------------------------------------------------------
    // 内部辅助
    // ------------------------------------------------------------------

    private long trainCount(Long userId) {
        Long c = trainingRecordMapper.selectCount(new LambdaQueryWrapper<TrainingRecord>()
                .eq(TrainingRecord::getUserId, userId));
        return c == null ? 0 : c;
    }

    private Object recentTrainTime(Long userId) {
        List<TrainingRecord> rs = trainingRecordMapper.selectList(new LambdaQueryWrapper<TrainingRecord>()
                .eq(TrainingRecord::getUserId, userId)
                .orderByDesc(TrainingRecord::getCreateTime)
                .last("LIMIT 1"));
        return rs.isEmpty() ? null : rs.get(0).getCreateTime();
    }

    private int totalDuration(Long userId) {
        List<TrainingRecord> rs = trainingRecordMapper.selectList(new LambdaQueryWrapper<TrainingRecord>()
                .eq(TrainingRecord::getUserId, userId));
        return rs.stream().mapToInt(r -> r.getDuration() == null ? 0 : r.getDuration()).sum();
    }

    /** 手机号脱敏：138****0001 */
    private String maskPhone(String phone) {
        if (!StringUtils.hasText(phone) || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    private Long resolveStudentId(String phone, Long studentId) {
        if (studentId != null) {
            User u = userMapper.selectById(studentId);
            if (u == null) {
                throw new BusinessException(ResultCode.NOT_FOUND, "学员不存在");
            }
            return studentId;
        }
        if (StringUtils.hasText(phone)) {
            User u = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getPhone, phone));
            if (u == null) {
                throw new BusinessException(ResultCode.NOT_FOUND, "该手机号未注册");
            }
            return u.getId();
        }
        throw new BusinessException(ResultCode.BAD_REQUEST, "请提供手机号或用户 ID");
    }

    private CoachStudent findAny(Long studentId) {
        return coachStudentMapper.selectOne(new LambdaQueryWrapper<CoachStudent>()
                .eq(CoachStudent::getStudentId, studentId));
    }
}
