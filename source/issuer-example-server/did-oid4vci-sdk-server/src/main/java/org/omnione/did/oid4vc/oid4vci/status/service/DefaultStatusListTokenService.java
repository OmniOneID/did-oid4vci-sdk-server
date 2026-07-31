/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.status.service;

import io.micrometer.core.instrument.Metrics;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIErrorCode;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIException;
import org.omnione.did.oid4vc.oid4vci.status.codec.EncodedStatusList;
import org.omnione.did.oid4vc.oid4vci.status.codec.StatusListEncoder;
import org.omnione.did.oid4vc.oid4vci.status.model.StatusListDescriptor;
import org.omnione.did.oid4vc.oid4vci.status.model.StatusListSnapshot;
import org.omnione.did.oid4vc.oid4vci.status.model.StatusListToken;
import org.omnione.did.oid4vc.oid4vci.status.spi.StatusListJwtSigner;
import org.omnione.did.oid4vc.oid4vci.status.spi.StatusListSnapshotSource;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Persistence-independent Status List Token creation service.
 */
@Service
@Profile("!local")
public class DefaultStatusListTokenService implements StatusListTokenService {

    private final StatusListSnapshotSource snapshotSource;
    private final StatusListEncoder encoder;
    private final StatusListJwtSigner signer;
    private final Clock clock;

    public DefaultStatusListTokenService(
            StatusListSnapshotSource snapshotSource,
            StatusListEncoder encoder,
            StatusListJwtSigner signer,
            Clock clock) {
        this.snapshotSource = snapshotSource;
        this.encoder = encoder;
        this.signer = signer;
        this.clock = clock;
    }

    @Override
    public StatusListToken generate(String statusListId) throws OID4VCIException {
        requireText(statusListId, "statusListId");
        StatusListSnapshot snapshot = snapshotSource.findById(statusListId)
                .orElseThrow(() -> new OID4VCIException(
                        OID4VCIErrorCode.ERR_CODE_STATUS_LIST_NOT_FOUND,
                        "statusListId=" + statusListId));
        StatusListDescriptor descriptor = snapshot.descriptor();
        EncodedStatusList encoded = encoder.encode(
                descriptor.bits(), descriptor.capacity(), snapshot.statuses());
        Instant issuedAt = clock.instant();

        Map<String, Object> statusListClaim = new LinkedHashMap<>();
        statusListClaim.put("bits", encoded.bits());
        statusListClaim.put("lst", encoded.encodedList());

        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("sub", descriptor.uri());
        claims.put("iat", issuedAt.getEpochSecond());
        claims.put("exp", issuedAt.plusSeconds(descriptor.ttlSeconds()).getEpochSecond());
        claims.put("ttl", descriptor.ttlSeconds());
        claims.put("status_list", statusListClaim);

        String token = signer.sign(descriptor.signingKeyId(), claims);
        Metrics.counter("oid4vc.status.token.generated", "format", descriptor.format()).increment();
        return new StatusListToken(token, descriptor.ttlSeconds());
    }

    private void requireText(String value, String name) throws OID4VCIException {
        if (value == null || value.isBlank()) {
            throw new OID4VCIException(
                    OID4VCIErrorCode.ERR_CODE_GENERAL_INVALID_PARAMETER,
                    name + " must not be blank");
        }
    }
}
