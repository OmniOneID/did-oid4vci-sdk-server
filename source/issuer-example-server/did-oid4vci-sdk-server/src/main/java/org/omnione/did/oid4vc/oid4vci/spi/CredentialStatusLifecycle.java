/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.spi;

import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIException;

import java.util.Optional;

/**
 * Persistence port for the issuer-side lifecycle of credentials backed by a Token Status List.
 * Implementations are responsible for making allocation and state transitions atomic in their
 * persistence technology. The SDK invokes credential generation outside those transactions.
 */
public interface CredentialStatusLifecycle {

    /**
     * Allocates a status reference before credential generation.
     *
     * @return a non-null optional containing an allocation when the format is status-enabled
     */
    Optional<CredentialStatusAllocation> allocate(String userId, String configId, String format)
            throws OID4VCIException;

    /**
     * Allocates a status reference while preserving the DID proven by the holder at issuance.
     * Existing adapters remain source compatible and may opt into DID persistence by overriding
     * this method.
     */
    default Optional<CredentialStatusAllocation> allocate(
            String userId, String subjectDid, String configId, String format)
            throws OID4VCIException {
        return allocate(userId, configId, format);
    }

    /**
     * Completes a previously allocated issuance after credential generation and verification.
     */
    void markIssued(String issuanceId, Object credential) throws OID4VCIException;

    /**
     * Marks a previously allocated issuance as failed. A failed allocation must not be reused.
     */
    void markFailed(String issuanceId, String failureCode, String failureMessage)
            throws OID4VCIException;
}
