package com.gantenx.nethuns.source.futu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Base64;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.crypto.AsymmetricCipherKeyPair;
import org.bouncycastle.crypto.generators.Ed25519KeyPairGenerator;
import org.bouncycastle.crypto.params.Ed25519KeyGenerationParameters;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;
import org.bouncycastle.crypto.params.Ed25519PublicKeyParameters;
import org.bouncycastle.crypto.signers.Ed25519Signer;
import org.bouncycastle.crypto.util.PrivateKeyInfoFactory;
import org.bouncycastle.openssl.jcajce.JcaPEMWriter;
import org.junit.jupiter.api.Test;

class FutuSignerTest {

    @Test
    void signPlainJoinsFiveFieldsWithNewlines() {
        String plain = FutuSigner.buildSignPlain("1782357937000", "GET", "/api/v1.0/quote/trading-days",
                "market=HK&start=2025-12-22&end=2025-12-26", "");
        assertEquals("1782357937000\nGET\n/api/v1.0/quote/trading-days\nmarket=HK&start=2025-12-22&end=2025-12-26\n",
                plain);
        assertEquals("", FutuSigner.sha256Hex(new byte[0]));
    }

    @Test
    void ed25519SignatureVerifies() throws Exception {
        Ed25519KeyPairGenerator generator = new Ed25519KeyPairGenerator();
        generator.init(new Ed25519KeyGenerationParameters(new SecureRandom()));
        AsymmetricCipherKeyPair pair = generator.generateKeyPair();
        Ed25519PrivateKeyParameters privateKey = (Ed25519PrivateKeyParameters) pair.getPrivate();
        Ed25519PublicKeyParameters publicKey = (Ed25519PublicKeyParameters) pair.getPublic();

        Path keyFile = Files.createTempFile("futu-test", ".pem");
        PrivateKeyInfo keyInfo = PrivateKeyInfoFactory.createPrivateKeyInfo(privateKey);
        try (JcaPEMWriter writer = new JcaPEMWriter(Files.newBufferedWriter(keyFile, StandardCharsets.UTF_8))) {
            writer.writeObject(keyInfo);
        }

        String message = FutuSigner.buildSignPlain("1", "GET", "/api/v1.0/quote/US.QQQ/history-kline", "ktype=2", "");
        String signature = FutuSigner.sign(message, keyFile);
        byte[] sig = Base64.getDecoder().decode(signature);

        Ed25519Signer verifier = new Ed25519Signer();
        verifier.init(false, publicKey);
        byte[] payload = message.getBytes(StandardCharsets.UTF_8);
        verifier.update(payload, 0, payload.length);
        assertTrue(verifier.verifySignature(sig));
        Files.deleteIfExists(keyFile);
    }
}
