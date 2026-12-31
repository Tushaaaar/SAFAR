package com.safar.blockchain;

import org.bouncycastle.asn1.x9.X9ECParameters;
import org.bouncycastle.crypto.digests.SHA256Digest;
import org.bouncycastle.crypto.ec.CustomNamedCurves;
import org.bouncycastle.crypto.params.ECDomainParameters;
import org.bouncycastle.crypto.params.ECPrivateKeyParameters;
import org.bouncycastle.crypto.signers.ECDSASigner;
import org.bouncycastle.crypto.signers.HMacDSAKCalculator;
import org.bouncycastle.math.ec.ECAlgorithms;
import org.bouncycastle.math.ec.ECPoint;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

/**
 * Dependency-light EIP-155 RLP + secp256k1 raw transaction signer using BouncyCastle 1.80
 * (avoids web3j's conflicting Jackson 2 dependency while supporting Sepolia, Polygon Amoy/PoS, Base, and Besu).
 */
public final class EvmRawTransactionSigner {

    private static final X9ECParameters CURVE_PARAMS = CustomNamedCurves.getByName("secp256k1");
    private static final ECDomainParameters DOMAIN = new ECDomainParameters(
            CURVE_PARAMS.getCurve(), CURVE_PARAMS.getG(), CURVE_PARAMS.getN(), CURVE_PARAMS.getH()
    );
    private static final BigInteger HALF_CURVE_ORDER = CURVE_PARAMS.getN().shiftRight(1);

    private final BigInteger privateKey;
    private final ECPoint publicKeyPoint;
    private final String senderAddress;

    public EvmRawTransactionSigner(String privateKeyHex) {
        if (privateKeyHex == null || privateKeyHex.isBlank()) {
            throw new IllegalArgumentException("EVM private key must not be blank");
        }
        String clean = strip0x(privateKeyHex.trim());
        if (clean.length() != 64 || !clean.matches("^[0-9a-fA-F]{64}$")) {
            throw new IllegalArgumentException("EVM private key must be 32 bytes (64 hex chars)");
        }
        this.privateKey = new BigInteger(clean, 16);
        if (this.privateKey.signum() <= 0 || this.privateKey.compareTo(DOMAIN.getN()) >= 0) {
            throw new IllegalArgumentException("EVM private key out of secp256k1 range");
        }
        this.publicKeyPoint = DOMAIN.getG().multiply(this.privateKey).normalize();
        byte[] uncompressed = this.publicKeyPoint.getEncoded(false);
        byte[] pubKeyNoPrefix = Arrays.copyOfRange(uncompressed, 1, uncompressed.length);
        byte[] addrHash = RecordHasher.keccak256(pubKeyNoPrefix);
        byte[] addr20 = Arrays.copyOfRange(addrHash, 12, 32);
        this.senderAddress = "0x" + HexFormat.of().formatHex(addr20).toLowerCase(Locale.ROOT);
    }

    public String senderAddress() {
        return senderAddress;
    }

    public String signEip155Transaction(long chainId,
                                        long nonce,
                                        long gasPriceWei,
                                        long gasLimit,
                                        String toAddressHex,
                                        String dataHex) {
        byte[] toBytes = decodeFixedAddress(toAddressHex);
        byte[] dataBytes = decodeHex(dataHex);

        byte[] signingPayload = rlpList(List.of(
                rlpLong(nonce),
                rlpLong(gasPriceWei),
                rlpLong(gasLimit),
                rlpBytes(toBytes),
                rlpLong(0L),
                rlpBytes(dataBytes),
                rlpLong(chainId),
                rlpBytes(new byte[0]),
                rlpBytes(new byte[0])
        ));

        byte[] msgHash = RecordHasher.keccak256(signingPayload);
        ECDSASigner signer = new ECDSASigner(new HMacDSAKCalculator(new SHA256Digest()));
        signer.init(true, new ECPrivateKeyParameters(privateKey, DOMAIN));
        BigInteger[] rs = signer.generateSignature(msgHash);
        BigInteger r = rs[0];
        BigInteger s = rs[1];
        if (s.compareTo(HALF_CURVE_ORDER) > 0) {
            s = DOMAIN.getN().subtract(s);
        }

        int recId = findRecoveryId(msgHash, r, s);
        BigInteger v = BigInteger.valueOf(chainId).multiply(BigInteger.TWO)
                .add(BigInteger.valueOf(35L + recId));

        byte[] signedRlp = rlpList(List.of(
                rlpLong(nonce),
                rlpLong(gasPriceWei),
                rlpLong(gasLimit),
                rlpBytes(toBytes),
                rlpLong(0L),
                rlpBytes(dataBytes),
                rlpBigInt(v),
                rlpBigInt(r),
                rlpBigInt(s)
        ));
        return "0x" + HexFormat.of().formatHex(signedRlp);
    }

