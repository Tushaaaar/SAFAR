package com.safar.blockchain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MockBlockchainIdServiceTest {

    @Test
    void verifiesPreSeededTouristIdAndDetectsTamperingAndRevocation() {
        MockBlockchainIdService service = new MockBlockchainIdService();
        String seedHash = "8c538b3c114480d9bebc6849211a2a4e5b82dc00045e3dd195828bb9f91d3169";

        ChainVerification green = service.verify("SAFAR-2026-0001", seedHash);
        assertThat(green.anchored()).isTrue();
        assertThat(green.onChainMatch()).isTrue();
        assertThat(green.revoked()).isFalse();
        assertThat(green.mode()).isEqualTo("MOCK");

        ChainVerification tampered = service.verify("SAFAR-2026-0001", "0000000000000000000000000000000000000000000000000000000000000000");
        assertThat(tampered.anchored()).isTrue();
        assertThat(tampered.onChainMatch()).isFalse();

        String tx = service.anchorId("SAFAR-2026-0002", "aaaa", 1830297599L);
        assertThat(tx).startsWith("0x").hasSize(66);
        assertThat(service.verify("SAFAR-2026-0002", "aaaa").onChainMatch()).isTrue();

        service.revokeId("SAFAR-2026-0002");
        assertThat(service.verify("SAFAR-2026-0002", "aaaa").revoked()).isTrue();
    }
}
