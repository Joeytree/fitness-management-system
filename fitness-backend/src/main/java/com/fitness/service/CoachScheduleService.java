package com.fitness.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fitness.common.BusinessException;
import com.fitness.common.ResultCode;
import com.fitness.dto.CoachScheduleRequest;
import com.fitness.entity.CoachBooking;
import com.fitness.entity.CoachMessage;
import com.fitness.entity.CoachSchedule;
import com.fitness.mapper.CoachBookingMapper;
import com.fitness.mapper.CoachMessageMapper;
import com.fitness.mapper.CoachScheduleMapper;
import com.fitness.mapper.CoachWorkMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 教练排期与预约处理（教练端）。时段与预约状态机见方案 P1-3：
 * 0待确认 → 1已确认 → 3已完成 / 4爽约；0/1 可取消为 2。
 */
@Service
@RequiredArgsConstructor
public class CoachScheduleService {

    private final CoachScheduleMapper scheduleMapper;
    private final CoachBookingMapper bookingMapper;
    private final CoachMessageMapper coachMessageMapper;
    private final CoachWorkMapper workMapper;

    /** 我的排期，默认今天起 14 天 */
    public List<CoachSchedule> mySchedules(Long coachId, String from, String to) {
        LocalDate start = parseDate(from, false);
        LocalDate end = parseDate(to, false);
        if (start == null) start = LocalDate.now();
        if (end == null) end = start.plusDays(14);
        return scheduleMapper.selectList(new LambdaQueryWrapper<CoachSchedule>()
                .eq(CoachSchedule::getCoachId, coachId)
                .ge(CoachSchedule::getScheduleDate, start)
                .le(CoachSchedule::getScheduleDate, end)
                .orderByAsc(CoachSchedule::getScheduleDate)
                .orderByAsc(CoachSchedule::getStartTime));
    }

    @Transactional
    public CoachSchedule create(Long coachId, CoachScheduleRequest req) {
        LocalDate date = parseDate(req.getDate(), true);
        LocalTime start = parseTime(req.getStart());
        LocalTime end = parseTime(req.getEnd());
        if (!end.isAfter(start)) throw new BusinessException(ResultCode.BAD_REQUEST, "结束时间需晚于开始时间");
        if (date.isBefore(LocalDate.now())) throw new BusinessException(ResultCode.BAD_REQUEST, "不能创建过去日期的时段");
        int capacity = req.getCapacity() == null ? 1 : req.getCapacity();
        if (capacity < 1 || capacity > 20) throw new BusinessException(ResultCode.BAD_REQUEST, "容量需在 1~20 之间");

        checkOverlap(coachId, date, start, end, null);

        CoachSchedule s = new CoachSchedule();
        s.setCoachId(coachId);
        s.setScheduleDate(date);
        s.setStartTime(start);
        s.setEndTime(end);
        s.setCapacity(capacity);
        s.setBooked(0);
        s.setStatus(0);
        s.setRemark(req.getRemark());
        scheduleMapper.insert(s);
        return s;
    }

