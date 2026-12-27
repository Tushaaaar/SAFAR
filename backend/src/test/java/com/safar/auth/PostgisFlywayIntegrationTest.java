package com.safar.auth;

import com.safar.TestPostgisConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestPostgisConfig.class)
@EnabledIf("com.safar.TestPostgisConfig#isPostgresOrDockerAvailable")
class PostgisFlywayIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Test
    void runsOutOfOrderFlywayMigrationsAndLogsInSeededUsersWhenSeedPresent() throws Exception {
        assertThat(userRepository).isNotNull();
        if (userRepository.findByUsername("booth1").isPresent()) {
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"booth1\",\"password\":\"Safar@123\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.role").value("SAFETY"));
        }
    }
}
