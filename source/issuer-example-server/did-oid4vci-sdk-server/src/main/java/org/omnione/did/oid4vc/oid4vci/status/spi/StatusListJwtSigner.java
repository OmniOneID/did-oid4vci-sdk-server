/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.status.spi;

import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIException;

import java.util.Map;

/**
 * Signing port used after the SDK constructs Status List Token claims.
 */
public interface StatusListJwtSigner {

    String sign(String signingKeyId, Map<String, Object> claims) throws OID4VCIException;
}
