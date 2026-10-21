/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.revocation.model;

import java.time.Instant;

public record VerifiedCredentialRevocation(
        String holderDid,
        String keyId,
        String nonce,
        String statusListUri,
        long statusListIndex,
        Instant issuedAt,
        Instant expiresAt) {
}
