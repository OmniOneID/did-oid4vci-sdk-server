/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.status.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable point-in-time view of a Status List and its allocated status values.
 */
public record StatusListSnapshot(
        StatusListDescriptor descriptor,
        Map<Long, Integer> statuses) {

    public StatusListSnapshot {
        Objects.requireNonNull(descriptor, "descriptor must not be null");
        Objects.requireNonNull(statuses, "statuses must not be null");
        StatusListValidator.validateStatuses(
                descriptor.bits(), descriptor.capacity(), statuses);
        statuses = Collections.unmodifiableMap(new LinkedHashMap<>(statuses));
    }
}
