package com.fitness.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fitness.common.BusinessException;
import com.fitness.common.PageResult;
import com.fitness.common.ResultCode;
import com.fitness.entity.CoachBooking;
import com.fitness.entity.CoachProfile;
import com.fitness.entity.CoachSchedule;
import com.fitness.entity.CoachStudent;
import com.fitness.mapper.CoachBookingMapper;
import com.fitness.mapper.CoachMarketMapper;
import com.fitness.mapper.CoachProfileMapper;
import com.fitness.mapper.CoachScheduleMapper;
import com.fitness.mapper.CoachStudentMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 学员端教练市场（/api/coach-market）：列表 / 详情 / 申请 / 预约 / 评分。
 * 与教练端（@RequireCoach）完全隔离，避免普通用户被类级注解拦成 403。
 */
@Service
@RequiredArgsConstructor
public class CoachMarketService {

    private final CoachMarketMapper marketMapper;
    private final CoachProfileMapper profileMapper;
    private final CoachStudentMapper coachStudentMapper;
    private final CoachScheduleMapper scheduleMapper;
    private final CoachBookingMapper bookingMapper;

    // ---------------------------------------------------------------- 市场
    public PageResult<Map<String, Object>> page(String keyword, String specialty, long page, long pageSize) {
        long p = page <= 0 ? 1 : page;
        long size = pageSize <= 0 ? 10 : Math.min(pageSize, 50);
        List<Map<String, Object>> rows = marketMapper.pageList(keyword, specialty, (p - 1) * size, size);
        long total = marketMapper.countList(keyword, specialty);
        return PageResult.of(rows, total, p, size);
    }

    public Map<String, Object> detail(Long coachId, Long userId) {
        Map<String, Object> data = marketMapper.detail(coachId);
        if (data == null) throw new BusinessException(ResultCode.NOT_FOUND, "教练不存在");
        CoachProfile profile = profileMapper.selectOne(new LambdaQueryWrapper<CoachProfile>()
                .eq(CoachProfile::getCoachId, coachId).last("LIMIT 1"));
        if (profile == null || profile.getAuditStatus() == null || profile.getAuditStatus() != 1) {
            throw new BusinessException(ResultCode.NOT_FOUND, "该教练暂未上架");
        }
        long students = toLong(data.get("studentCount"));
        int max = profile.getMaxStudents() == null ? 50 : profile.getMaxStudents();
        data.put("full", students >= max);
        data.put("certNoMasked", maskCert(profile.getCertificates()));
        data.remove("certificates");

        CoachStudent mine = coachStudentMapper.selectOne(new LambdaQueryWrapper<CoachStudent>()
                .eq(CoachStudent::getStudentId, userId).last("LIMIT 1"));
        boolean boundThis = mine != null && mine.getStatus() != null && mine.getStatus() == 1
                && coachId.equals(mine.getCoachId());
        boolean boundOther = mine != null && mine.getStatus() != null && mine.getStatus() == 1 && !boundThis;
        data.put("boundThis", boundThis);
        data.put("boundOther", boundOther);

        CoachStudent pending = coachStudentMapper.selectOne(new LambdaQueryWrapper<CoachStudent>()
                .eq(CoachStudent::getStudentId, userId).eq(CoachStudent::getCoachId, coachId)
                .eq(CoachStudent::getStatus, 0).last("LIMIT 1"));
        data.put("pendingApply", pending != null);
        return data;
    }

    public List<Map<String, Object>> schedules(Long coachId) {
        LocalDate today = LocalDate.now();
        List<CoachSchedule> list = scheduleMapper.selectList(new LambdaQueryWrapper<CoachSchedule>()
                .eq(CoachSchedule::getCoachId, coachId)
                .ge(CoachSchedule::getScheduleDate, today)
                .ne(CoachSchedule::getStatus, 2)
                .orderByAsc(CoachSchedule::getScheduleDate)
                .orderByAsc(CoachSchedule::getStartTime));
        List<Map<String, Object>> out = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        for (CoachSchedule s : list) {
            int remaining = (s.getCapacity() == null ? 1 : s.getCapacity()) - (s.getBooked() == null ? 0 : s.getBooked());
            boolean expired = LocalDateTime.of(s.getScheduleDate(), s.getStartTime()).isBefore(now);
            if (expired) continue;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("scheduleId", s.getId());
            m.put("date", s.getScheduleDate().toString());
            m.put("start", s.getStartTime().toString());
            m.put("end", s.getEndTime().toString());
            m.put("capacity", s.getCapacity());
            m.put("remaining", Math.max(remaining, 0));
            m.put("bookable", remaining > 0 && s.getStatus() != null && s.getStatus() == 0);
            m.put("remark", s.getRemark());
            out.add(m);
        }
        return out;
    }

