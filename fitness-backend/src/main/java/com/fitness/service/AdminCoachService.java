package com.fitness.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fitness.common.BusinessException;
import com.fitness.common.PageResult;
import com.fitness.common.ResultCode;
import com.fitness.dto.CoachAuditRequest;
import com.fitness.dto.CoachProfileRequest;
import com.fitness.entity.Admin;
import com.fitness.entity.CoachMessage;
import com.fitness.entity.CoachProfile;
import com.fitness.entity.CoachStudent;
import com.fitness.entity.Role;
import com.fitness.mapper.AdminCoachMapper;
import com.fitness.mapper.AdminMapper;
import com.fitness.mapper.CoachMessageMapper;
import com.fitness.mapper.CoachProfileMapper;
import com.fitness.mapper.CoachStudentMapper;
import com.fitness.mapper.RoleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 超管视角的教练档案：列表 / 详情 / 限额编辑 / 资质审核。
 * 审核通过前强制校验必填项，避免「空档案上架」。
 */
@Service
@RequiredArgsConstructor
public class AdminCoachService {

    private final AdminCoachMapper adminCoachMapper;
    private final CoachProfileMapper profileMapper;
    private final AdminMapper adminMapper;
    private final RoleMapper roleMapper;
    private final CoachStudentMapper coachStudentMapper;
    private final CoachMessageMapper coachMessageMapper;

    public PageResult<Map<String, Object>> page(String keyword, Integer auditStatus, Integer acceptStatus,
                                                long page, long pageSize) {
        long p = page <= 0 ? 1 : page;
        long size = pageSize <= 0 ? 10 : Math.min(pageSize, 100);
        List<Map<String, Object>> rows = adminCoachMapper.pageProfiles(
                keyword, auditStatus, acceptStatus, (p - 1) * size, size);
        long total = adminCoachMapper.countProfiles(keyword, auditStatus, acceptStatus);
        return PageResult.of(rows, total, p, size);
    }

    public Map<String, Object> detail(Long coachId) {
        requireCoach(coachId);
        Map<String, Object> data = adminCoachMapper.profileOf(coachId);
        if (data == null) throw new BusinessException(ResultCode.NOT_FOUND, "教练不存在");
        return data;
    }

    /** 编辑服务上限 / 接单状态 / 擅长（审核字段不可改） */
    @Transactional
    public void updateLimit(Long coachId, Map<String, Object> body) {
        requireCoach(coachId);
        CoachProfile profile = ensureProfile(coachId);

        Object max = body.get("maxStudents");
        if (max != null) {
            int v = Integer.parseInt(String.valueOf(max));
            if (v < 1 || v > 200) throw new BusinessException(ResultCode.BAD_REQUEST, "服务上限需在 1~200 之间");
            long bound = adminCoachMapper.profileOf(coachId) == null ? 0
                    : Long.parseLong(String.valueOf(
                    adminCoachMapper.profileOf(coachId).getOrDefault("studentCount", 0)));
            if (v < bound) throw new BusinessException(ResultCode.BAD_REQUEST, "服务上限不能小于当前带教数 " + bound);
            profile.setMaxStudents(v);
        }
        Object accept = body.get("acceptStatus");
        if (accept != null) profile.setAcceptStatus(Integer.parseInt(String.valueOf(accept)));
        Object specialties = body.get("specialties");
        if (specialties != null) profile.setSpecialties(String.valueOf(specialties));
        profileMapper.updateById(profile);
    }

