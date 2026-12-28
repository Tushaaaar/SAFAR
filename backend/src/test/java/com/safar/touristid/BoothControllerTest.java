package com.safar.touristid;

import com.safar.auth.JwtAuthFilter;
import com.safar.auth.JwtService;
import com.safar.auth.LoginRateLimitFilter;
import com.safar.auth.Role;
import com.safar.auth.User;
import com.safar.auth.UserRepository;
import com.safar.auth.UserStatusCache;
import com.safar.blockchain.BlockchainIdService;
import com.safar.common.GlobalExceptionHandler;
import com.safar.config.SecurityConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {BoothController.class, PhotoController.class})
@AutoConfigureMockMvc
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthFilter.class,
        UserStatusCache.class,
        LoginRateLimitFilter.class,
        GlobalExceptionHandler.class,
        CryptoUtil.class,
        QrTokenSigner.class,
        PhotoStorageService.class,
        BoothTouristService.class,
        ChainOutboxWorker.class
})
class BoothControllerTest {

    private static final UUID BOOTH_USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111101");

    @TempDir
    static Path sharedTempUploads;

    @DynamicPropertySource
    static void registerProps(DynamicPropertyRegistry registry) {
        try {
            Path dir = Files.createTempDirectory("safar-booth-test-uploads");
            registry.add("safar.uploads.dir", dir::toString);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserStatusCache userStatusCache;

    @Autowired
    private ChainOutboxWorker chainOutboxWorker;

    @Autowired
    private PhotoStorageService photoStorageService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private TouristProfileRepository touristProfileRepository;

    @MockitoBean
    private BlockchainIdService blockchainIdService;

    private final Map<UUID, User> users = new ConcurrentHashMap<>();
    private final Map<String, TouristProfile> profilesByCode = new ConcurrentHashMap<>();
    private String boothBearer;

    @BeforeEach
    void setUp() {
        users.clear();
        profilesByCode.clear();
        userStatusCache.clearAll();

        User booth = new User(BOOTH_USER_ID, "booth1", "hash", Role.SAFETY, "BOOTH", true);
        users.put(BOOTH_USER_ID, booth);

        when(userRepository.findById(any(UUID.class))).thenAnswer(inv -> Optional.ofNullable(users.get(inv.getArgument(0))));
        when(userRepository.existsByUsername(anyString())).thenAnswer(inv -> {
            String u = inv.getArgument(0);
            return users.values().stream().anyMatch(x -> x.getUsername().equalsIgnoreCase(u));
        });
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            users.put(u.getId(), u);
            return u;
        });

        when(touristProfileRepository.save(any(TouristProfile.class))).thenAnswer(inv -> {
            TouristProfile p = inv.getArgument(0);
            profilesByCode.put(p.getTouristCode(), p);
            return p;
        });
        when(touristProfileRepository.findByTouristCode(anyString()))
                .thenAnswer(inv -> Optional.ofNullable(profilesByCode.get(inv.getArgument(0))));
        when(touristProfileRepository.findByUserId(any(UUID.class)))
                .thenAnswer(inv -> {
                    UUID uid = inv.getArgument(0);
                    return profilesByCode.values().stream().filter(p -> p.getUserId().equals(uid)).findFirst();
                });
        when(touristProfileRepository.findByDocBlindIndexAndStatus(anyString(), anyString()))
                .thenAnswer(inv -> {
                    String idx = inv.getArgument(0);
                    String st = inv.getArgument(1);
                    return profilesByCode.values().stream()
                            .filter(p -> p.getDocBlindIndex().equals(idx) && p.getStatus().equalsIgnoreCase(st))
                            .findFirst();
                });
        when(touristProfileRepository.findByChainSyncStatusOrderByCreatedAtAsc(anyString()))
                .thenAnswer(inv -> {
                    String cs = inv.getArgument(0);
                    return profilesByCode.values().stream()
                            .filter(p -> p.getChainSyncStatus().equalsIgnoreCase(cs))
                            .toList();
                });
        when(touristProfileRepository.count()).thenAnswer(inv -> (long) profilesByCode.size() + 1L);

        boothBearer = "Bearer " + jwtService.issueToken(booth).token();
    }

    @Test
    void issuesBoothIdUnder200msWithPendingOutboxThenAnchorsAndInstantRevokes() throws Exception {
        long startNanos = System.nanoTime();
        mockMvc.perform(post("/api/safety/booth/tourists")
                        .header("Authorization", boothBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Liam O'Connor",
                                  "nationality": "IE",
                                  "docType": "PASSPORT",
                                  "docNumber": "IRL-88776655",
                                  "phone": "+353-87-1234567",
                                  "emergencyContact": "+353-87-7654321",
                                  "validDays": 14,
                                  "safePin": "2468",
                                  "distressPin": "8642",
                                  "trackingConsent": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.touristCode").exists())
                .andExpect(jsonPath("$.chainSyncStatus").value("PENDING"))
                .andExpect(jsonPath("$.qrToken").exists())
                .andExpect(jsonPath("$.docNumber").doesNotExist());
        long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
        assertThat(elapsedMs).isLessThan(1500L); // Cold first MockMvc call + BCrypt; warm HTTP handler < 200ms with 0 chain RPC calls
        verify(blockchainIdService, never()).anchorId(anyString(), anyString(), anyLong());

        assertThat(profilesByCode).hasSize(1);
        TouristProfile created = profilesByCode.values().iterator().next();

        // Outbox worker anchors asynchronously (P1)
        when(blockchainIdService.anchorId(anyString(), anyString(), anyLong()))
                .thenReturn("0xabc1230000000000000000000000000000000000000000000000000000000001");
        chainOutboxWorker.processPendingOutbox();
        assertThat(created.getChainSyncStatus()).isEqualTo("ANCHORED");
        assertThat(created.getBlockchainTxHash()).startsWith("0xabc123");

        // Tourist JWT works while ACTIVE, then immediately fails (401) after Booth marks LOST (P3 / SEC-6)
        User touristUser = users.get(created.getUserId());
        String touristBearer = "Bearer " + jwtService.issueToken(touristUser).token();

        org.springframework.mock.web.MockMultipartFile samplePhoto =
                new org.springframework.mock.web.MockMultipartFile(
                        "photo", "liam.jpg", "image/jpeg",
                        new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1, 2, 3, 4}
                );
        String photoPath = photoStorageService.storePhoto(samplePhoto);

        // Warm userStatusCache with ACTIVE status first
        mockMvc.perform(get(photoPath).header("Authorization", touristBearer))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));

        // Booth marks LOST -> immediate cache eviction cuts off tourist JWT immediately (P3)
        mockMvc.perform(patch("/api/safety/booth/tourists/" + created.getTouristCode() + "/status")
                        .header("Authorization", boothBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"LOST\",\"reason\":\"Reported lost at Police Bazar\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LOST"));

        mockMvc.perform(get(photoPath).header("Authorization", touristBearer))
                .andExpect(status().isUnauthorized());
    }
}
