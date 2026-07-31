/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.status.signing;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.omnione.did.oid4vc.formatter.oid4vci.generator.CompactSigner;
import org.omnione.did.oid4vc.formatter.oid4vci.generator.dto.IssuerKeyInfo;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIErrorCode;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIException;
import org.omnione.did.oid4vc.oid4vci.service.KeyDataProvider;
import org.omnione.did.oid4vc.oid4vci.status.spi.StatusListJwtSigner;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * SDK implementation of ES256 Status List JWT compact serialization.
 * Operational key access remains behind {@link KeyDataProvider} and {@link CompactSigner}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CompactStatusListJwtSigner implements StatusListJwtSigner {

    private static final Base64.Encoder BASE64_URL = Base64.getUrlEncoder().withoutPadding();

    private final KeyDataProvider keyDataProvider;
    private final ObjectMapper objectMapper;

    @Override
    public String sign(String signingKeyId, Map<String, Object> claims)
            throws OID4VCIException {
        requireText(signingKeyId, "signingKeyId");
        if (claims == null) {
            throw new OID4VCIException(
                    OID4VCIErrorCode.ERR_CODE_GENERAL_NULL_PARAMETER,
                    "claims must not be null");
        }

        IssuerKeyInfo keyInfo = keyDataProvider.getKeyInfo("status-list", "StatusList");
        if (keyInfo == null) {
            throw signingFailure("Status List signing key is not configured", null);
        }
        if (!"Secp256r1".equalsIgnoreCase(keyInfo.getIssuerKeyAlgorithm())) {
            throw new OID4VCIException(
                    OID4VCIErrorCode.ERR_CODE_JWS_UNSUPPORTED_ALGORITHM,
                    "Status List JWT signing supports Secp256r1/ES256 only");
        }

        CompactSigner compactSigner = keyInfo.getCompactSigner();
        if (compactSigner == null) {
            throw signingFailure(
                    "Compact signer is not configured for Status List JWT signing", null);
        }
        String issuerKid = keyInfo.getIssuerKid();
        requireText(issuerKid, "issuerKid");

        Map<String, Object> header = new LinkedHashMap<>();
        header.put("alg", "ES256");
        header.put("kid", issuerKid);
        header.put("typ", "statuslist+jwt");

        String signingInput = encodeJson(header) + "." + encodeJson(claims);
        try {
            byte[] digest = sha256(signingInput);
            byte[] signature = compactSigner.sign(signingKeyId, digest);
            if (signature == null || signature.length != 64) {
                throw signingFailure(
                        "ES256 compact signature must contain exactly 64 bytes", null);
            }
            return signingInput + "." + BASE64_URL.encodeToString(signature);
        } catch (OID4VCIException exception) {
            throw exception;
        } catch (Exception e) {
            log.error("Failed to sign Status List JWT: keyId={}", signingKeyId, e);
            throw signingFailure("Failed to sign Status List JWT", e);
        }
    }

    private byte[] sha256(String signingInput) throws OID4VCIException {
        try {
            return MessageDigest.getInstance("SHA-256")
                    .digest(signingInput.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw signingFailure("SHA-256 is not available", e);
        }
    }

    private String encodeJson(Map<String, Object> value) throws OID4VCIException {
        try {
            return BASE64_URL.encodeToString(objectMapper.writeValueAsBytes(value));
        } catch (JsonProcessingException e) {
            throw signingFailure("Failed to serialize Status List JWT", e);
        }
    }

    private void requireText(String value, String name) throws OID4VCIException {
        if (value == null || value.isBlank()) {
            throw new OID4VCIException(
                    OID4VCIErrorCode.ERR_CODE_GENERAL_INVALID_PARAMETER,
                    name + " must not be blank");
        }
    }

    private OID4VCIException signingFailure(String reason, Throwable cause) {
        return new OID4VCIException(
                OID4VCIErrorCode.ERR_CODE_JWS_SIGN_FAILED,
                reason,
                cause);
    }
}
