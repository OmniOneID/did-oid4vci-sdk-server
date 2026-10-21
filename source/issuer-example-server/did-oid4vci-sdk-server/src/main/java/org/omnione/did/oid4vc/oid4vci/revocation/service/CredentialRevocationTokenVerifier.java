/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.revocation.service;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.ECDSAVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIErrorCode;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIException;
import org.omnione.did.oid4vc.oid4vci.revocation.model.VerifiedCredentialRevocation;
import org.omnione.did.oid4vc.oid4vci.revocation.spi.CredentialRevocationKeyResolver;
import org.springframework.stereotype.Service;

import java.security.PublicKey;
import java.security.interfaces.ECPublicKey;
import java.text.ParseException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Map;

@Service
public class CredentialRevocationTokenVerifier {

    public static final String TOKEN_TYPE = "opendid-credential-revocation+jwt";
    private static final Duration MAX_TOKEN_LIFETIME = Duration.ofMinutes(5);
    private static final Duration CLOCK_SKEW = Duration.ofSeconds(60);

    private final Clock clock;

    public CredentialRevocationTokenVerifier(Clock clock) {
        this.clock = clock;
    }

    @SuppressWarnings("unchecked")
    public VerifiedCredentialRevocation verify(
            String compactToken,
            CredentialRevocationKeyResolver keyResolver) throws OID4VCIException {
        if (compactToken == null || compactToken.isBlank()
                || compactToken.split("\\.", -1).length != 3) {
            throw invalidRequest("revocation_token must be a compact JWS");
        }
        if (keyResolver == null) {
            throw invalidRequest("keyResolver must not be null");
        }

        try {
            SignedJWT signedJwt = SignedJWT.parse(compactToken);
            if (!JWSAlgorithm.ES256.equals(signedJwt.getHeader().getAlgorithm())) {
                throw invalidToken("alg must be ES256");
            }
            if (signedJwt.getHeader().getType() == null
                    || !TOKEN_TYPE.equals(signedJwt.getHeader().getType().toString())) {
                throw invalidToken("typ must be " + TOKEN_TYPE);
            }

            String keyId = requireText(signedJwt.getHeader().getKeyID(), "kid");
            JWTClaimsSet claims = signedJwt.getJWTClaimsSet();
            String holderDid = requireText(claims.getIssuer(), "iss");
            if (!holderDid.equals(didFromKeyId(keyId))) {
                throw invalidToken("kid is not controlled by iss");
            }

            Instant issuedAt = requireDate(claims.getIssueTime(), "iat").toInstant();
            Instant expiresAt = requireDate(claims.getExpirationTime(), "exp").toInstant();
            validateLifetime(issuedAt, expiresAt);

            String nonce = requireText(claims.getStringClaim("nonce"), "nonce");
            Map<String, Object> credentialStatus = claims.getJSONObjectClaim("credential_status");
            Map<String, Object> statusList = credentialStatus == null
                    ? null : (Map<String, Object>) credentialStatus.get("status_list");
            if (statusList == null) {
                throw invalidToken("credential_status.status_list is required");
            }
            String statusListUri = requireText(String.valueOf(statusList.get("uri")),
                    "credential_status.status_list.uri");
            Object rawIndex = statusList == null ? null : statusList.get("idx");
            if (!(rawIndex instanceof Number indexNumber)
                    || indexNumber.longValue() < 0
                    || indexNumber.doubleValue() != indexNumber.longValue()) {
                throw invalidToken("credential_status.status_list.idx must be a non-negative integer");
            }

            PublicKey publicKey = keyResolver.resolve(holderDid, keyId);
            if (!(publicKey instanceof ECPublicKey ecPublicKey)) {
                throw new OID4VCIException(
                        OID4VCIErrorCode.ERR_CODE_REVOCATION_KEY_RESOLUTION_FAILED,
                        "ES256 requires an EC public key");
            }
            if (ecPublicKey.getParams().getCurve().getField().getFieldSize() != 256) {
                throw new OID4VCIException(
                        OID4VCIErrorCode.ERR_CODE_REVOCATION_KEY_RESOLUTION_FAILED,
                        "ES256 requires a P-256 public key");
            }
            if (!signedJwt.verify(new ECDSAVerifier(ecPublicKey))) {
                throw new OID4VCIException(
                        OID4VCIErrorCode.ERR_CODE_JWS_VERIFY_FAILED,
                        "Credential revocation token signature is invalid");
            }

            return new VerifiedCredentialRevocation(
                    holderDid, keyId, nonce, statusListUri, indexNumber.longValue(),
                    issuedAt, expiresAt);
        } catch (OID4VCIException exception) {
            throw exception;
        } catch (ParseException | JOSEException | ClassCastException exception) {
            throw new OID4VCIException(
                    OID4VCIErrorCode.ERR_CODE_REVOCATION_INVALID_TOKEN,
                    "Unable to parse or verify the credential revocation token", exception);
        }
    }

    private void validateLifetime(Instant issuedAt, Instant expiresAt) throws OID4VCIException {
        if (!expiresAt.isAfter(issuedAt)
                || Duration.between(issuedAt, expiresAt).compareTo(MAX_TOKEN_LIFETIME) > 0) {
            throw invalidToken("exp must be after iat and no more than 5 minutes later");
        }
        Instant now = clock.instant();
        if (issuedAt.isAfter(now.plus(CLOCK_SKEW))) {
            throw invalidToken("iat is in the future");
        }
        if (expiresAt.isBefore(now.minus(CLOCK_SKEW))) {
            throw new OID4VCIException(
                    OID4VCIErrorCode.ERR_CODE_REVOCATION_TOKEN_EXPIRED);
        }
    }

    private Date requireDate(Date value, String claim) throws OID4VCIException {
        if (value == null) {
            throw invalidToken(claim + " is required");
        }
        return value;
    }

    private String requireText(String value, String claim) throws OID4VCIException {
        if (value == null || value.isBlank() || "null".equals(value)) {
            throw invalidToken(claim + " is required");
        }
        return value;
    }

    private String didFromKeyId(String keyId) throws OID4VCIException {
        int query = keyId.indexOf('?');
        int fragment = keyId.indexOf('#');
        int end = query >= 0 ? query : fragment;
        if (end < 0 || !keyId.startsWith("did:")) {
            throw invalidToken("kid must be a DID URL");
        }
        return keyId.substring(0, end);
    }

    private OID4VCIException invalidRequest(String reason) {
        return new OID4VCIException(
                OID4VCIErrorCode.ERR_CODE_REVOCATION_INVALID_REQUEST, reason);
    }

    private OID4VCIException invalidToken(String reason) {
        return new OID4VCIException(
                OID4VCIErrorCode.ERR_CODE_REVOCATION_INVALID_TOKEN, reason);
    }
}
