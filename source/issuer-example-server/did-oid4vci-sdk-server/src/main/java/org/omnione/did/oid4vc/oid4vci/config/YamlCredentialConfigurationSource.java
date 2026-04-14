/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.omnione.did.oid4vc.oid4vci.config;

import org.omnione.did.oid4vc.oid4vci.spi.CredentialConfigurationSource;
import org.omnione.did.oid4vc.oid4vci.spi.model.CredentialConfigurationDefinition;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

public class YamlCredentialConfigurationSource implements CredentialConfigurationSource {

    private final IssuerSdkProperties properties;

    public YamlCredentialConfigurationSource(IssuerSdkProperties properties) {
        this.properties = properties;
    }

    @Override
    public Optional<CredentialConfigurationDefinition> findByConfigId(String configId) {
        if (properties.getCredentialConfigurations() == null) {
            return Optional.empty();
        }

        IssuerSdkProperties.CredentialConfig config = properties.getCredentialConfigurations().get(configId);
        if (config == null) {
            return Optional.empty();
        }

        return Optional.of(toDefinition(configId, config));
    }

    @Override
    public Optional<CredentialConfigurationDefinition> findByIdentifier(String identifier) {
        if (properties.getCredentialConfigurations() == null) {
            return Optional.empty();
        }

        return properties.getCredentialConfigurations().entrySet().stream()
                .filter(entry -> entry.getValue() != null
                        && entry.getValue().getIdentifiers() != null
                        && entry.getValue().getIdentifiers().contains(identifier))
                .map(entry -> toDefinition(entry.getKey(), entry.getValue()))
                .findFirst();
    }

    @Override
    public List<CredentialConfigurationDefinition> findAll() {
        Map<String, IssuerSdkProperties.CredentialConfig> credentialConfigurations = properties.getCredentialConfigurations();
        if (credentialConfigurations == null) {
            return List.of();
        }

        return credentialConfigurations.entrySet().stream()
                .map(entry -> toDefinition(entry.getKey(), entry.getValue()))
                .collect(Collectors.toList());
    }

    private CredentialConfigurationDefinition toDefinition(String configId, IssuerSdkProperties.CredentialConfig config) {
        return new CredentialConfigurationDefinition(configId, config.getFormat(), config.getIdentifiers(), true);
    }
}
