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

package org.omnione.did.oid4vc.oid4vci.dto.metadata;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

import java.util.List;
import java.util.Map;

@Getter
@Setter
@JsonInclude(JsonInclude.Include.NON_NULL)
public class IssuerMetadataResponse {

    @JsonProperty("credential_issuer")
    private String credentialIssuer;

    @JsonProperty("authorization_servers")
    private List<String> authorizationServers;

    @JsonProperty("credential_offer_endpoint")
    private String credentialOfferEndpoint;

    @JsonProperty("credential_endpoint")
    private String credentialEndpoint;

    @JsonProperty("nonce_endpoint")
    private String nonceEndpoint;

    @JsonProperty("credential_revocation_endpoint")
    private String credentialRevocationEndpoint;

    @JsonProperty("deferred_credential_endpoint")
    private String deferredCredentialEndpoint;

    @JsonProperty("notification_endpoint")
    private String notificationEndpoint;

    @JsonProperty("credential_request_encryption")
    private CredentialRequestEncryption credentialRequestEncryption;

    @JsonProperty("credential_response_encryption")
    private CredentialResponseEncryption credentialResponseEncryption;

    @JsonProperty("display")
    private List<IssuerDisplay> display;

    @JsonProperty("grants_supported")
    private Map<String, Object> grantsSupported;

    @JsonProperty("batch_credential_issuance")
    private BatchCredentialIssuance batchCredentialIssuance;

    @JsonProperty("credential_configurations_supported")
    private Map<String, Object> credentialConfigurationsSupported;

    /**
     * credential_request_encryption sub object
     */
    @Getter
    @Setter
    public static class CredentialRequestEncryption {
        @JsonProperty("enc_values_supported")
        private List<String> encValuesSupported;

        @JsonProperty("encryption_required")
        private boolean encryptionRequired;

        @JsonProperty("jwks")
        private Map<String, Object> jwks;
    }

    /**
     * credential_response_encryption sub object
     */
    @Getter
    @Setter
    public static class CredentialResponseEncryption {
        @JsonProperty("encryption_required")
        private boolean encryptionRequired;

        @JsonProperty("alg_values_supported")
        private List<String> algValuesSupported;

        @JsonProperty("enc_values_supported")
        private List<String> encValuesSupported;
    }

    /**
     * display sub object
     */
    @Getter
    @Setter
    public static class IssuerDisplay {
        @JsonProperty("locale")
        private String locale;

        @JsonProperty("name")
        private String name;

        @JsonProperty("logo")
        private Logo logo;
    }

    /**
     * display.logo sub object
     */
    @Getter
    @Setter
    public static class Logo {
        @JsonProperty("uri")
        private String uri;

        @JsonProperty("alt_text")
        private String altText;
    }

    /**
     * batch_credential_issuance sub object
     */
    @Getter
    @Setter
    public static class BatchCredentialIssuance {
        @JsonProperty("batch_size")
        private Integer batchSize;
    }
}