    // ---------------------------------------------------------------- 申请
    @Transactional
    public Long apply(Long userId, Long coachId, String note) {
        if (note != null && note.length() > 100) throw new BusinessException(ResultCode.BAD_REQUEST, "诉求最多 100 字");
        CoachProfile profile = requireOnShelf(coachId);

        CoachStudent mine = coachStudentMapper.selectOne(new LambdaQueryWrapper<CoachStudent>()
                .eq(CoachStudent::getStudentId, userId).last("LIMIT 1"));
        if (mine != null) {
            if (mine.getStatus() != null && mine.getStatus() == 1) {
                throw new BusinessException(ResultCode.BAD_REQUEST,
                        coachId.equals(mine.getCoachId()) ? "你已绑定该教练" : "你已绑定其他教练，请先解绑");
            }
            if (mine.getStatus() != null && mine.getStatus() == 0) {
                throw new BusinessException(ResultCode.BAD_REQUEST,
                        coachId.equals(mine.getCoachId()) ? "已提交申请，等待教练确认" : "你有待处理的绑定关系");
            }
        }
        long students = coachStudentMapper.selectCount(new LambdaQueryWrapper<CoachStudent>()
                .eq(CoachStudent::getCoachId, coachId).eq(CoachStudent::getStatus, 1));
        int max = profile.getMaxStudents() == null ? 50 : profile.getMaxStudents();
        if (students >= max) throw new BusinessException(ResultCode.BAD_REQUEST, "该教练已满员");

        if (mine != null) { // status=2 已解绑，复用记录
            mine.setCoachId(coachId);
            mine.setStatus(0);
            mine.setInitiator(2);
            mine.setApplyNote(note);
            mine.setHandleTime(null);
            coachStudentMapper.updateById(mine);
            return mine.getId();
        }
        CoachStudent cs = new CoachStudent();
        cs.setCoachId(coachId);
        cs.setStudentId(userId);
        cs.setStatus(0);
        cs.setInitiator(2);
        cs.setApplyNote(note);
        coachStudentMapper.insert(cs);
        return cs.getId();
    }

