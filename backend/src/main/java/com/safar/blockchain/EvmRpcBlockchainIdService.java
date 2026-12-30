package com.safar.blockchain;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Profile("chain")
public class EvmRpcBlockchainIdService implements BlockchainIdService {

    private static final String SEL_REGISTER_ID = RecordHasher.functionSelectorHex("registerId(bytes32,bytes32,uint64)");
    private static final String SEL_REVOKE_ID = RecordHasher.functionSelectorHex("revokeId(bytes32)");
    private static final String SEL_VERIFY_ID = RecordHasher.functionSelectorHex("verifyId(bytes32,bytes32)");

    private final RestClient restClient;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final String contractAddress;
    private final String deployerAddress;
    private final Map<String, String> knownTxHashes = new ConcurrentHashMap<>();

    public EvmRpcBlockchainIdService(
            @Value("${safar.blockchain.rpc-url:http://127.0.0.1:8545}") String rpcUrl,
            @Value("${safar.blockchain.contract-address:0x5FbDB2315678afecb367f032d93F642f64180aa}") String contractAddress,
            @Value("${safar.blockchain.deployer-address:0xf39Fd6e51aad88F6F4ce6aB8827279cffFb9226}") String deployerAddress
    ) {
        this.restClient = RestClient.builder().baseUrl(rpcUrl).build();
        this.contractAddress = contractAddress;
        this.deployerAddress = deployerAddress;
    }

    @Override
    public String anchorId(String touristCode, String recordHash, long expiresAtEpoch) {
        Objects.requireNonNull(touristCode, "touristCode must not be null");
        Objects.requireNonNull(recordHash, "recordHash must not be null");
        String idHash = RecordHasher.keccak256Hex(touristCode.trim());
        String recHash = RecordHasher.normalizeBytes32Hex(recordHash);
        String expWord = String.format(Locale.ROOT, "%064x", expiresAtEpoch);
        String callData = SEL_REGISTER_ID + idHash + recHash + expWord;

        String txHash = sendTransaction(callData);
        knownTxHashes.put(touristCode.trim(), txHash);
        return txHash;
    }

    @Override
    public String revokeId(String touristCode) {
        Objects.requireNonNull(touristCode, "touristCode must not be null");
        String idHash = RecordHasher.keccak256Hex(touristCode.trim());
        String callData = SEL_REVOKE_ID + idHash;

        String txHash = sendTransaction(callData);
        knownTxHashes.put(touristCode.trim(), txHash);
        return txHash;
    }

    @Override
    public ChainVerification verify(String touristCode, String dbRecordHash) {
        String code = touristCode.trim();
        String idHash = RecordHasher.keccak256Hex(code);
        String expectedWord = RecordHasher.normalizeBytes32Hex(dbRecordHash);
        String callData = SEL_VERIFY_ID + idHash + expectedWord;

        String hexResult = ethCall(callData);
        String raw = hexResult.startsWith("0x") ? hexResult.substring(2) : hexResult;
        if (raw.length() < 64 * 7) {
            return new ChainVerification(false, false, false, dbRecordHash, null, 0L, knownTxHashes.get(code), "EVM_RPC");
        }

        boolean exists = wordToBoolean(raw.substring(0, 64));
        boolean hashMatches = wordToBoolean(raw.substring(64, 128));
        boolean revoked = wordToBoolean(raw.substring(192, 256));
        long expiresAt = Long.parseUnsignedLong(raw.substring(320 + 48, 384), 16);
        String storedRecordHash = raw.substring(384, 448).toLowerCase(Locale.ROOT);

        return new ChainVerification(
                exists,
                exists && hashMatches,
                revoked,
                dbRecordHash,
                exists ? storedRecordHash : null,
                expiresAt,
                knownTxHashes.get(code),
                "EVM_RPC"
        );
    }

    private String sendTransaction(String callData) {
        Map<String, Object> txObj = Map.of(
                "from", deployerAddress,
                "to", contractAddress,
                "data", callData,
                "gas", "0x493E0"
        );
        return rpcCall("eth_sendTransaction", List.of(txObj));
    }

    private String ethCall(String callData) {
        Map<String, Object> callObj = Map.of(
                "to", contractAddress,
                "data", callData
        );
        return rpcCall("eth_call", List.of(callObj, "latest"));
    }

    private String rpcCall(String method, List<Object> params) {
        Map<String, Object> payload = Map.of(
                "jsonrpc", "2.0",
                "id", 1,
                "method", method,
                "params", params
        );
        String responseBody = restClient.post()
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .body(String.class);
        if (responseBody == null || responseBody.isBlank()) {
            throw new IllegalStateException("Empty JSON-RPC response from Hardhat node for " + method);
        }
        JsonNode root = jsonMapper.readTree(responseBody);
        JsonNode err = root.get("error");
        if (err != null && !err.isNull()) {
            JsonNode msg = err.get("message");
            throw new IllegalStateException("EVM JSON-RPC error on " + method + ": "
                    + (msg != null ? msg.asText() : err.toString()));
        }
        JsonNode result = root.get("result");
        if (result == null || result.isNull()) {
            throw new IllegalStateException("Missing JSON-RPC result on " + method);
        }
        return result.asText();
    }

    private static boolean wordToBoolean(String word64) {
        return word64.endsWith("1");
    }
}
