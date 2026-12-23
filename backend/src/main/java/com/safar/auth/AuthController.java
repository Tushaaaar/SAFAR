package com.safar.auth;

import com.safar.common.ApiException;
import com.safar.touristid.TouristProfile;
import com.safar.touristid.TouristProfileRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserRepository userRepository;
    private final TouristProfileRepository touristProfileRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final UserStatusCache userStatusCache;

    public AuthController(
            UserRepository userRepository,
            TouristProfileRepository touristProfileRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            UserStatusCache userStatusCache
    ) {
        this.userRepository = userRepository;
        this.touristProfileRepository = touristProfileRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.userStatusCache = userStatusCache;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        User user = userRepository.findByUsername(request.username().trim())
                .filter(User::isActive)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "INVALID_CREDENTIALS",
                        "Invalid username or password"
                ));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "INVALID_CREDENTIALS",
                    "Invalid username or password"
            );
        }

        if (!userStatusCache.refreshLiveAccess(user.getId())) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "ACCOUNT_REVOKED",
                    "Account is inactive or Digital ID is revoked/lost"
            );
        }

        JwtService.IssuedToken issued = jwtService.issueToken(user);
        return new LoginResponse(
                issued.token(),
                issued.expiresAt(),
                user.getRole().name(),
                user.getSubRole(),
                user.getUsername()
        );
    }

    @GetMapping("/me")
    public MeResponse me(@AuthenticationPrincipal AuthPrincipal principal) {
        if (principal == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required");
        }
        String touristCode = null;
        if (principal.role() == Role.TOURIST) {
            touristCode = touristProfileRepository.findByUserId(principal.userId())
                    .map(TouristProfile::getTouristCode)
                    .orElse(null);
        }
        return new MeResponse(
                principal.userId(),
                principal.username(),
                principal.role().name(),
                principal.subRole(),
                touristCode
        );
    }
}
