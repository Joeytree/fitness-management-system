package com.fitness.agent.session;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitness.common.PageResult;
import com.fitness.entity.AiSession;
import com.fitness.mapper.AiSessionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * AI 私教会话上下文（Redis 热数据 + MySQL ai_session 持久化）
 * <p>支持多会话：每个用户有「当前会话」，新会话 id 为 u{userId}-{epochMillis}；
 * 历史 user-{userId} 保留为默认会话，不做迁移。
 * <p>Redis 故障时静默降级为空上下文；MySQL 持久化保证 Redis 过期后历史不丢。
 */
@Service
@RequiredArgsConstructor
public class AiSessionService {

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final AiSessionMapper aiSessionMapper;

    private static final String KEY_PREFIX = "ai:chat:";
    private static final String CUR_PREFIX = "ai:cur:";
    private static final int MAX_HISTORY = 20;
    private static final Duration TTL = Duration.ofHours(24);

    // ---------------------------------------------------------------- 会话标识
    public String defaultSid(Long userId) {
        return "user-" + userId;
    }

    /** 当前会话 id：Redis 有则用，否则回退到历史默认会话 */
    public String currentSid(Long userId) {
        try {
            String sid = redisTemplate.opsForValue().get(CUR_PREFIX + userId);
            if (sid != null && !sid.isBlank()) return sid;
        } catch (Exception ignored) {
        }
        return defaultSid(userId);
    }

    /** 新建会话并切为当前会话 */
    public String newSession(Long userId) {
        String sid = "u" + userId + "-" + System.currentTimeMillis();
        switchSession(userId, sid);
        return sid;
    }

    /** 切换会话：只允许本人的会话（默认 user-{id} 或 u{id}- 前缀，或库中存在） */
    public boolean switchSession(Long userId, String sid) {
        if (sid == null || sid.isBlank()) return false;
        boolean self = sid.equals(defaultSid(userId)) || sid.startsWith("u" + userId + "-");
        if (!self) {
            Long count = aiSessionMapper.selectCount(new LambdaQueryWrapper<AiSession>()
                    .eq(AiSession::getUserId, userId).eq(AiSession::getSessionId, sid));
            if (count == null || count == 0) return false;
        }
        try {
            redisTemplate.opsForValue().set(CUR_PREFIX + userId, sid, TTL);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    // ---------------------------------------------------------------- 读写
    public void append(Long userId, String role, String content) {
        append(userId, currentSid(userId), role, content);
    }

    public void append(Long userId, String sid, String role, String content) {
        List<Map<String, String>> msgs = new ArrayList<>();
        try {
            String key = KEY_PREFIX + sid;
            msgs = load(userId, sid);
            Map<String, String> m = new LinkedHashMap<>();
            m.put("role", role);
            m.put("content", content == null ? "" : content);
            msgs.add(m);
            while (msgs.size() > MAX_HISTORY) {
                msgs.remove(0);
            }
            redisTemplate.opsForValue().set(key, objectMapper.writeValueAsString(msgs), TTL);
        } catch (Exception ignored) {
            // Redis 不可用，静默降级
        }
        try {
            if (msgs.isEmpty()) {
                msgs = load(userId, sid);
            }
            persist(userId, sid, msgs);
        } catch (Exception ignored) {
        }
    }

    public List<Map<String, String>> load(Long userId) {
        return load(userId, currentSid(userId));
    }

    public List<Map<String, String>> load(Long userId, String sid) {
        try {
            String json = redisTemplate.opsForValue().get(KEY_PREFIX + sid);
            if (json != null && !json.isBlank()) {
                return objectMapper.readValue(json, new TypeReference<List<Map<String, String>>>() {});
            }
        } catch (Exception ignored) {
        }
        // Redis 过期：从 MySQL 恢复
        try {
            AiSession s = aiSessionMapper.selectOne(new LambdaQueryWrapper<AiSession>()
                    .eq(AiSession::getUserId, userId).eq(AiSession::getSessionId, sid).last("LIMIT 1"));
            if (s != null && s.getMessages() != null) {
                return objectMapper.readValue(s.getMessages(), new TypeReference<List<Map<String, String>>>() {});
            }
        } catch (Exception ignored) {
        }
        return new ArrayList<>();
    }

    public void clear(Long userId) {
        try {
            redisTemplate.delete(KEY_PREFIX + currentSid(userId));
        } catch (Exception ignored) {
        }
    }

    /** 落库 ai_session（按 user_id + session_id 幂等），顺带维护标题与条数 */
    private void persist(Long userId, String sid, List<Map<String, String>> msgs) {
        String json;
        try {
            json = objectMapper.writeValueAsString(msgs);
        } catch (Exception e) {
            return;
        }
        AiSession exist = aiSessionMapper.selectOne(new LambdaQueryWrapper<AiSession>()
                .eq(AiSession::getUserId, userId)
                .eq(AiSession::getSessionId, sid)
                .last("LIMIT 1"));
        String title = titleOf(msgs);
        int count = msgs.size();

        if (exist != null) {
            exist.setMessages(json);
            exist.setMessageCount(count);
            if ((exist.getTitle() == null || exist.getTitle().isBlank()) && title != null) {
                exist.setTitle(title);
            }
            aiSessionMapper.updateById(exist);
        } else {
            AiSession s = new AiSession();
            s.setUserId(userId);
            s.setSessionId(sid);
            s.setMessages(json);
            s.setTitle(title);
            s.setMessageCount(count);
            s.setCreateTime(LocalDateTime.now());
            aiSessionMapper.insert(s);
        }
    }

    /** 标题 = 首条用户提问前 30 字 */
    private String titleOf(List<Map<String, String>> msgs) {
        for (Map<String, String> m : msgs) {
            if ("user".equals(m.get("role")) && m.get("content") != null) {
                String c = m.get("content").replaceAll("\\s+", " ").trim();
                return c.length() <= 30 ? c : c.substring(0, 30) + "…";
            }
        }
        return null;
    }

    /** 会话列表（分页，摘要不含 messages 大字段） */
    public PageResult<Map<String, Object>> listSessions(Long userId, long page, long pageSize) {
        Page<AiSession> result = aiSessionMapper.selectPage(new Page<>(page, pageSize),
                new LambdaQueryWrapper<AiSession>()
                        .eq(AiSession::getUserId, userId)
                        .eq(AiSession::getDeleted, 0)
                        .orderByDesc(AiSession::getUpdateTime)
                        .orderByDesc(AiSession::getId));
        String current = currentSid(userId);
        List<Map<String, Object>> list = new ArrayList<>();
        for (AiSession s : result.getRecords()) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", s.getId());
            m.put("sessionId", s.getSessionId());
            m.put("title", s.getTitle() == null || s.getTitle().isBlank() ? "未命名会话" : s.getTitle());
            m.put("createTime", s.getCreateTime());
            m.put("updateTime", s.getUpdateTime());
            m.put("messageCount", s.getMessageCount() == null ? countMessages(s.getMessages()) : s.getMessageCount());
            m.put("current", s.getSessionId().equals(current));
            list.add(m);
        }
        return PageResult.of(list, result.getTotal(), page, pageSize);
    }

    private int countMessages(String messagesJson) {
        try {
            JsonNode arr = objectMapper.readTree(messagesJson);
            return arr.isArray() ? arr.size() : 0;
        } catch (Exception e) {
            return 0;
        }
    }
}
