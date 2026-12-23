package com.safar.auth;

import com.safar.touristid.TouristProfileRepository;
import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Component
public class UserStatusCache {

    private static final long TTL_NANOS = TimeUnit.SECONDS.toNanos(15);
    private static final int MAX_ENTRIES = 10_000;

    private final UserRepository userRepository;
    private final TouristProfileRepository touristProfileRepository;
    private final ConcurrentHashMap<UUID, CachedEntry> cache = new ConcurrentHashMap<>();

    public UserStatusCache(
            UserRepository userRepository,
            TouristProfileRepository touristProfileRepository
    ) {
        this.userRepository = userRepository;
        this.touristProfileRepository = touristProfileRepository;
    }

    public boolean isAccessAllowed(UUID userId) {
        if (userId == null) {
            return false;
        }
        long now = System.nanoTime();
        CachedEntry cached = cache.get(userId);
        if (cached != null && now - cached.cachedAtNanos() < TTL_NANOS) {
            return cached.allowed();
        }

        if (cache.size() >= MAX_ENTRIES) {
            cache.entrySet().removeIf(e -> now - e.getValue().cachedAtNanos() >= TTL_NANOS);
        }

        boolean allowed = evaluateLiveAccess(userId);
        cache.put(userId, new CachedEntry(allowed, now));
        return allowed;
    }

    public boolean refreshLiveAccess(UUID userId) {
        if (userId == null) {
            return false;
        }
        boolean allowed = evaluateLiveAccess(userId);
        cache.put(userId, new CachedEntry(allowed, System.nanoTime()));
        return allowed;
    }

    public void evict(UUID userId) {
        if (userId != null) {
            cache.remove(userId);
        }
    }

    private boolean evaluateLiveAccess(UUID userId) {
        return userRepository.findById(userId)
                .filter(User::isActive)
                .map(user -> {
                    if (user.getRole() != Role.TOURIST) {
                        return true;
                    }
                    return touristProfileRepository.findByUserId(userId)
                            .map(profile -> !"REVOKED".equalsIgnoreCase(profile.getStatus())
                                    && !"LOST".equalsIgnoreCase(profile.getStatus()))
                            .orElse(true);
                })
                .orElse(false);
    }

    private record CachedEntry(boolean allowed, long cachedAtNanos) {
    }
}
