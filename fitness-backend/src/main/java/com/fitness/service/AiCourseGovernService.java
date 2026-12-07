package com.fitness.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fitness.common.BusinessException;
import com.fitness.common.PageResult;
import com.fitness.common.ResultCode;
import com.fitness.entity.Course;
import com.fitness.entity.CourseAction;
import com.fitness.mapper.CourseActionMapper;
import com.fitness.mapper.CourseMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * F-12 AI 生成课程治理：status=4（仅本人可见）→ 转正成公开课 / 清理。
 * 只允许操作 status=4 的课程，其它状态一律拒绝，避免误伤正式课程。
 */
@Service
@RequiredArgsConstructor
public class AiCourseGovernService {

    private static final int PRIVATE_STATUS = 4;
    private static final int PUBLISHED_STATUS = 2;
    private static final int MAX_BATCH = 50;

    private final CourseMapper courseMapper;
    private final CourseActionMapper courseActionMapper;

    public PageResult<Course> page(String keyword, String category, long page, long pageSize) {
        LambdaQueryWrapper<Course> w = new LambdaQueryWrapper<Course>()
                .eq(Course::getStatus, PRIVATE_STATUS)
                .select(Course::getId, Course::getName, Course::getCategory, Course::getPart,
                        Course::getDifficulty, Course::getDuration, Course::getCalorie,
                        Course::getUserId, Course::getStatus, Course::getCreateTime)
                .orderByDesc(Course::getId);
        if (keyword != null && !keyword.isBlank()) w.like(Course::getName, keyword);
        if (category != null && !category.isBlank()) w.eq(Course::getCategory, category);
        var result = courseMapper.selectPage(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(page, pageSize), w);
        return PageResult.of(result.getRecords(), result.getTotal(), page, pageSize);
    }

    /** 转正：status=4 → 2（出现在公开课程列表） */
    @Transactional
    public void adopt(Long id) {
        Course c = requirePrivate(id);
        c.setStatus(PUBLISHED_STATUS);
        courseMapper.updateById(c);
    }

    @Transactional
    public int adoptBatch(List<Long> ids) {
        return mutate(ids, true);
    }

    /** 清理：逻辑删课程 + 物理删关联动作，避免残留孤儿行 */
    @Transactional
    public void delete(Long id) {
        requirePrivate(id);
        courseMapper.deleteById(id);
        courseActionMapper.delete(new LambdaQueryWrapper<CourseAction>()
                .eq(CourseAction::getCourseId, id));
    }

    @Transactional
    public int deleteBatch(List<Long> ids) {
        return mutate(ids, false);
    }

    private int mutate(List<Long> ids, boolean adopt) {
        if (ids == null || ids.isEmpty()) throw new BusinessException(ResultCode.BAD_REQUEST, "请选择课程");
        if (ids.size() > MAX_BATCH) throw new BusinessException(ResultCode.BAD_REQUEST, "单次最多处理 " + MAX_BATCH + " 条");
        int ok = 0;
        for (Long id : ids) {
            Course c = courseMapper.selectById(id);
            if (c == null || c.getStatus() == null || c.getStatus() != PRIVATE_STATUS) continue;
            if (adopt) {
                c.setStatus(PUBLISHED_STATUS);
                courseMapper.updateById(c);
            } else {
                courseMapper.deleteById(id);
                courseActionMapper.delete(new LambdaQueryWrapper<CourseAction>()
                        .eq(CourseAction::getCourseId, id));
            }
            ok++;
        }
        return ok;
    }

    private Course requirePrivate(Long id) {
        Course c = courseMapper.selectById(id);
        if (c == null) throw new BusinessException(ResultCode.NOT_FOUND, "课程不存在");
        if (c.getStatus() == null || c.getStatus() != PRIVATE_STATUS) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "仅可治理 AI 生成的私有课程（status=4）");
        }
        return c;
    }
}
