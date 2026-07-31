/*
 * Copyright 2026 OmniOne.
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.registry;

import org.junit.jupiter.api.Test;
import org.omnione.did.oid4vc.formatter.oid4vci.generator.VcGenerator;
import org.omnione.did.oid4vc.formatter.oid4vci.generator.dto.IssuerKeyInfo;
import org.omnione.did.oid4vc.oid4vci.spi.CredentialStatusAllocation;
import org.omnione.did.oid4vc.oid4vci.spi.StatusCredentialGenerator;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StatusCredentialGeneratorRegistryTest {

    @Test
    void resolvesGeneratorByExactFormat() {
        StatusCredentialGenerator sdDid = generator("dc+sd-jwt-did");
        StatusCredentialGenerator mdocDid = generator("mso-mdoc-did");
        StatusCredentialGeneratorRegistry registry =
                new StatusCredentialGeneratorRegistry(List.of(sdDid, mdocDid));

        assertThat(registry.getByFormat("dc+sd-jwt-did")).isSameAs(sdDid);
        assertThat(registry.getByFormat("mso-mdoc-did")).isSameAs(mdocDid);
        assertThatThrownBy(() -> registry.getByFormat("dc+sd-jwt-cert"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("dc+sd-jwt-cert");
    }

    @Test
    void rejectsDuplicateFormatImplementations() {
        assertThatThrownBy(() -> new StatusCredentialGeneratorRegistry(List.of(
                generator("dc+sd-jwt-did"), generator("dc+sd-jwt-did"))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Multiple StatusCredentialGenerator")
                .hasMessageContaining("dc+sd-jwt-did");
    }

    private StatusCredentialGenerator generator(String format) {
        return new StatusCredentialGenerator() {
            @Override
            public Set<String> supportedFormats() {
                return Set.of(format);
            }

            @Override
            public Object generate(
                    String requestedFormat,
                    VcGenerator delegate,
                    Map<String, Object> claims,
                    IssuerKeyInfo keyInfo,
                    CredentialStatusAllocation allocation) {
                return format;
            }
        };
    }
}
