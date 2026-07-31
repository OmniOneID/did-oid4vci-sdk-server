/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.status.spi;

import org.omnione.did.oid4vc.oid4vci.status.model.StatusListSnapshot;

import java.util.Optional;

/**
 * Persistence port that supplies the complete state needed to create a Status List Token.
 */
@FunctionalInterface
public interface StatusListSnapshotSource {

    /**
     * Looks up a snapshot by an implementation-independent string identifier.
     *
     * @return a non-null optional containing the snapshot when it exists
     */
    Optional<StatusListSnapshot> findById(String listId);
}
