/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.spi;

import java.net.URI;
import java.net.URISyntaxException;

public record CredentialStatusAllocation(String issuanceId, String uri, long index) {

    public CredentialStatusAllocation {
        requireText(issuanceId, "issuanceId");
        requireAbsoluteUri(uri);
        if (index < 0) {
            throw new IllegalArgumentException("index must not be negative");
        }
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }

    private static void requireAbsoluteUri(String value) {
        requireText(value, "uri");
        try {
            if (!new URI(value).isAbsolute()) {
                throw new IllegalArgumentException("uri must be absolute");
            }
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("uri must be a valid absolute URI", e);
        }
    }
}
