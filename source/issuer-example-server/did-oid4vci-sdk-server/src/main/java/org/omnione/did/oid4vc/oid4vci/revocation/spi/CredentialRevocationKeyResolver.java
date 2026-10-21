/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.revocation.spi;

import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIException;

import java.security.PublicKey;

@FunctionalInterface
public interface CredentialRevocationKeyResolver {
    PublicKey resolve(String holderDid, String keyId) throws OID4VCIException;
}
