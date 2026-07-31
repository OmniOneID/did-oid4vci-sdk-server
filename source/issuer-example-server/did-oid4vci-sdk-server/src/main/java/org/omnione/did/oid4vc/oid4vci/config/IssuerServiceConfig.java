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

import org.omnione.did.oid4vc.formatter.oid4vci.generator.VcGenerator;
import org.omnione.did.oid4vc.oid4vci.registry.AnnotationBasedGeneratorRegistry;
import org.omnione.did.oid4vc.oid4vci.registry.GeneratorRegistry;
import org.omnione.did.oid4vc.oid4vci.registry.StatusCredentialGeneratorRegistry;
import org.omnione.did.oid4vc.oid4vci.spi.CredentialConfigurationSource;
import org.omnione.did.oid4vc.oid4vci.spi.StatusCredentialGenerator;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.util.List;

/**
 * Configuration for Issuer services.
 * Generator beans are discovered through @VcFormat annotations and configuration
 * resolution is delegated to a pluggable CredentialConfigurationSource.
 */
@Configuration
@EnableConfigurationProperties({IssuerSdkProperties.class, IssuerSdkSourceProperties.class})
public class IssuerServiceConfig {

    @Bean
    @ConditionalOnMissingBean(Clock.class)
    public Clock issuerSdkClock() {
        return Clock.systemUTC();
    }

    @Bean("yamlCredentialConfigurationSource")
    public CredentialConfigurationSource yamlCredentialConfigurationSource(IssuerSdkProperties properties) {
        return new YamlCredentialConfigurationSource(properties);
    }

    @Bean
    public CredentialConfigurationSource credentialConfigurationSource(IssuerSdkSourceProperties sourceProperties,
                                                                      @Qualifier("yamlCredentialConfigurationSource")
                                                                      CredentialConfigurationSource yamlCredentialConfigurationSource,
                                                                      @Qualifier("dbCredentialConfigurationSource")
                                                                      ObjectProvider<CredentialConfigurationSource> dbCredentialConfigurationSourceProvider) {
        CredentialConfigurationSource dbCredentialConfigurationSource =
                dbCredentialConfigurationSourceProvider.getIfAvailable();

        return switch (sourceProperties.getType()) {
            case YAML -> yamlCredentialConfigurationSource;
            case DB -> {
                if (dbCredentialConfigurationSource == null) {
                    throw new IllegalStateException("DB config source is selected but no dbCredentialConfigurationSource bean is registered.");
                }
                yield dbCredentialConfigurationSource;
            }
            case COMPOSITE -> {
                if (dbCredentialConfigurationSource == null) {
                    throw new IllegalStateException("Composite config source requires a dbCredentialConfigurationSource bean.");
                }
                if (sourceProperties.getPriority() == IssuerSdkSourceProperties.Priority.YAML_FIRST) {
                    yield new CompositeCredentialConfigurationSource(yamlCredentialConfigurationSource, dbCredentialConfigurationSource);
                }
                yield new CompositeCredentialConfigurationSource(dbCredentialConfigurationSource, yamlCredentialConfigurationSource);
            }
        };
    }

    @Bean
    public GeneratorRegistry generatorRegistry(List<VcGenerator> generators) {
        return new AnnotationBasedGeneratorRegistry(generators);
    }

    @Bean
    public StatusCredentialGeneratorRegistry statusCredentialGeneratorRegistry(
            List<StatusCredentialGenerator> generators) {
        return new StatusCredentialGeneratorRegistry(generators);
    }
}
