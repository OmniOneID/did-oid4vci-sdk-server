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

package com.example.did.oid4vc.issuer.config;

import com.example.did.oid4vc.issuer.db.entity.Oid4vcCredentialConfigEntity;
import com.example.did.oid4vc.issuer.db.repository.Oid4vcCredentialConfigRepository;
import org.omnione.did.oid4vc.oid4vci.spi.CredentialConfigurationSource;
import org.omnione.did.oid4vc.oid4vci.spi.model.CredentialConfigurationDefinition;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Component("dbCredentialConfigurationSource")
@ConditionalOnBean(Oid4vcCredentialConfigRepository.class)
public class DbCredentialConfigurationSource implements CredentialConfigurationSource {

    private final Oid4vcCredentialConfigRepository repository;

    public DbCredentialConfigurationSource(Oid4vcCredentialConfigRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<CredentialConfigurationDefinition> findByConfigId(String configId) {
        return toDefinition(repository.findAllByConfigIdAndEnabledTrue(configId));
    }

    @Override
    public Optional<CredentialConfigurationDefinition> findByIdentifier(String identifier) {
        return toDefinition(repository.findAllByCredentialIdentifierAndEnabledTrue(identifier));
    }

    @Override
    public List<CredentialConfigurationDefinition> findAll() {
        var grouped = repository.findAllByEnabledTrue().stream()
                .collect(Collectors.groupingBy(
                        Oid4vcCredentialConfigEntity::getConfigId,
                        java.util.LinkedHashMap::new,
                        Collectors.toList()));

        return grouped.values().stream()
                .map(this::mapDefinition)
                .toList();
    }

    private Optional<CredentialConfigurationDefinition> toDefinition(List<Oid4vcCredentialConfigEntity> entities) {
        if (entities == null || entities.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(mapDefinition(entities));
    }

    private CredentialConfigurationDefinition mapDefinition(List<Oid4vcCredentialConfigEntity> entities) {
        Oid4vcCredentialConfigEntity first = entities.get(0);
        LinkedHashSet<String> identifiers = new LinkedHashSet<>();
        for (Oid4vcCredentialConfigEntity entity : entities) {
            identifiers.add(entity.getCredentialIdentifier());
        }
        return new CredentialConfigurationDefinition(first.getConfigId(), first.getFormat(), identifiers, first.isEnabled());
    }
}
