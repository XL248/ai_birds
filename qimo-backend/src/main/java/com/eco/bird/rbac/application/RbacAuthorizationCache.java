package com.eco.bird.rbac.application;

import com.eco.bird.rbac.domain.EffectiveAuthorization;
import com.eco.bird.rbac.domain.RbacRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class RbacAuthorizationCache {
    private final RbacRepository repository;
    private final RbacPermissionVersionStore versionStore;
    private final Map<Integer, CachedAuthorization> cache = new ConcurrentHashMap<>();

    public EffectiveAuthorization load(Integer userId) {
        long version = versionStore.current();
        CachedAuthorization cached = cache.get(userId);
        if (cached != null && cached.version() == version) {
            return cached.authorization();
        }
        EffectiveAuthorization authorization = repository.findEffectiveAuthorization(userId);
        cache.put(userId, new CachedAuthorization(version, authorization));
        return authorization;
    }

    private record CachedAuthorization(
            long version,
            EffectiveAuthorization authorization) {
    }
}
