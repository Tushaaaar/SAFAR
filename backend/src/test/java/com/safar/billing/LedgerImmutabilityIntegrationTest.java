package com.safar.billing;

import com.safar.TestPostgisConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(TestPostgisConfig.class)
@EnabledIf("com.safar.TestPostgisConfig#isPostgresOrDockerAvailable")
class LedgerImmutabilityIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private CommissionLedgerService commissionLedgerService;

    @Test
    void enforcesPostgreSqlAppendOnlyTriggerOnLedgerEntries() {
        UUID bookingId = UUID.fromString("66666666-6666-6666-6666-666666666601");
        CommissionQuote quote = commissionLedgerService.quote("HOTEL", 400_000L);
        commissionLedgerService.postBookingCaptureEntries(bookingId, "BK-TEST-IMMUTABLE", quote);

        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE ledger_entries SET credit_paise = 0 WHERE booking_id = ?", bookingId
        )).hasMessageContaining("ledger_entries is append-only");

        assertThatThrownBy(() -> jdbcTemplate.update(
                "DELETE FROM ledger_entries WHERE booking_id = ?", bookingId
        )).hasMessageContaining("ledger_entries is append-only");
    }
}