    public List<Map<String, Object>> myApply(Long userId) {
        List<CoachStudent> list = coachStudentMapper.selectList(new LambdaQueryWrapper<CoachStudent>()
                .eq(CoachStudent::getStudentId, userId).orderByDesc(CoachStudent::getId));
        List<Map<String, Object>> out = new ArrayList<>();
        for (CoachStudent cs : list) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("coachId", cs.getCoachId());
            m.put("status", cs.getStatus());
            m.put("initiator", cs.getInitiator());
            m.put("note", cs.getApplyNote());
            m.put("createTime", cs.getCreateTime());
            m.put("handleTime", cs.getHandleTime());
            m.put("coachName", nicknameOf(cs.getCoachId()));
            out.add(m);
        }
        return out;
    }

    // ---------------------------------------------------------------- 预约
    @Transactional
    public Long book(Long userId, Long scheduleId, String note) {
        CoachSchedule s = scheduleMapper.selectById(scheduleId);
        if (s == null) throw new BusinessException(ResultCode.NOT_FOUND, "时段不存在");
        if (s.getStatus() == null || s.getStatus() != 0) throw new BusinessException(ResultCode.BAD_REQUEST, "该时段已关闭或已满");
        if (LocalDateTime.of(s.getScheduleDate(), s.getStartTime()).isBefore(LocalDateTime.now())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "该时段已开始");
        }
        // 一人一教练前置校验
        CoachStudent mine = coachStudentMapper.selectOne(new LambdaQueryWrapper<CoachStudent>()
                .eq(CoachStudent::getStudentId, userId).last("LIMIT 1"));
        if (mine == null || mine.getStatus() == null || mine.getStatus() != 1) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请先绑定教练再预约");
        }
        if (!mine.getCoachId().equals(s.getCoachId())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "只能预约你当前教练的时段");
        }

        CoachBooking exist = bookingMapper.selectOne(new LambdaQueryWrapper<CoachBooking>()
                .eq(CoachBooking::getScheduleId, scheduleId).eq(CoachBooking::getUserId, userId).last("LIMIT 1"));
        if (exist != null && exist.getStatus() != null && exist.getStatus() != 2) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "你已预约该时段");
        }

        // 原子占位，避免并发超卖
        int updated = scheduleMapper.update(null, new LambdaUpdateWrapper<CoachSchedule>()
                .setSql("booked = booked + 1")
                .eq(CoachSchedule::getId, scheduleId)
                .eq(CoachSchedule::getStatus, 0)
                .apply("booked < capacity"));
        if (updated == 0) throw new BusinessException(ResultCode.BAD_REQUEST, "该时段已满，请选择其他时段");

        if (exist != null && exist.getStatus() == 2) {
            // M1：取消后复用原记录，避免唯一键冲突
            exist.setStatus(0);
            exist.setUserNote(note);
            exist.setCancelTime(null);
            exist.setCoachNote(null);
            bookingMapper.updateById(exist);
            refreshScheduleStatus(scheduleId);
            return exist.getId();
        }
        CoachBooking b = new CoachBooking();
        b.setScheduleId(scheduleId);
        b.setCoachId(s.getCoachId());
        b.setUserId(userId);
        b.setStatus(0);
        b.setUserNote(note);
        bookingMapper.insert(b);
        refreshScheduleStatus(scheduleId);
        return b.getId();
    }

    public List<Map<String, Object>> myBookings(Long userId) {
        List<CoachBooking> list = bookingMapper.selectList(new LambdaQueryWrapper<CoachBooking>()
                .eq(CoachBooking::getUserId, userId).orderByDesc(CoachBooking::getId));
        List<Map<String, Object>> out = new ArrayList<>();
        for (CoachBooking b : list) {
            CoachSchedule s = scheduleMapper.selectById(b.getScheduleId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("bookingId", b.getId());
            m.put("status", b.getStatus());
            m.put("rating", b.getRating());
            m.put("note", b.getUserNote());
            m.put("coachId", b.getCoachId());
            m.put("coachName", nicknameOf(b.getCoachId()));
            m.put("date", s == null ? null : s.getScheduleDate().toString());
            m.put("start", s == null ? null : s.getStartTime().toString());
            m.put("end", s == null ? null : s.getEndTime().toString());
            m.put("cancellable", b.getStatus() != null && b.getStatus() <= 1 && s != null
                    && LocalDateTime.of(s.getScheduleDate(), s.getStartTime()).isAfter(LocalDateTime.now().plusHours(2)));
            m.put("ratable", b.getStatus() != null && b.getStatus() == 3 && b.getRating() == null);
            out.add(m);
        }
        return out;
    }

    @Transactional
    public void cancel(Long userId, Long bookingId) {
        CoachBooking b = bookingMapper.selectById(bookingId);
        if (b == null) throw new BusinessException(ResultCode.NOT_FOUND, "预约不存在");
        if (!b.getUserId().equals(userId)) throw new BusinessException(ResultCode.FORBIDDEN, "无权操作该预约");
        if (b.getStatus() == null || b.getStatus() > 1) throw new BusinessException(ResultCode.BAD_REQUEST, "当前状态不可取消");
        CoachSchedule s = scheduleMapper.selectById(b.getScheduleId());
        if (s == null) throw new BusinessException(ResultCode.NOT_FOUND, "时段不存在");
        if (LocalDateTime.of(s.getScheduleDate(), s.getStartTime()).isBefore(LocalDateTime.now().plusHours(2))) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "开课前 2 小时内不可自助取消，请联系教练");
        }
        b.setStatus(2);
        b.setCancelTime(LocalDateTime.now());
        bookingMapper.updateById(b);
        scheduleMapper.update(null, new LambdaUpdateWrapper<CoachSchedule>()
                .setSql("booked = GREATEST(booked - 1, 0)")
                .eq(CoachSchedule::getId, s.getId()));
        refreshScheduleStatus(s.getId());
    }

    @Transactional
    public void rate(Long userId, Long bookingId, Integer rating, String note) {
        if (rating == null || rating < 1 || rating > 5) throw new BusinessException(ResultCode.BAD_REQUEST, "评分需在 1~5 星");
        CoachBooking b = bookingMapper.selectById(bookingId);
        if (b == null) throw new BusinessException(ResultCode.NOT_FOUND, "预约不存在");
        if (!b.getUserId().equals(userId)) throw new BusinessException(ResultCode.FORBIDDEN, "无权评价该预约");
        if (b.getStatus() == null || b.getStatus() != 3) throw new BusinessException(ResultCode.BAD_REQUEST, "课程完成后才能评价");
        if (b.getRating() != null) throw new BusinessException(ResultCode.BAD_REQUEST, "已评价过");
        b.setRating(rating);
        b.setRatingNote(note);
        bookingMapper.updateById(b);
    }

    // ---------------------------------------------------------------- 教练侧（申请处理）
    public List<Map<String, Object>> coachApplies(Long coachId) {
        List<CoachStudent> list = coachStudentMapper.selectList(new LambdaQueryWrapper<CoachStudent>()
                .eq(CoachStudent::getCoachId, coachId).eq(CoachStudent::getStatus, 0)
                .orderByDesc(CoachStudent::getId));
        List<Map<String, Object>> out = new ArrayList<>();
        for (CoachStudent cs : list) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", cs.getId());
            m.put("studentId", cs.getStudentId());
            m.put("note", cs.getApplyNote());
            m.put("initiator", cs.getInitiator());
            m.put("createTime", cs.getCreateTime());
            out.add(m);
        }
        return out;
    }

    @Transactional
    public void handleApply(Long coachId, Long id, boolean accept) {
        CoachStudent cs = coachStudentMapper.selectById(id);
        if (cs == null) throw new BusinessException(ResultCode.NOT_FOUND, "申请不存在");
        if (!coachId.equals(cs.getCoachId())) throw new BusinessException(ResultCode.FORBIDDEN, "无权处理该申请");
        if (cs.getStatus() == null || cs.getStatus() != 0) throw new BusinessException(ResultCode.BAD_REQUEST, "该申请已处理");
        if (accept) {
            long students = coachStudentMapper.selectCount(new LambdaQueryWrapper<CoachStudent>()
                    .eq(CoachStudent::getCoachId, coachId).eq(CoachStudent::getStatus, 1));
            CoachProfile p = profileMapper.selectOne(new LambdaQueryWrapper<CoachProfile>()
                    .eq(CoachProfile::getCoachId, coachId).last("LIMIT 1"));
            int max = p == null || p.getMaxStudents() == null ? 50 : p.getMaxStudents();
            if (students >= max) throw new BusinessException(ResultCode.BAD_REQUEST, "名下学员已满，无法接受");
            cs.setStatus(1);
        } else {
            cs.setStatus(2);
        }
        cs.setHandleTime(LocalDateTime.now());
        coachStudentMapper.updateById(cs);
    }

    // ---------------------------------------------------------------- 内部
    private CoachProfile requireOnShelf(Long coachId) {
        CoachProfile p = profileMapper.selectOne(new LambdaQueryWrapper<CoachProfile>()
                .eq(CoachProfile::getCoachId, coachId).last("LIMIT 1"));
        if (p == null || p.getAuditStatus() == null || p.getAuditStatus() != 1) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "该教练暂未上架");
        }
        if (p.getAcceptStatus() == null || p.getAcceptStatus() != 1) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "该教练暂停接单");
        }
        return p;
    }

    private void refreshScheduleStatus(Long scheduleId) {
        CoachSchedule s = scheduleMapper.selectById(scheduleId);
        if (s == null) return;
        int booked = s.getBooked() == null ? 0 : s.getBooked();
        int cap = s.getCapacity() == null ? 1 : s.getCapacity();
        if (s.getStatus() != null && s.getStatus() == 2) return;
        s.setStatus(booked >= cap ? 1 : 0);
        scheduleMapper.updateById(s);
    }

    private String nicknameOf(Long adminId) {
        Map<String, Object> d = marketMapper.detail(adminId);
        return d == null ? "教练" : String.valueOf(d.get("nickname"));
    }

    private String maskCert(String cert) {
        if (!StringUtils.hasText(cert)) return null;
        String c = cert.trim();
        if (c.length() <= 8) return c.substring(0, 2) + "****";
        return c.substring(0, 4) + "****" + c.substring(c.length() - 3);
    }

    private long toLong(Object v) {
        if (v == null) return 0L;
        if (v instanceof Number n) return n.longValue();
        try {
            return Long.parseLong(String.valueOf(v));
        } catch (Exception e) {
            return 0L;
        }
    }
}
