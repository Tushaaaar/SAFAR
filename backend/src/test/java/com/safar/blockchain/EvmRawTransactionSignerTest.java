package com.safar.blockchain;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class EvmRawTransactionSignerTest {

    private static final String ANVIL_ACCOUNT_0_PK =
            "0xac0974bec39a17e36ba4a6b4d238ff944bacb478cbed5efcae784d7bf4f2ff80";

    @Test
    void derivesExact42CharSenderAddressFromSecp256k1PrivateKey() {
        EvmRawTransactionSigner signer = new EvmRawTransactionSigner(ANVIL_ACCOUNT_0_PK);
        assertThat(signer.senderAddress()).isEqualTo("0xf39fd6e51aad88f6f4ce6ab8827279cfffb92266");
    }

    @Test
    void signsDeterministicEip155RawTransactionForPublicOrPermissionedChains() {
        EvmRawTransactionSigner signer = new EvmRawTransactionSigner(ANVIL_ACCOUNT_0_PK);
        String rawTx = signer.signEip155Transaction(
                11155111L, // Ethereum Sepolia student testnet
                0L,
                1_500_000_000L,
                300_000L,
                "0x5FbDB2315678afecb367f032d93F642f64180aa3",
                "0x1234abcd"
        );
        assertThat(rawTx).startsWith("0xf8");
        assertThat(rawTx.length()).isGreaterThan(180);
        // Deterministic RFC-6979 HMAC-DRBG ECDSA must produce identical hex on repeat calls
        String rawTxRepeat = signer.signEip155Transaction(
                11155111L, 0L, 1_500_000_000L, 300_000L,
                "0x5FbDB2315678afecb367f032d93F642f64180aa3", "0x1234abcd"
        );
        assertThat(rawTx).isEqualTo(rawTxRepeat);
    }

    @Test
    void chainProfileAddressesAreFull20ByteHex() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/application-chain.yml")) {
            assertThat(in).isNotNull();
            String yaml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            var matcher = Pattern.compile("0x[0-9a-fA-F]+").matcher(yaml);
            int count = 0;
            while (matcher.find()) {
                assertThat(matcher.group()).as("EVM address length").hasSize(42);
                count++;
            }
            assertThat(count).isEqualTo(2);
        }
    }
}
