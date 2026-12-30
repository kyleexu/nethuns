package com.gantenx.nethuns.source.futu;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;
import org.bouncycastle.crypto.signers.Ed25519Signer;
import org.bouncycastle.crypto.util.PrivateKeyFactory;
import org.bouncycastle.openssl.PEMKeyPair;
import org.bouncycastle.openssl.PEMParser;

/**
 * Futu AppKey 请求签名：Ed25519 + Base64。
 */
public final class FutuSigner {

    private FutuSigner() {}

    public static String buildSignPlain(String timestampMs, String method, String path, String queryString,
            String bodyPart) {
        return timestampMs + "\n" + method + "\n" + path + "\n" + queryString + "\n" + bodyPart;
    }

    public static String sha256Hex(byte[] body) {
        if (body == null || body.length == 0) {
            return "";
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(body);
            StringBuilder sb = new StringBuilder(hashed.length * 2);
            for (byte b : hashed) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    public static String sign(String message, Path keyFile) {
        try {
            Ed25519PrivateKeyParameters privateKey = loadPrivateKey(keyFile);
            byte[] payload = message.getBytes(StandardCharsets.UTF_8);
            Ed25519Signer signer = new Ed25519Signer();
            signer.init(true, privateKey);
            signer.update(payload, 0, payload.length);
            return Base64.getEncoder().encodeToString(signer.generateSignature());
        } catch (Exception e) {
            throw new IllegalStateException("Failed to sign Futu request with " + keyFile, e);
        }
    }

    static Ed25519PrivateKeyParameters loadPrivateKey(Path keyFile) throws IOException {
        try (Reader reader = Files.newBufferedReader(keyFile, StandardCharsets.UTF_8);
                PEMParser parser = new PEMParser(reader)) {
            Object parsed = parser.readObject();
            PrivateKeyInfo keyInfo;
            if (parsed instanceof PEMKeyPair) {
                keyInfo = ((PEMKeyPair) parsed).getPrivateKeyInfo();
            } else if (parsed instanceof PrivateKeyInfo) {
                keyInfo = (PrivateKeyInfo) parsed;
            } else {
                throw new IllegalArgumentException("Unsupported private key format in " + keyFile);
            }
            return (Ed25519PrivateKeyParameters) PrivateKeyFactory.createKey(keyInfo);
        }
    }
}
