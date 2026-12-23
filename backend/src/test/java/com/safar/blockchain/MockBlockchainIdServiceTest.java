package com.safar.blockchain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MockBlockchainIdServiceTest {

    private final MockBlockchainIdService service = new MockBlockchainIdService();

    @Test
    void anchorVerifyAndDetectTamper() {
        String recordHash = "a".repeat(64);
        String txHash = service.anchorId("SAFAR-2026-0001", recordHash, 1830297599L);

        assertThat(txHash).startsWith("0x").hasSize(66);

        ChainVerification valid = service.verify("safar-2026-0001", recordHash);
        assertThat(valid.anchored()).isTrue();
        assertThat(valid.onChainMatch()).isTrue();
        assertThat(valid.revoked()).isFalse();
        assertThat(valid.txHash()).isEqualTo(txHash);
        assertThat(valid.mode()).isEqualTo("MOCK");

        ChainVerification tampered = service.verify("SAFAR-2026-0001", "b".repeat(64));
        assertThat(tampered.anchored()).isTrue();
        assertThat(tampered.onChainMatch()).isFalse();
    }

    @Test
    void revokeMarksAnchoredRecordAsRevoked() {
        String recordHash = "c".repeat(64);
        service.anchorId("SAFAR-2026-0002", recordHash, 1830297599L);

        String revokeTx = service.revokeId("SAFAR-2026-0002");
        assertThat(revokeTx).startsWith("0x").hasSize(66);

        ChainVerification verified = service.verify("SAFAR-2026-0002", recordHash);
        assertThat(verified.anchored()).isTrue();
        assertThat(verified.revoked()).isTrue();
        assertThat(verified.txHash()).isEqualTo(revokeTx);
    }

    @Test
    void unanchoredRecordReturnsNotAnchoredAndRejectsBlankInputs() {
        ChainVerification missing = service.verify("SAFAR-2026-9999", "d".repeat(64));
        assertThat(missing.anchored()).isFalse();
        assertThat(missing.onChainMatch()).isFalse();
        assertThat(missing.txHash()).isNull();

        assertThatThrownBy(() -> service.anchorId(" ", "d".repeat(64), 1830297599L))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
