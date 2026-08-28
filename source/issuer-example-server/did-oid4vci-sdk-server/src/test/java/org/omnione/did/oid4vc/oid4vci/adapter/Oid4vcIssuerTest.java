/*
 * Copyright 2026 OmniOne.
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.adapter;

import org.junit.jupiter.api.Test;
import org.omnione.did.oid4vc.formatter.oid4vci.generator.VcGenerator;
import org.omnione.did.oid4vc.formatter.oid4vci.generator.dto.CredentialStatusInfo;
import org.omnione.did.oid4vc.formatter.oid4vci.generator.dto.IssuerKeyInfo;
import org.omnione.did.oid4vc.oid4vci.spi.CredentialStatusAllocation;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class Oid4vcIssuerTest {

    @Test
    void delegatesStatusAwareIssuanceToSelectedFormatterGenerator() throws Exception {
        AtomicReference<CredentialStatusInfo> receivedStatus = new AtomicReference<>();
        VcGenerator generator = new VcGenerator() {
            @Override
            public String generate(Map<String, Object> claims, IssuerKeyInfo keyInfo) {
                return "without-status";
            }

            @Override
            public String generate(Map<String, Object> claims, IssuerKeyInfo keyInfo,
                                   CredentialStatusInfo status) {
                receivedStatus.set(status);
                return "formatter-status-credential";
            }
        };
        Oid4vcIssuer issuer = new Oid4vcIssuer(generator, Set.of("mso_mdoc-did"));

        Object credential = issuer.issueCredential(
                Map.of("family_name", "Kim"),
                new IssuerKeyInfo(),
                new CredentialStatusAllocation(
                        "issuance-id", "https://issuer.example/status/1", 7));

        assertThat(credential).isEqualTo("formatter-status-credential");
        assertThat(receivedStatus.get()).isEqualTo(
                new CredentialStatusInfo("https://issuer.example/status/1", 7));
    }
}
