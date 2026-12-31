package com.safar.auth;

import com.safar.touristid.TouristProfile;
import com.safar.touristid.TouristProfileRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class UserStatusCache {

    public static final int MAX_CACHE_ENTRIES = 10_000;
    private static final Duration DEFAULT_TTL = Duration.ofSeconds(15);
    private static final Duration PROD_TTL = Duration.ofSeconds(5);

    private record CachedStatus(boolean permitted, Instant expiresAt) {}

    private final UserRepository userRepository;
    private final TouristProfileRepository touristProfileRepository;
    private final Duration ttl;
    private final Map<UUID, CachedStatus> cache = new ConcurrentHashMap<>();

    public UserStatusCache(UserRepository userRepository,
                           TouristProfileRepository touristProfileRepository) {
        this(userRepository, touristProfileRepository, null);
    }

    @Autowired
    public UserStatusCache(UserRepository userRepository,
                           TouristProfileRepository touristProfileRepository,
                           Environment environment) {
        this.userRepository = userRepository;
        this.touristProfileRepository = touristProfileRepository;
        boolean isProd = environment != null && Arrays.asList(environment.getActiveProfiles()).contains("prod");
        this.ttl = isProd ? PROD_TTL : DEFAULT_TTL;
    }

    public boolean isUserActiveAndPermitted(UUID userId, Role role) {
        Instant now = Instant.now();
        CachedStatus cached = cache.get(userId);
        if (cached != null && cached.expiresAt().isAfter(now)) {
            return cached.permitted();
        }

        boolean permitted = computePermitted(userId, role, now);
        evictIfOverCapacity(now);
        cache.put(userId, new CachedStatus(permitted, now.plus(ttl)));
        return permitted;
    }

    public int cachedEntryCount() {
        return cache.size();
    }

    public void evict(UUID userId) {
        if (userId != null) {
            cache.remove(userId);
        }
    }

    public void clearAll() {
        cache.clear();
    }

    private void evictIfOverCapacity(Instant now) {
        if (cache.size() < MAX_CACHE_ENTRIES) {
            return;
        }
        cache.entrySet().removeIf(e -> !e.getValue().expiresAt().isAfter(now));
        if (cache.size() >= MAX_CACHE_ENTRIES) {
            UUID anyKey = cache.keySet().iterator().hasNext() ? cache.keySet().iterator().next() : null;
            if (anyKey != null) {
                cache.remove(anyKey);
            }
        }
    }

    private boolean computePermitted(UUID userId, Role role, Instant now) {
        Optional<User> userOpt = userRepository.findById(userId);
        if (userOpt.isEmpty() || !userOpt.get().isActive()) {
            return false;
        }
        if (role == Role.TOURIST) {
            Optional<TouristProfile> profileOpt = touristProfileRepository.findByUserId(userId);
            if (profileOpt.isPresent()) {
                TouristProfile p = profileOpt.get();
                if (!"ACTIVE".equalsIgnoreCase(p.getStatus())) {
                    return false;
                }
                if (p.getExpiresAt() != null && !p.getExpiresAt().isAfter(now)) {
                    return false;
                }
            }
        }
        return true;
    }
}
