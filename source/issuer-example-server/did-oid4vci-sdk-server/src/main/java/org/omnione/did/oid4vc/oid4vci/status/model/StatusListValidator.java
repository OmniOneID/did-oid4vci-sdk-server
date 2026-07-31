/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.status.model;

import java.util.Map;
import java.util.Set;

/**
 * Persistence-independent validation rules shared by Status List models and adapters.
 */
public final class StatusListValidator {

    private static final Set<Integer> SUPPORTED_BITS = Set.of(1, 2, 4, 8);

    private StatusListValidator() {
    }

    public static void validateBits(int bits) {
        if (!SUPPORTED_BITS.contains(bits)) {
            throw new IllegalArgumentException("bits must be one of 1, 2, 4, or 8");
        }
    }

    public static void validateCapacity(long capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be positive");
        }
    }

    public static void validateStatusValue(int bits, Integer value) {
        validateBits(bits);
        int maximumValue = (1 << bits) - 1;
        if (value == null || value < 0 || value > maximumValue) {
            throw new IllegalArgumentException(
                    "status value does not fit in " + bits + " bits: " + value);
        }
    }

    public static void validateStatuses(
            int bits,
            long capacity,
            Map<Long, Integer> statuses) {
        validateBits(bits);
        validateCapacity(capacity);
        if (statuses == null) {
            throw new IllegalArgumentException("statuses must not be null");
        }
        statuses.forEach((index, value) -> {
            if (index == null || index < 0 || index >= capacity) {
                throw new IllegalArgumentException(
                        "status index is outside the Status List capacity: " + index);
            }
            validateStatusValue(bits, value);
        });
    }
}
