/*
 * Copyright 2026 OmniOne.
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.spi;

import org.omnione.did.oid4vc.formatter.oid4vci.generator.VcGenerator;
import org.omnione.did.oid4vc.formatter.oid4vci.generator.dto.IssuerKeyInfo;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIException;

import java.util.Map;
import java.util.Set;

/**
 * Decorates a formatter generator with a format-specific status reference.
 */
public interface StatusCredentialGenerator {

    Set<String> supportedFormats();

    Object generate(
            String format,
            VcGenerator delegate,
            Map<String, Object> claims,
            IssuerKeyInfo keyInfo,
            CredentialStatusAllocation allocation) throws OID4VCIException;
}
