package com.safar.auth;

import com.safar.touristid.TouristProfile;
import com.safar.touristid.TouristProfileRepository;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class UserStatusCache {

    private static final Duration TTL = Duration.ofSeconds(15);

    private record CachedStatus(boolean permitted, Instant expiresAt) {}

    private final UserRepository userRepository;
    private final TouristProfileRepository touristProfileRepository;
    private final Map<UUID, CachedStatus> cache = new ConcurrentHashMap<>();

    public UserStatusCache(UserRepository userRepository,
                           TouristProfileRepository touristProfileRepository) {
        this.userRepository = userRepository;
        this.touristProfileRepository = touristProfileRepository;
    }

    public boolean isUserActiveAndPermitted(UUID userId, Role role) {
        Instant now = Instant.now();
        CachedStatus cached = cache.get(userId);
        if (cached != null && cached.expiresAt().isAfter(now)) {
            return cached.permitted();
        }

        boolean permitted = computePermitted(userId, role, now);
        cache.put(userId, new CachedStatus(permitted, now.plus(TTL)));
        return permitted;
    }

    public void evict(UUID userId) {
        if (userId != null) {
            cache.remove(userId);
        }
    }

    public void clearAll() {
        cache.clear();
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
