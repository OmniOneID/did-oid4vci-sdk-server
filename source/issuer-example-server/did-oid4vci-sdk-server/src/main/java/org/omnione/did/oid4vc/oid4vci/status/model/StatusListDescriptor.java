/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.status.model;

import java.net.URI;
import java.net.URISyntaxException;

/**
 * Persistence-independent metadata required to create a Status List Token.
 */
public record StatusListDescriptor(
        String id,
        String uri,
        String format,
        String signingKeyId,
        int bits,
        long capacity,
        long ttlSeconds,
        long version) {

    public StatusListDescriptor {
        requireText(id, "id");
        requireAbsoluteUri(uri);
        requireText(format, "format");
        requireText(signingKeyId, "signingKeyId");
        StatusListValidator.validateBits(bits);
        StatusListValidator.validateCapacity(capacity);
        if (ttlSeconds <= 0) {
            throw new IllegalArgumentException("ttlSeconds must be positive");
        }
        if (version < 0) {
            throw new IllegalArgumentException("version must not be negative");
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
