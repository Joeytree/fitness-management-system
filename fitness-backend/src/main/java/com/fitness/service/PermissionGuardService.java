package com.fitness.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fitness.entity.Permission;
import com.fitness.entity.RolePermission;
import com.fitness.mapper.PermissionMapper;
import com.fitness.mapper.RolePermissionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 角色 → 权限码解析（带 60 秒缓存）。
 * 权限数据变更频率低，缓存可避免每个请求打三次库。
 */
@Service
@RequiredArgsConstructor
public class PermissionGuardService {

    private static final long TTL_MS = 60_000L;

    private final RolePermissionMapper rolePermissionMapper;
    private final PermissionMapper permissionMapper;

    private record CacheEntry(Set<String> codes, long expireAt) {
    }

    private final Map<Long, CacheEntry> cache = new ConcurrentHashMap<>();

    public boolean has(Long roleId, String[] codes) {
        if (roleId == null || codes == null || codes.length == 0) return false;
        Set<String> owned = codesOf(roleId);
        for (String c : codes) {
            if (owned.contains(c)) return true;
        }
        return false;
    }

    public Set<String> codesOf(Long roleId) {
        CacheEntry entry = cache.get(roleId);
        long now = System.currentTimeMillis();
        if (entry != null && entry.expireAt() > now) return entry.codes();

        List<Long> permIds = rolePermissionMapper.selectList(
                        new LambdaQueryWrapper<RolePermission>().eq(RolePermission::getRoleId, roleId))
                .stream().map(RolePermission::getPermissionId).toList();
        Set<String> codes = permIds.isEmpty() ? Set.of()
                : permissionMapper.selectList(new LambdaQueryWrapper<Permission>().in(Permission::getId, permIds))
                .stream().map(Permission::getCode).filter(c -> c != null && !c.isBlank())
                .collect(Collectors.toSet());
        cache.put(roleId, new CacheEntry(codes, now + TTL_MS));
        return codes;
    }

    public void evict(Long roleId) {
        if (roleId == null) cache.clear();
        else cache.remove(roleId);
    }

    public void evictAll() {
        cache.clear();
    }
}