    private int findRecoveryId(byte[] msgHash, BigInteger r, BigInteger s) {
        BigInteger n = DOMAIN.getN();
        BigInteger e = new BigInteger(1, msgHash);
        BigInteger rInv = r.modInverse(n);
        BigInteger srInv = rInv.multiply(s).mod(n);
        BigInteger eInv = n.subtract(e.mod(n)).multiply(rInv).mod(n);

        byte[] xBytes = toFixed32(r);
        for (int recId = 0; recId <= 1; recId++) {
            byte[] comp = new byte[33];
            comp[0] = (byte) (0x02 + recId);
            System.arraycopy(xBytes, 0, comp, 1, 32);
            final ECPoint rPoint;
            try {
                rPoint = DOMAIN.getCurve().decodePoint(comp);
            } catch (RuntimeException ex) {
                continue;
            }
            if (!rPoint.multiply(n).isInfinity()) {
                continue;
            }
            ECPoint qCandidate = ECAlgorithms.sumOfTwoMultiplies(DOMAIN.getG(), eInv, rPoint, srInv).normalize();
            if (qCandidate.equals(publicKeyPoint)) {
                return recId;
            }
        }
        throw new IllegalStateException("Unable to recover secp256k1 public key for EIP-155 signature");
    }

    private static byte[] toFixed32(BigInteger val) {
        byte[] raw = val.toByteArray();
        byte[] out = new byte[32];
        int srcPos = raw[0] == 0 ? 1 : 0;
        int len = raw.length - srcPos;
        System.arraycopy(raw, srcPos, out, 32 - len, len);
        return out;
    }

    private static byte[] rlpLong(long value) {
        if (value == 0L) {
            return rlpBytes(new byte[0]);
        }
        return rlpBigInt(BigInteger.valueOf(value));
    }

    private static byte[] rlpBigInt(BigInteger value) {
        if (value.signum() == 0) {
            return rlpBytes(new byte[0]);
        }
        byte[] raw = value.toByteArray();
        byte[] unsigned = (raw[0] == 0) ? Arrays.copyOfRange(raw, 1, raw.length) : raw;
        return rlpBytes(unsigned);
    }

    private static byte[] rlpBytes(byte[] bytes) {
        if (bytes.length == 1 && (bytes[0] & 0xFF) < 0x80) {
            return bytes;
        }
        byte[] prefix = encodeLength(bytes.length, 0x80);
        byte[] out = new byte[prefix.length + bytes.length];
        System.arraycopy(prefix, 0, out, 0, prefix.length);
        System.arraycopy(bytes, 0, out, prefix.length, bytes.length);
        return out;
    }

    private static byte[] rlpList(List<byte[]> elements) {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        for (byte[] el : elements) {
            buf.writeBytes(el);
        }
        byte[] body = buf.toByteArray();
        byte[] prefix = encodeLength(body.length, 0xC0);
        byte[] out = new byte[prefix.length + body.length];
        System.arraycopy(prefix, 0, out, 0, prefix.length);
        System.arraycopy(body, 0, out, prefix.length, body.length);
        return out;
    }

    private static byte[] encodeLength(int len, int offset) {
        if (len < 56) {
            return new byte[]{(byte) (offset + len)};
        }
        byte[] lenBytes = rlpUnsignedInt(len);
        byte[] out = new byte[1 + lenBytes.length];
        out[0] = (byte) (offset + 55 + lenBytes.length);
        System.arraycopy(lenBytes, 0, out, 1, lenBytes.length);
        return out;
    }

    private static byte[] rlpUnsignedInt(int value) {
        byte[] raw = BigInteger.valueOf(value).toByteArray();
        return raw[0] == 0 ? Arrays.copyOfRange(raw, 1, raw.length) : raw;
    }

    private static byte[] decodeFixedAddress(String hex) {
        String clean = strip0x(hex != null ? hex.trim() : "");
        if (clean.length() != 40) {
            throw new IllegalArgumentException("EVM contract address must be 20 bytes (40 hex chars): " + hex);
        }
        return HexFormat.of().parseHex(clean);
    }

    private static byte[] decodeHex(String hex) {
        if (hex == null || hex.isBlank()) {
            return new byte[0];
        }
        String clean = strip0x(hex.trim());
        if (clean.isEmpty()) {
            return new byte[0];
        }
        if ((clean.length() & 1) == 1) {
            clean = "0" + clean;
        }
        return HexFormat.of().parseHex(clean);
    }

    private static String strip0x(String s) {
        return (s.startsWith("0x") || s.startsWith("0X")) ? s.substring(2) : s;
    }
}
