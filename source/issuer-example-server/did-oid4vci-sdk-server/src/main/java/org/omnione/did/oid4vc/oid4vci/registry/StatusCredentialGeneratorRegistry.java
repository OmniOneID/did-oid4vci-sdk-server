/*
 * Copyright 2026 OmniOne.
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.registry;

import org.omnione.did.oid4vc.oid4vci.spi.StatusCredentialGenerator;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class StatusCredentialGeneratorRegistry {

    private final Map<String, StatusCredentialGenerator> generatorsByFormat = new LinkedHashMap<>();

    public StatusCredentialGeneratorRegistry(List<StatusCredentialGenerator> generators) {
        for (StatusCredentialGenerator generator : generators) {
            for (String format : generator.supportedFormats()) {
                StatusCredentialGenerator previous = generatorsByFormat.putIfAbsent(format, generator);
                if (previous != null) {
                    throw new IllegalStateException(
                            "Multiple StatusCredentialGenerator beans are registered for format: " + format);
                }
            }
        }
    }

    public StatusCredentialGenerator getByFormat(String format) {
        StatusCredentialGenerator generator = generatorsByFormat.get(format);
        if (generator == null) {
            throw new IllegalStateException(
                    "No StatusCredentialGenerator is registered for format: " + format);
        }
        return generator;
    }
}
