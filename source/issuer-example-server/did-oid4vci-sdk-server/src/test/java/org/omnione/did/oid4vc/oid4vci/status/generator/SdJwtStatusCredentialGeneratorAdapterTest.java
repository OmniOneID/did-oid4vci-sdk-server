/*
 * Copyright 2026 OmniOne.
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.status.generator;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.crypto.ECDSAVerifier;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;
import org.omnione.did.oid4vc.formatter.oid4vci.generator.dto.IssuerKeyInfo;
import org.omnione.did.oid4vc.oid4vci.spi.CredentialStatusAllocation;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SdJwtStatusCredentialGeneratorAdapterTest {

    @Test
    void keepsStatusIssuerSignedWhileUserClaimsRemainDisclosable() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair issuerKey = generator.generateKeyPair();
        ECPublicKey holderKey = (ECPublicKey) generator.generateKeyPair().getPublic();

        IssuerKeyInfo keyInfo = new IssuerKeyInfo();
        keyInfo.setPrivateKey(Base64.getEncoder().encodeToString(issuerKey.getPrivate().getEncoded()));
        keyInfo.setIssuerKid("did:example:issuer#key-1");
        keyInfo.setCredentialSchemaUrl("https://issuer.example.com/schema");
        keyInfo.setX5cList(List.of());
        keyInfo.setProofJwk(Map.of(
                "kty", "EC", "crv", "P-256",
                "x", coordinate(holderKey.getW().getAffineX().toByteArray()),
                "y", coordinate(holderKey.getW().getAffineY().toByteArray())));

        CredentialStatusAllocation allocation = new CredentialStatusAllocation(
                "issuance-id", "https://issuer.example.com/status-lists/sd-jwt-1", 12L);
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("given_name", "Alice");
        claims.put("family_name", "Kim");
        claims.put("status", Map.of("status_list", Map.of(
                "uri", allocation.uri(), "idx", allocation.index())));

        String credential = (String) new SdJwtStatusCredentialGeneratorAdapter()
                .generate("dc+sd-jwt-did", null, claims, keyInfo, allocation);
        String[] parts = credential.split("~", -1);
        SignedJWT issuerSigned = SignedJWT.parse(parts[0]);

        assertThat(issuerSigned.getHeader().getType().toString()).isEqualTo("dc+sd-jwt-did");
        assertThat(issuerSigned.getHeader().getKeyID()).isEqualTo(keyInfo.getIssuerKid());
        assertThat(issuerSigned.getHeader().getX509CertChain()).isNull();
        assertThat(issuerSigned.verify(new ECDSAVerifier((ECPublicKey) issuerKey.getPublic())))
                .isTrue();
        Map<String, Object> status = issuerSigned.getJWTClaimsSet().getJSONObjectClaim("status");
        assertThat(status).isNotNull();
        @SuppressWarnings("unchecked")
        Map<String, Object> statusList = (Map<String, Object>) status.get("status_list");
        assertThat(statusList)
                .containsEntry("uri", allocation.uri())
                .containsEntry("idx", allocation.index());

        ObjectMapper mapper = new ObjectMapper();
        List<List<Object>> disclosures = java.util.Arrays.stream(parts)
                .skip(1)
                .filter(part -> !part.isEmpty())
                .map(part -> decodeDisclosure(mapper, part))
                .toList();
        assertThat(disclosures).extracting(disclosure -> disclosure.get(1))
                .containsExactlyInAnyOrder("given_name", "family_name")
                .doesNotContain("status");
    }

    @Test
    void usesX5cHeaderForBaseAndCertificateFormats() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair issuerKey = generator.generateKeyPair();
        ECPublicKey holderKey = (ECPublicKey) generator.generateKeyPair().getPublic();

        IssuerKeyInfo keyInfo = new IssuerKeyInfo();
        keyInfo.setPrivateKey(Base64.getEncoder().encodeToString(issuerKey.getPrivate().getEncoded()));
        keyInfo.setIssuerKid("did:example:issuer#key-1");
        keyInfo.setCredentialSchemaUrl("https://issuer.example.com/schema");
        keyInfo.setX5cList(List.of(Base64.getEncoder().encodeToString("certificate".getBytes())));
        keyInfo.setProofJwk(Map.of(
                "kty", "EC", "crv", "P-256",
                "x", coordinate(holderKey.getW().getAffineX().toByteArray()),
                "y", coordinate(holderKey.getW().getAffineY().toByteArray())));
        CredentialStatusAllocation allocation = new CredentialStatusAllocation(
                "issuance-id", "https://issuer.example.com/status-lists/sd-jwt-1", 12L);

        for (String format : List.of("dc+sd-jwt", "dc+sd-jwt-cert")) {
            String credential = (String) new SdJwtStatusCredentialGeneratorAdapter().generate(
                    format, null, Map.of("given_name", "Alice"), keyInfo, allocation);
            SignedJWT issuerSigned = SignedJWT.parse(credential.split("~", -1)[0]);

            assertThat(issuerSigned.getHeader().getType().toString()).isEqualTo("dc+sd-jwt");
            assertThat(issuerSigned.getHeader().getKeyID()).isNull();
            assertThat(issuerSigned.getHeader().getX509CertChain()).hasSize(1);
        }
    }

    @Test
    void didFormatUsesKidEvenWhenCompactSignerHasAnX5cChain() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair issuerKey = generator.generateKeyPair();
        ECPublicKey holderKey = (ECPublicKey) generator.generateKeyPair().getPublic();

        IssuerKeyInfo keyInfo = new IssuerKeyInfo();
        keyInfo.setIssuerKid("did:example:issuer#key-1");
        keyInfo.setIssuerKeyAlgorithm("Secp256r1");
        keyInfo.setCredentialSchemaUrl("https://issuer.example.com/schema");
        keyInfo.setX5cList(List.of(Base64.getEncoder().encodeToString("certificate".getBytes())));
        keyInfo.setCompactSigner((keyId, digest) -> {
            Signature signature = Signature.getInstance("NONEwithECDSAinP1363Format");
            signature.initSign(issuerKey.getPrivate());
            signature.update(digest);
            return signature.sign();
        });
        keyInfo.setProofJwk(Map.of(
                "kty", "EC", "crv", "P-256",
                "x", coordinate(holderKey.getW().getAffineX().toByteArray()),
                "y", coordinate(holderKey.getW().getAffineY().toByteArray())));
        CredentialStatusAllocation allocation = new CredentialStatusAllocation(
                "issuance-id", "https://issuer.example.com/status-lists/sd-jwt-1", 12L);

        String credential = (String) new SdJwtStatusCredentialGeneratorAdapter().generate(
                "dc+sd-jwt-did", null, Map.of("given_name", "Alice"), keyInfo, allocation);
        SignedJWT issuerSigned = SignedJWT.parse(credential.split("~", -1)[0]);

        assertThat(issuerSigned.getHeader().getType().toString()).isEqualTo("dc+sd-jwt-did");
        assertThat(issuerSigned.getHeader().getKeyID()).isEqualTo(keyInfo.getIssuerKid());
        assertThat(issuerSigned.getHeader().getX509CertChain()).isNull();
        assertThat(issuerSigned.verify(new ECDSAVerifier((ECPublicKey) issuerKey.getPublic())))
                .isTrue();
    }

    @SuppressWarnings("unchecked")
    private List<Object> decodeDisclosure(ObjectMapper mapper, String disclosure) {
        try {
            return (List<Object>) mapper.readValue(
                    Base64.getUrlDecoder().decode(disclosure), List.class);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    private String coordinate(byte[] value) {
        byte[] unsigned = new byte[32];
        int sourceOffset = Math.max(0, value.length - unsigned.length);
        int length = Math.min(value.length, unsigned.length);
        System.arraycopy(value, sourceOffset, unsigned, unsigned.length - length, length);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(unsigned);
    }
}
