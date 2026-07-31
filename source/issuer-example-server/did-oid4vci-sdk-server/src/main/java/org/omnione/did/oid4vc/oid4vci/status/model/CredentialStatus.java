/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.status.model;

/**
 * Credential status values encoded in a Token Status List entry.
 */
public enum CredentialStatus {
    VALID(0),
    INVALID(1),
    SUSPENDED(2),
    RESERVED(3);

    private final int value;

    CredentialStatus(int value) {
        this.value = value;
    }

    public int getValue() {
        return value;
    }

    public boolean fitsInBits(int bits) {
        StatusListValidator.validateBits(bits);
        return value <= (1 << bits) - 1;
    }
}
