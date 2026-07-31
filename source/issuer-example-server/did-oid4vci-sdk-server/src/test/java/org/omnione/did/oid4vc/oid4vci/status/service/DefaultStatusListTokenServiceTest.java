/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.status.service;

import org.junit.jupiter.api.Test;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIErrorCode;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIException;
import org.omnione.did.oid4vc.oid4vci.status.codec.TokenStatusListEncoder;
import org.omnione.did.oid4vc.oid4vci.status.model.StatusListDescriptor;
import org.omnione.did.oid4vc.oid4vci.status.model.StatusListSnapshot;
import org.omnione.did.oid4vc.oid4vci.status.model.StatusListToken;
import org.omnione.did.oid4vc.oid4vci.status.spi.StatusListJwtSigner;
import org.omnione.did.oid4vc.oid4vci.status.spi.StatusListSnapshotSource;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DefaultStatusListTokenServiceTest {

    private static final Instant ISSUED_AT = Instant.parse("2026-07-15T00:00:00Z");

    @Test
    void buildsTokenFromInMemorySnapshotUsingInjectedClock() throws OID4VCIException {
        StatusListSnapshot snapshot = new StatusListSnapshot(
                new StatusListDescriptor(
                        "list-1",
                        "https://issuer.example.com/status-lists/1",
                        "dc+sd-jwt",
                        "did:example:issuer#status",
                        2,
                        8,
                        300,
                        4),
                Map.of(0L, 1, 1L, 2));
        StatusListSnapshotSource source = listId -> Optional.of(snapshot);
        CapturingSigner signer = new CapturingSigner();
        DefaultStatusListTokenService service = new DefaultStatusListTokenService(
                source,
                new TokenStatusListEncoder(),
                signer,
                Clock.fixed(ISSUED_AT, ZoneOffset.UTC));

        StatusListToken token = service.generate("list-1");

        assertThat(token.value()).isEqualTo("signed-status-list-jwt");
        assertThat(token.ttlSeconds()).isEqualTo(300);
        assertThat(signer.keyId).isEqualTo("did:example:issuer#status");
        assertThat(signer.claims)
                .containsEntry("sub", "https://issuer.example.com/status-lists/1")
                .containsEntry("iat", ISSUED_AT.getEpochSecond())
                .containsEntry("exp", ISSUED_AT.plusSeconds(300).getEpochSecond())
                .containsEntry("ttl", 300L);
        @SuppressWarnings("unchecked")
        Map<String, Object> encoded = (Map<String, Object>) signer.claims.get("status_list");
        assertThat(encoded).containsEntry("bits", 2);
        assertThat(encoded.get("lst")).isInstanceOf(String.class);
    }

    @Test
    void reportsMissingSnapshotWithoutPersistenceExceptions() {
        DefaultStatusListTokenService service = new DefaultStatusListTokenService(
                listId -> Optional.empty(),
                new TokenStatusListEncoder(),
                new CapturingSigner(),
                Clock.fixed(ISSUED_AT, ZoneOffset.UTC));

        assertThatThrownBy(() -> service.generate("missing"))
                .isInstanceOfSatisfying(OID4VCIException.class, exception -> {
                    assertThat(exception.getErrorCode()).isEqualTo(
                            OID4VCIErrorCode.ERR_CODE_STATUS_LIST_NOT_FOUND.getCode());
                    assertThat(exception.getHttpStatus()).isEqualTo(404);
                    assertThat(exception.getErrorReason()).contains("missing");
                });
    }

    private static class CapturingSigner implements StatusListJwtSigner {
        private String keyId;
        private Map<String, Object> claims;

        @Override
        public String sign(String signingKeyId, Map<String, Object> claims) {
            this.keyId = signingKeyId;
            this.claims = new LinkedHashMap<>(claims);
            return "signed-status-list-jwt";
        }
    }
}
