/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.dto.revocation;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;

public record CredentialRevocationResponse(
        @JsonProperty("credential_status") CredentialStatusResult credentialStatus,
        @JsonProperty("revoked_at") Instant revokedAt) {

    public record CredentialStatusResult(
            @JsonProperty("status_list") StatusListReference statusList,
            String status) {
    }

    public record StatusListReference(String uri, long idx) {
    }
}
