/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.spi;

import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIException;

import java.util.Map;

/**
 * Resolves externally identified holder keys used by an OID4VCI JWT proof.
 */
public interface ProofKeyResolver {

    ResolvedProofKey resolve(String keyId) throws OID4VCIException;

    record ResolvedProofKey(String subjectDid, Map<String, Object> publicJwk) {
    }
}