    /** 修改备注/容量/状态（关闭=2）；容量不可小于已约数 */
    @Transactional
    public void update(Long coachId, Long id, CoachScheduleRequest req) {
        CoachSchedule s = requireOwn(coachId, id);
        if (req.getCapacity() != null) {
            if (req.getCapacity() < 1 || req.getCapacity() > 20) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "容量需在 1~20 之间");
            }
            if (s.getBooked() != null && req.getCapacity() < s.getBooked()) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "容量不能小于已预约人数 " + s.getBooked());
            }
            s.setCapacity(req.getCapacity());
        }
        if (req.getRemark() != null) s.setRemark(req.getRemark());
        if (req.getStatus() != null) {
            if (req.getStatus() != 0 && req.getStatus() != 2) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "状态仅支持 0 开放 / 2 关闭");
            }
            s.setStatus(req.getStatus());
        }
        scheduleMapper.updateById(s);
    }

    /** 删除：仅无有效预约时允许 */
    @Transactional
    public void delete(Long coachId, Long id) {
        CoachSchedule s = requireOwn(coachId, id);
        Long active = bookingMapper.selectCount(new LambdaQueryWrapper<CoachBooking>()
                .eq(CoachBooking::getScheduleId, id).in(CoachBooking::getStatus, 0, 1, 3));
        if (active != null && active > 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "该时段已有预约，请改为关闭");
        }
        bookingMapper.delete(new LambdaQueryWrapper<CoachBooking>()
                .eq(CoachBooking::getScheduleId, id).eq(CoachBooking::getStatus, 2));
        scheduleMapper.deleteById(id);
    }

    public List<Map<String, Object>> bookings(Long coachId, Integer status) {
        return workMapper.bookings(coachId, status);
    }

    @Transactional
    public void confirm(Long coachId, Long bookingId) {
        CoachBooking b = requireBooking(coachId, bookingId);
        if (b.getStatus() == null || b.getStatus() != 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "只有待确认的预约可以确认");
        }
        b.setStatus(1);
        b.setConfirmTime(LocalDateTime.now());
        bookingMapper.updateById(b);
        CoachSchedule s = scheduleMapper.selectById(b.getScheduleId());
        notify(b, 3, "预约已确认：" + timeText(s) + "，请按时到场。");
    }

    /** 教练取消：释放名额 */
    @Transactional
    public void cancel(Long coachId, Long bookingId, String reason) {
        CoachBooking b = requireBooking(coachId, bookingId);
        if (b.getStatus() == null || b.getStatus() > 1) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "当前状态不可取消");
        }
        b.setStatus(2);
        b.setCancelTime(LocalDateTime.now());
        b.setCoachNote(reason);
        bookingMapper.updateById(b);
        release(b.getScheduleId());
        notify(b, 3, "教练取消了本次预约" + (reason == null || reason.isBlank() ? "" : "：" + reason) + "，可重新选择时段。");
    }

    @Transactional
    public void complete(Long coachId, Long bookingId) {
        CoachBooking b = requireBooking(coachId, bookingId);
        if (b.getStatus() == null || b.getStatus() != 1) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "只有已确认的预约可标记完成");
        }
        b.setStatus(3);
        bookingMapper.updateById(b);
        notify(b, 3, "本次课程已完成，欢迎在「我的教练」给这次课打分。");
    }

    @Transactional
    public void noShow(Long coachId, Long bookingId) {
        CoachBooking b = requireBooking(coachId, bookingId);
        if (b.getStatus() == null || b.getStatus() != 1) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "只有已确认的预约可标记爽约");
        }
        b.setStatus(4);
        bookingMapper.updateById(b);
    }

    // ------------------------------------------------------------------
    private void checkOverlap(Long coachId, LocalDate date, LocalTime start, LocalTime end, Long excludeId) {
        LambdaQueryWrapper<CoachSchedule> q = new LambdaQueryWrapper<CoachSchedule>()
                .eq(CoachSchedule::getCoachId, coachId)
                .eq(CoachSchedule::getScheduleDate, date)
                .ne(CoachSchedule::getStatus, 2)
                .lt(CoachSchedule::getStartTime, end)
                .gt(CoachSchedule::getEndTime, start);
        if (excludeId != null) q.ne(CoachSchedule::getId, excludeId);
        Long overlap = scheduleMapper.selectCount(q);
        if (overlap != null && overlap > 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "该时间段与已有排期重叠");
        }
    }

    private CoachSchedule requireOwn(Long coachId, Long id) {
        CoachSchedule s = scheduleMapper.selectById(id);
        if (s == null) throw new BusinessException(ResultCode.NOT_FOUND, "时段不存在");
        if (!coachId.equals(s.getCoachId())) throw new BusinessException(ResultCode.FORBIDDEN, "无权操作该时段");
        return s;
    }

    private CoachBooking requireBooking(Long coachId, Long id) {
        CoachBooking b = bookingMapper.selectById(id);
        if (b == null) throw new BusinessException(ResultCode.NOT_FOUND, "预约不存在");
        if (!coachId.equals(b.getCoachId())) throw new BusinessException(ResultCode.FORBIDDEN, "无权操作该预约");
        return b;
    }

    private void release(Long scheduleId) {
        scheduleMapper.update(null, new LambdaUpdateWrapper<CoachSchedule>()
                .setSql("booked = GREATEST(booked - 1, 0)").eq(CoachSchedule::getId, scheduleId));
        CoachSchedule s = scheduleMapper.selectById(scheduleId);
        if (s != null && s.getStatus() != null && s.getStatus() == 1
                && s.getBooked() != null && s.getCapacity() != null && s.getBooked() < s.getCapacity()) {
            s.setStatus(0);
            scheduleMapper.updateById(s);
        }
    }

    private void notify(CoachBooking b, int msgType, String content) {
        CoachMessage m = new CoachMessage();
        m.setCoachId(b.getCoachId());
        m.setStudentId(b.getUserId());
        m.setSenderType(1);
        m.setMsgType(msgType);
        m.setContent(content);
        m.setReadFlag(0);
        coachMessageMapper.insert(m);
    }

    private String timeText(CoachSchedule s) {
        if (s == null) return "";
        return s.getScheduleDate() + " " + s.getStartTime() + "-" + s.getEndTime();
    }

    private LocalDate parseDate(String v, boolean required) {
        if (v == null || v.isBlank()) {
            if (required) throw new BusinessException(ResultCode.BAD_REQUEST, "请选择日期");
            return null;
        }
        try {
            return LocalDate.parse(v.trim());
        } catch (DateTimeParseException e) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "日期格式应为 yyyy-MM-dd");
        }
    }

    private LocalTime parseTime(String v) {
        if (v == null || v.isBlank()) throw new BusinessException(ResultCode.BAD_REQUEST, "请填写起止时间");
        try {
            return LocalTime.parse(v.trim().length() <= 5 ? v.trim() : v.trim().substring(0, 5));
        } catch (DateTimeParseException e) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "时间格式应为 HH:mm");
        }
    }
}
