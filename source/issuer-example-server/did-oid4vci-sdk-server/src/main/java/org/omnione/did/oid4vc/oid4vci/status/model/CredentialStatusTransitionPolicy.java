/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.status.model;

import java.util.Objects;

/**
 * Pure credential status transition policy, independent of persistence and transactions.
 */
public final class CredentialStatusTransitionPolicy {

    private CredentialStatusTransitionPolicy() {
    }

    public static boolean isAllowed(CredentialStatus current, CredentialStatus requested) {
        Objects.requireNonNull(current, "current must not be null");
        Objects.requireNonNull(requested, "requested must not be null");
        if (current == requested) {
            return true;
        }
        return switch (current) {
            case VALID -> requested == CredentialStatus.SUSPENDED
                    || requested == CredentialStatus.INVALID;
            case SUSPENDED -> requested == CredentialStatus.VALID
                    || requested == CredentialStatus.INVALID;
            case INVALID, RESERVED -> false;
        };
    }
}
