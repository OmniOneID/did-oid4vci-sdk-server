/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.status.signing;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.crypto.ECDSAVerifier;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;
import org.omnione.did.oid4vc.formatter.oid4vci.generator.dto.IssuerKeyInfo;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIErrorCode;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIException;
import org.omnione.did.oid4vc.oid4vci.service.KeyDataProvider;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CompactStatusListJwtSignerTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void createsVerifiableEs256StatusListJwtUsingCompactSigner() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair keyPair = generator.generateKeyPair();
        AtomicReference<String> usedKeyId = new AtomicReference<>();
        AtomicReference<byte[]> signedDigest = new AtomicReference<>();

        IssuerKeyInfo keyInfo = new IssuerKeyInfo();
        keyInfo.setIssuerKeyAlgorithm("Secp256r1");
        keyInfo.setIssuerKid("did:example:issuer#status");
        keyInfo.setCompactSigner((keyId, digest) -> {
            usedKeyId.set(keyId);
            signedDigest.set(digest.clone());
            Signature signature = Signature.getInstance("NONEwithECDSAinP1363Format");
            signature.initSign(keyPair.getPrivate());
            signature.update(digest);
            return signature.sign();
        });
        KeyDataProvider keyDataProvider = keyDataProvider(keyInfo);

        CompactStatusListJwtSigner signer = new CompactStatusListJwtSigner(
                keyDataProvider, objectMapper);
        String jwt = signer.sign(
                "assert",
                Map.of("sub", "https://issuer.example/status-lists/1"));

        String[] parts = jwt.split("\\.");
        Map<String, Object> header = decode(parts[0]);
        Map<String, Object> payload = decode(parts[1]);
        byte[] expectedDigest = MessageDigest.getInstance("SHA-256")
                .digest((parts[0] + "." + parts[1]).getBytes(StandardCharsets.UTF_8));

        assertThat(parts).hasSize(3);
        assertThat(header)
                .containsEntry("alg", "ES256")
                .containsEntry("kid", "did:example:issuer#status")
                .containsEntry("typ", "statuslist+jwt");
        assertThat(payload).containsEntry("sub", "https://issuer.example/status-lists/1");
        assertThat(Base64.getUrlDecoder().decode(parts[2])).hasSize(64);
        assertThat(usedKeyId).hasValue("assert");
        assertThat(signedDigest.get()).isEqualTo(expectedDigest);
        assertThat(SignedJWT.parse(jwt).verify(
                new ECDSAVerifier((ECPublicKey) keyPair.getPublic()))).isTrue();
    }

    @Test
    void rejectsUnsupportedKeyAndInvalidCompactSignature() {
        IssuerKeyInfo unsupportedKey = new IssuerKeyInfo();
        unsupportedKey.setIssuerKeyAlgorithm("RSA");
        assertThatThrownBy(() -> new CompactStatusListJwtSigner(
                keyDataProvider(unsupportedKey), objectMapper).sign("key-1", Map.of()))
                .isInstanceOfSatisfying(OID4VCIException.class, exception -> {
                    assertThat(exception.getErrorCode()).isEqualTo(
                            OID4VCIErrorCode.ERR_CODE_JWS_UNSUPPORTED_ALGORITHM.getCode());
                    assertThat(exception.getErrorReason()).contains("Secp256r1");
                });

        IssuerKeyInfo invalidSignature = new IssuerKeyInfo();
        invalidSignature.setIssuerKeyAlgorithm("Secp256r1");
        invalidSignature.setIssuerKid("did:example:issuer#status");
        invalidSignature.setCompactSigner((keyId, digest) -> new byte[63]);
        assertThatThrownBy(() -> new CompactStatusListJwtSigner(
                keyDataProvider(invalidSignature), objectMapper).sign("key-1", Map.of()))
                .isInstanceOfSatisfying(OID4VCIException.class, exception -> {
                    assertThat(exception.getErrorCode()).isEqualTo(
                            OID4VCIErrorCode.ERR_CODE_JWS_SIGN_FAILED.getCode());
                    assertThat(exception.getErrorReason()).contains("64 bytes");
                });
    }

    private KeyDataProvider keyDataProvider(IssuerKeyInfo keyInfo) {
        KeyDataProvider provider = mock(KeyDataProvider.class);
        when(provider.getKeyInfo("status-list", "StatusList")).thenReturn(keyInfo);
        return provider;
    }

    private Map<String, Object> decode(String value) throws Exception {
        return objectMapper.readValue(
                Base64.getUrlDecoder().decode(value),
                new TypeReference<>() {
                });
    }
}
