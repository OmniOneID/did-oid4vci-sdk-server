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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.omnione.did.oid4vc.oid4vci.property.IssuerProperties;
import org.omnione.did.oid4vc.oid4vci.spi.CredentialConfigurationSource;
import org.omnione.did.oid4vc.oid4vci.spi.model.CredentialConfigurationDefinition;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StatusListBootstrapTest {

    @Mock
    private Oid4vcStatusListRepository repository;

    @Mock
    private CredentialConfigurationSource configurationSource;

    private StatusListBootstrap bootstrap;

    @BeforeEach
    void setUp() {
        IssuerProperties issuerProperties = new IssuerProperties();
        issuerProperties.setBaseUrl("https://issuer.example/");
        bootstrap = new StatusListBootstrap(repository, configurationSource, issuerProperties);
        ReflectionTestUtils.setField(bootstrap, "enabled", true);
        ReflectionTestUtils.setField(bootstrap, "signingKeyId", "status-list");
        ReflectionTestUtils.setField(bootstrap, "bits", 2);
        ReflectionTestUtils.setField(bootstrap, "capacity", 100_000L);
        ReflectionTestUtils.setField(bootstrap, "ttlSeconds", 300L);
    }

    @Test
    void createsOneInitialListForEachTrackedFormat() throws Exception {
        when(configurationSource.findAll()).thenReturn(List.of(
                definition("sd-did", "dc+sd-jwt-did"),
                definition("sd-cert", "dc+sd-jwt-cert"),
                definition("mdoc", "mso-mdoc"),
                definition("mdoc-did", "mso-mdoc-did"),
                definition("other", "open-did-vc")));
        when(repository.findAllByFormatAndEnabledTrueOrderByIdAsc(any())).thenReturn(List.of());
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> {
            Oid4vcStatusListEntity entity = invocation.getArgument(0);
            entity.setId((long) entity.getFormat().hashCode() & 0x7fffffffL);
            return entity;
        });

        bootstrap.run(new DefaultApplicationArguments());

        verify(repository, times(4)).saveAndFlush(any());
        verify(repository, times(4)).save(any());
    }

    @Test
    void keepsExistingActiveList() throws Exception {
        when(configurationSource.findAll()).thenReturn(List.of(definition("sd", "dc+sd-jwt-did")));
        when(repository.findAllByFormatAndEnabledTrueOrderByIdAsc("dc+sd-jwt-did"))
                .thenReturn(List.of(new Oid4vcStatusListEntity()));

        bootstrap.run(new DefaultApplicationArguments());

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void buildsPublicUriFromGeneratedId() throws Exception {
        when(configurationSource.findAll()).thenReturn(List.of(definition("sd", "dc+sd-jwt-did")));
        when(repository.findAllByFormatAndEnabledTrueOrderByIdAsc("dc+sd-jwt-did"))
                .thenReturn(List.of());
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> {
            Oid4vcStatusListEntity entity = invocation.getArgument(0);
            entity.setId(42L);
            return entity;
        });

        bootstrap.run(new DefaultApplicationArguments());

        verify(repository).save(org.mockito.ArgumentMatchers.argThat(
                entity -> "https://issuer.example/status-lists/42".equals(entity.getListUri())));
    }

    private CredentialConfigurationDefinition definition(String configId, String format) {
        return new CredentialConfigurationDefinition(configId, format, Set.of(configId), true);
    }
}
