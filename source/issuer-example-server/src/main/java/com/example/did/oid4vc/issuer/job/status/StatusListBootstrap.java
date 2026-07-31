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

package com.example.did.oid4vc.issuer.job.status;

import com.example.did.oid4vc.issuer.db.entity.Oid4vcStatusListEntity;
import com.example.did.oid4vc.issuer.db.repository.Oid4vcStatusListRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.omnione.did.oid4vc.oid4vci.property.IssuerProperties;
import org.omnione.did.oid4vc.oid4vci.spi.CredentialConfigurationSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Component
@Profile("!local")
@RequiredArgsConstructor
public class StatusListBootstrap implements ApplicationRunner {

    private final Oid4vcStatusListRepository statusListRepository;
    private final CredentialConfigurationSource credentialConfigurationSource;
    private final IssuerProperties issuerProperties;

    @Value("${issuer.status-list.bootstrap.enabled:true}")
    private boolean enabled;

    @Value("${issuer.status-list.bootstrap.signing-key-id:assert}")
    private String signingKeyId;

    @Value("${issuer.status-list.bootstrap.bits:2}")
    private int bits;

    @Value("${issuer.status-list.bootstrap.capacity:100000}")
    private long capacity;

    @Value("${issuer.status-list.bootstrap.ttl-seconds:300}")
    private long ttlSeconds;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!enabled) {
            log.info("Status List bootstrap is disabled");
            return;
        }

        // Serializes an empty-database bootstrap across multiple application instances.
        statusListRepository.lockBootstrap();

        Set<String> formats = new LinkedHashSet<>();
        credentialConfigurationSource.findAll().stream()
                .filter(definition -> isStatusTrackedFormat(definition.format()))
                .forEach(definition -> formats.add(definition.format()));

        formats.forEach(this::createIfMissing);
    }

    private void createIfMissing(String format) {
        if (!statusListRepository.findAllByFormatAndEnabledTrueOrderByIdAsc(format).isEmpty()) {
            return;
        }

        Oid4vcStatusListEntity statusList = new Oid4vcStatusListEntity();
        // list_uri is non-null and the public URI needs the generated database ID.
        statusList.setListUri(normalizedBaseUrl() + "/status-lists/pending-" + UUID.randomUUID());
        statusList.setFormat(format);
        statusList.setSigningKeyId(signingKeyId);
        statusList.setBits(bits);
        statusList.setCapacity(capacity);
        statusList.setTtlSeconds(ttlSeconds);

        Oid4vcStatusListEntity saved = statusListRepository.saveAndFlush(statusList);
        saved.setListUri(normalizedBaseUrl() + "/status-lists/" + saved.getId());
        statusListRepository.save(saved);
        log.info("Created initial Status List: format={}, listId={}, uri={}, capacity={}",
                format, saved.getId(), saved.getListUri(), saved.getCapacity());
    }

    private boolean isStatusTrackedFormat(String format) {
        return format != null && (format.startsWith("dc+sd-jwt") || format.startsWith("mso-mdoc"));
    }

    private String normalizedBaseUrl() {
        String baseUrl = issuerProperties.getBaseUrl();
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalStateException("issuer.base-url is required for Status List bootstrap");
        }
        return baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }
}
