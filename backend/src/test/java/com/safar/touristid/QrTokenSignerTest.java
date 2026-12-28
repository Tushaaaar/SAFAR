package com.safar.touristid;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class QrTokenSignerTest {

    private static final String DEV_QR_SECRET = "safar-dev-only-qr-hmac-secret-key";
    private static final String SEED_QR =
            "SAFAR-2026-0001.1830297599.b9LymKZFTWrd_rGtgcQyR4xCwjEKH_tiso5Z5wH4GjM";

    private final QrTokenSigner signer = new QrTokenSigner(DEV_QR_SECRET);

    @Test
    void producesExactSeedSignedQrAndVerifiesConstantTimeHmac() {
        String token = signer.sign("SAFAR-2026-0001", 1830297599L);
        assertThat(token).isEqualTo(SEED_QR);

        QrTokenSigner.QrVerification ok = signer.verify(SEED_QR, Instant.ofEpochSecond(1800000000L));
        assertThat(ok.valid()).isTrue();
        assertThat(ok.reason()).isEqualTo("OK");
        assertThat(ok.touristCode()).isEqualTo("SAFAR-2026-0001");
        assertThat(ok.expiresAtEpochSec()).isEqualTo(1830297599L);
    }

    @Test
    void rejectsTamperedOrExpiredSignedQrTokens() {
        QrTokenSigner.QrVerification badSig = signer.verify(
                "SAFAR-2026-0001.1830297599.TAMPERED_SIG_XYZ",
                Instant.ofEpochSecond(1800000000L)
        );
        assertThat(badSig.valid()).isFalse();
        assertThat(badSig.reason()).isEqualTo("INVALID_SIGNATURE");

        QrTokenSigner.QrVerification expired = signer.verify(
                SEED_QR,
                Instant.ofEpochSecond(1830297600L)
        );
        assertThat(expired.valid()).isFalse();
        assertThat(expired.reason()).isEqualTo("QR_EXPIRED");
    }
}