    /** 审核：通过前校验档案完整性 */
    @Transactional
    public void audit(Long coachId, CoachAuditRequest req, Long adminId) {
        requireCoach(coachId);
        if (req.getStatus() == null || (req.getStatus() != 1 && req.getStatus() != 2)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "审核状态只能是 1 通过 / 2 驳回");
        }
        CoachProfile profile = ensureProfile(coachId);
        if (req.getStatus() == 1) {
            if (!StringUtils.hasText(profile.getSpecialties())) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "擅长领域未填写，不能通过审核");
            }
            if (!StringUtils.hasText(profile.getIntro()) || profile.getIntro().trim().length() < 50) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "简介不足 50 字，不能通过审核");
            }
        }
        profile.setAuditStatus(req.getStatus());
        profile.setAuditNote(req.getNote());
        profile.setAuditBy(adminId);
        profile.setAuditTime(LocalDateTime.now());
        profileMapper.updateById(profile);
    }

    /** 教练端提交档案后重新进入待审 */
    @Transactional
    public void submitByCoach(Long coachId, CoachProfileRequest req) {
        CoachProfile profile = ensureProfile(coachId);
        profile.setAvatar(req.getAvatar());
        profile.setSpecialties(req.getSpecialties());
        profile.setYears(req.getYears());
        profile.setCertificates(req.getCertificates());
        profile.setIntro(req.getIntro());
        profile.setAuditStatus(0);
        profile.setAuditNote(null);
        profileMapper.updateById(profile);
    }

    public Map<String, Object> myProfile(Long coachId) {
        CoachProfile p = ensureProfile(coachId);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("coachId", p.getCoachId());
        m.put("avatar", p.getAvatar());
        m.put("specialties", p.getSpecialties());
        m.put("years", p.getYears());
        m.put("certificates", p.getCertificates());
        m.put("intro", p.getIntro());
        m.put("maxStudents", p.getMaxStudents());
        m.put("acceptStatus", p.getAcceptStatus());
        m.put("auditStatus", p.getAuditStatus());
        m.put("auditNote", p.getAuditNote());
        return m;
    }

    public int maxStudentsOf(Long coachId) {
        CoachProfile p = profileMapper.selectOne(new LambdaQueryWrapper<CoachProfile>()
                .eq(CoachProfile::getCoachId, coachId).last("LIMIT 1"));
        return p == null || p.getMaxStudents() == null ? 50 : p.getMaxStudents();
    }

    private CoachProfile ensureProfile(Long coachId) {
        CoachProfile p = profileMapper.selectOne(new LambdaQueryWrapper<CoachProfile>()
                .eq(CoachProfile::getCoachId, coachId).last("LIMIT 1"));
        if (p != null) return p;
        p = new CoachProfile();
        p.setCoachId(coachId);
        p.setMaxStudents(50);
        p.setAcceptStatus(1);
        p.setAuditStatus(0);
        profileMapper.insert(p);
        return p;
    }

    private void requireCoach(Long coachId) {
        Admin admin = adminMapper.selectById(coachId);
        if (admin == null) throw new BusinessException(ResultCode.NOT_FOUND, "账号不存在");
        Role role = admin.getRoleId() == null ? null : roleMapper.selectById(admin.getRoleId());
        if (role == null || !"COACH".equals(role.getCode())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "该账号不是教练身份");
        }
    }

    // ---------------------------------------------------------------- 学员分配与转移
    public PageResult<Map<String, Object>> unassigned(String keyword, long page, long pageSize) {
        long p = page <= 0 ? 1 : page;
        long size = pageSize <= 0 ? 10 : Math.min(pageSize, 100);
        List<Map<String, Object>> rows = adminCoachMapper.unassigned(keyword, (p - 1) * size, size);
        long total = adminCoachMapper.countUnassigned(keyword);
        return PageResult.of(rows, total, p, size);
    }

    public List<Map<String, Object>> assigned() {
        return adminCoachMapper.assignedAll();
    }

    /** 指派：跳过学员确认，直接生效并通知 */
    @Transactional
    public int assign(Long coachId, List<Long> userIds, String note, Long adminId) {
        CoachProfile profile = requireApproved(coachId);
        if (userIds == null || userIds.isEmpty()) throw new BusinessException(ResultCode.BAD_REQUEST, "请选择学员");
        if (userIds.size() > 50) throw new BusinessException(ResultCode.BAD_REQUEST, "单次最多 50 人");
        int max = profile.getMaxStudents() == null ? 50 : profile.getMaxStudents();
        int ok = 0;
        for (Long uid : userIds) {
            long bound = coachStudentMapper.selectCount(new LambdaQueryWrapper<CoachStudent>()
                    .eq(CoachStudent::getCoachId, coachId).eq(CoachStudent::getStatus, 1));
            if (bound >= max) throw new BusinessException(ResultCode.BAD_REQUEST, "教练已满员，停止指派");
            CoachStudent active = coachStudentMapper.selectOne(new LambdaQueryWrapper<CoachStudent>()
                    .eq(CoachStudent::getStudentId, uid).eq(CoachStudent::getStatus, 1).last("LIMIT 1"));
            if (active != null) continue; // 已绑定，跳过

            CoachStudent cs = coachStudentMapper.selectOne(new LambdaQueryWrapper<CoachStudent>()
                    .eq(CoachStudent::getStudentId, uid).last("LIMIT 1"));
            if (cs != null) {
                cs.setCoachId(coachId);
                cs.setStatus(1);
                cs.setInitiator(3);
                cs.setApplyNote(note);
                cs.setHandleTime(LocalDateTime.now());
                coachStudentMapper.updateById(cs);
            } else {
                cs = new CoachStudent();
                cs.setCoachId(coachId);
                cs.setStudentId(uid);
                cs.setStatus(1);
                cs.setInitiator(3);
                cs.setApplyNote(note);
                cs.setHandleTime(LocalDateTime.now());
                coachStudentMapper.insert(cs);
            }
            sendSystem(coachId, uid, "平台已为你分配教练：" + nicknameOf(coachId) + "，可在「我的教练」查看并预约。");
            ok++;
        }
        return ok;
    }

    /** 转移：直接改绑原记录（表有 student_id 唯一键，不可新建），保留通知 */
    @Transactional
    public int transfer(Long toCoachId, List<Long> userIds, Long adminId) {
        requireApproved(toCoachId);
        if (userIds == null || userIds.isEmpty()) throw new BusinessException(ResultCode.BAD_REQUEST, "请选择学员");
        if (userIds.size() > 50) throw new BusinessException(ResultCode.BAD_REQUEST, "单次最多 50 人");
        int ok = 0;
        for (Long uid : userIds) {
            CoachStudent old = coachStudentMapper.selectOne(new LambdaQueryWrapper<CoachStudent>()
                    .eq(CoachStudent::getStudentId, uid).eq(CoachStudent::getStatus, 1).last("LIMIT 1"));
            if (old == null) continue;
            if (old.getCoachId().equals(toCoachId)) continue;
            old.setCoachId(toCoachId);
            old.setInitiator(3);
            old.setApplyNote("转移");
            old.setHandleTime(LocalDateTime.now());
            coachStudentMapper.updateById(old);
            sendSystem(toCoachId, uid, "你的教练已调整为：" + nicknameOf(toCoachId) + "。");
            ok++;
        }
        return ok;
    }

    private CoachProfile requireApproved(Long coachId) {
        requireCoach(coachId);
        CoachProfile p = profileMapper.selectOne(new LambdaQueryWrapper<CoachProfile>()
                .eq(CoachProfile::getCoachId, coachId).last("LIMIT 1"));
        if (p == null || p.getAuditStatus() == null || p.getAuditStatus() != 1) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "目标教练未通过审核");
        }
        return p;
    }

    // ------------------------------------------------------------------
    // 绩效看板（P1-4）：客观指标，不做排名与考核等级
    // ------------------------------------------------------------------

    public List<Map<String, Object>> perf(int days, Long coachId) {
        int d = days <= 0 ? 30 : Math.min(days, 365);
        List<Map<String, Object>> rows = adminCoachMapper.perfList(d, coachId);
        rows.forEach(r -> decoratePerf(r, d));
        return rows;
    }

    public Map<String, Object> perfDetail(Long coachId, int days) {
        int d = days <= 0 ? 30 : Math.min(days, 365);
        List<Map<String, Object>> rows = adminCoachMapper.perfList(d, coachId);
        if (rows.isEmpty()) throw new BusinessException(ResultCode.NOT_FOUND, "教练不存在");
        Map<String, Object> data = rows.get(0);
        decoratePerf(data, d);
        data.put("trend", adminCoachMapper.perfTrend(coachId, d));
        data.put("days", d);
        return data;
    }

    /** 派生指标：活跃率、履约率、样本标注；分母为 0 时保持 null，前端显示「—」 */
    private void decoratePerf(Map<String, Object> r, int days) {
        long students = num(r.get("studentCount"));
        long active = num(r.get("activeCount"));
        long done = num(r.get("bookingDone"));
        long noShow = num(r.get("bookingNoShow"));
        long missing = num(r.get("bookingMissing"));

        r.put("activeRate", students > 0 ? Math.round(active * 1000.0 / students) / 10.0 : null);
        long bookingBase = done + noShow + missing;
        r.put("fulfillRate", bookingBase > 0 ? Math.round(done * 1000.0 / bookingBase) / 10.0 : null);
        r.put("bookingBase", bookingBase);
        r.put("sampleEnough", students >= 5);
        r.put("days", days);
    }

    private long num(Object v) {
        return v instanceof Number n ? n.longValue() : 0L;
    }

    private String nicknameOf(Long adminId) {
        Admin a = adminMapper.selectById(adminId);
        return a == null ? "教练" : (a.getNickname() != null ? a.getNickname() : a.getUsername());
    }

    private void sendSystem(Long coachId, Long studentId, String content) {
        CoachMessage m = new CoachMessage();
        m.setCoachId(coachId);
        m.setStudentId(studentId);
        m.setSenderType(1);
        m.setMsgType(2);
        m.setContent(content);
        m.setReadFlag(0);
        coachMessageMapper.insert(m);
    }
}
