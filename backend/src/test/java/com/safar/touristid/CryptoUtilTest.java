package com.safar.touristid;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CryptoUtilTest {

    private static final String DEV_AES_KEY = "safar-dev-only-aes256-key-32byte";
    private static final String DEV_BLIND_SECRET = "safar-dev-only-hmac-blind-idx-key";
    private static final String SEED_ENCRYPTED_DOC = "AQIDBAUGBwgJCgsMndXXui2qvuVPA92CWy9RhIiG1dEePC0UJCuHzD8=";
    private static final String EXPECTED_BLIND_IDX =
            "48cb23fad261f5edce8a68b01d0baae51eeb8ca2c96893b6a30cfd9415617878";
    private static final String EXPECTED_RECORD_HASH =
            "8c538b3c114480d9bebc6849211a2a4e5b82dc00045e3dd195828bb9f91d3169";

    private final CryptoUtil cryptoUtil = new CryptoUtil(DEV_AES_KEY, DEV_BLIND_SECRET);

    @Test
    void decryptsSeedAesGcmCiphertextAndUsesFreshRandomIvPerEncryption() {
        assertThat(cryptoUtil.decrypt(SEED_ENCRYPTED_DOC)).isEqualTo("GBR-P99887766");

        String enc1 = cryptoUtil.encrypt("GBR-P99887766");
        String enc2 = cryptoUtil.encrypt("GBR-P99887766");

        assertThat(enc1).isNotEqualTo(enc2);
        assertThat(cryptoUtil.decrypt(enc1)).isEqualTo("GBR-P99887766");
        assertThat(cryptoUtil.decrypt(enc2)).isEqualTo("GBR-P99887766");
    }

    @Test
    void matchesLockedSeedBlindIndexAndRecordHashVectors() {
        String blindIdx = cryptoUtil.computeBlindIndex(" passport ", " gbr-p99887766 ");
        assertThat(blindIdx).isEqualTo(EXPECTED_BLIND_IDX);

        String recordHash = CryptoUtil.computeRecordHash(
                "SAFAR-2026-0001",
                "Emily Watson",
                "PASSPORT",
                blindIdx,
                1830297599L
        );
        assertThat(recordHash).isEqualTo(EXPECTED_RECORD_HASH);
    }

    @Test
    void rejectsTamperedCiphertextAuthenticationTag() {
        String enc = cryptoUtil.encrypt("AADHAAR-9999-8888-7777");
        String tampered = enc.substring(0, enc.length() - 4) + "AAAA";
        assertThatThrownBy(() -> cryptoUtil.decrypt(tampered))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
