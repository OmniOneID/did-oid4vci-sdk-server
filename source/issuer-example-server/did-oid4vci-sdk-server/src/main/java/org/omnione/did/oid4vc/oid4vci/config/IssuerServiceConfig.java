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

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration for Issuer services.
 * Individual Oid4vcIssuer beans are now automatically registered by IssuerRegistryPostProcessor
 * based on @VcFormat annotations and application properties.
 */
@Configuration
@EnableConfigurationProperties(IssuerSdkProperties.class)
public class IssuerServiceConfig {
    // Manual bean definitions removed.
    // IssuerRegistryPostProcessor automatically handles registration of ProtocolIssuers.
}
