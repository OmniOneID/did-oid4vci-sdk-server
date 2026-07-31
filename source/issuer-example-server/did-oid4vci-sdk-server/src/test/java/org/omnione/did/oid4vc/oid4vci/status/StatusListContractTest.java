/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.status;

import org.junit.jupiter.api.Test;
import org.omnione.did.oid4vc.oid4vci.spi.CredentialStatusAllocation;
import org.omnione.did.oid4vc.oid4vci.status.model.StatusListDescriptor;
import org.omnione.did.oid4vc.oid4vci.status.model.StatusListSnapshot;
import org.omnione.did.oid4vc.oid4vci.status.spi.StatusListSnapshotSource;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StatusListContractTest {

    @Test
    void representsStatusListWithoutPersistenceTypes() {
        StatusListDescriptor descriptor = descriptor();
        StatusListSnapshot snapshot = new StatusListSnapshot(
                descriptor, Map.of(0L, 0, 7L, 2));
        StatusListSnapshotSource source = listId -> "list-1".equals(listId)
                ? Optional.of(snapshot) : Optional.empty();

        assertThat(source.findById("list-1")).contains(snapshot);
        assertThat(source.findById("missing")).isEmpty();
        assertThat(snapshot.descriptor().id()).isEqualTo("list-1");
    }

    @Test
    void snapshotDefensivelyCopiesAndProtectsStatuses() {
        Map<Long, Integer> statuses = new LinkedHashMap<>();
        statuses.put(1L, 1);

        StatusListSnapshot snapshot = new StatusListSnapshot(descriptor(), statuses);
        statuses.put(2L, 2);

        assertThat(snapshot.statuses()).containsExactly(Map.entry(1L, 1));
        assertThatThrownBy(() -> snapshot.statuses().put(2L, 2))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void descriptorRejectsInvalidProtocolMetadata() {
        assertThatThrownBy(() -> descriptor(null, 2, 8, 300, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("uri");
        assertThatThrownBy(() -> descriptor("relative/status-list", 2, 8, 300, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("absolute");
        assertThatThrownBy(() -> descriptor("https://issuer.example/status-lists/1", 3, 8, 300, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("bits");
        assertThatThrownBy(() -> descriptor("https://issuer.example/status-lists/1", 2, 0, 300, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("capacity");
        assertThatThrownBy(() -> descriptor("https://issuer.example/status-lists/1", 2, 8, 0, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ttlSeconds");
        assertThatThrownBy(() -> descriptor("https://issuer.example/status-lists/1", 2, 8, 300, -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("version");
    }

    @Test
    void snapshotRejectsOutOfRangeIndexesAndValues() {
        assertThatThrownBy(() -> new StatusListSnapshot(descriptor(), Map.of(8L, 0)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("capacity");
        assertThatThrownBy(() -> new StatusListSnapshot(descriptor(), Map.of(0L, 4)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("2 bits");
    }

    @Test
    void allocationRequiresStableIdentifiersAndNonNegativeIndex() {
        CredentialStatusAllocation allocation = new CredentialStatusAllocation(
                "issuance-1", "https://issuer.example/status-lists/1", 7);

        assertThat(allocation.index()).isEqualTo(7);
        assertThatThrownBy(() -> new CredentialStatusAllocation(
                " ", "https://issuer.example/status-lists/1", 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("issuanceId");
        assertThatThrownBy(() -> new CredentialStatusAllocation(
                "issuance-1", "/status-lists/1", 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("absolute");
        assertThatThrownBy(() -> new CredentialStatusAllocation(
                "issuance-1", "https://issuer.example/status-lists/1", -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("index");
    }

    private StatusListDescriptor descriptor() {
        return descriptor("https://issuer.example/status-lists/1", 2, 8, 300, 0);
    }

    private StatusListDescriptor descriptor(
            String uri,
            int bits,
            long capacity,
            long ttlSeconds,
            long version) {
        return new StatusListDescriptor(
                "list-1", uri, "dc+sd-jwt", "status-list", bits,
                capacity, ttlSeconds, version);
    }
}
