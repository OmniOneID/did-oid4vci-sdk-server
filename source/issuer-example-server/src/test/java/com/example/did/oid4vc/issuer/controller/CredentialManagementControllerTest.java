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

package com.example.did.oid4vc.issuer.controller;

import com.example.did.oid4vc.issuer.controller.dto.CredentialStatusChangeRequest;
import com.example.did.oid4vc.issuer.service.status.model.CredentialIssuanceView;
import com.example.did.oid4vc.issuer.service.status.CredentialManagementService;
import org.junit.jupiter.api.Test;
import org.omnione.did.oid4vc.oid4vci.error.GlobalExceptionHandler;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIErrorCode;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIException;
import org.omnione.did.oid4vc.oid4vci.status.model.CredentialStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

class CredentialManagementControllerTest {

    @Test
    void delegatesStatusChangeWithAuthenticatedOperatorName() throws Exception {
        CredentialManagementService service = mock(CredentialManagementService.class);
        CredentialIssuanceView expected = mock(CredentialIssuanceView.class);
        when(service.changeStatus(
                "issuance-1", CredentialStatus.INVALID, "revoked", "operator-1"))
                .thenReturn(expected);
        CredentialManagementController controller = new CredentialManagementController(service);

        CredentialIssuanceView response = controller.changeStatus(
                "issuance-1",
                new CredentialStatusChangeRequest(CredentialStatus.INVALID, "revoked"),
                new UsernamePasswordAuthenticationToken("operator-1", "password", List.of()));

        assertThat(response).isSameAs(expected);
        verify(service).changeStatus(
                "issuance-1", CredentialStatus.INVALID, "revoked", "operator-1");
    }

    @Test
    void usesCommonErrorResponseForMissingCredential() throws Exception {
        CredentialManagementService service = mock(CredentialManagementService.class);
        when(service.findByIssuanceId("missing")).thenThrow(new OID4VCIException(
                OID4VCIErrorCode.ERR_CODE_STATUS_LIST_CREDENTIAL_NOT_FOUND,
                "issuanceId=missing"));
        MockMvc mvc = standaloneSetup(new CredentialManagementController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        mvc.perform(get("/admin/credentials/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value(
                        OID4VCIErrorCode.ERR_CODE_STATUS_LIST_CREDENTIAL_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(
                        "Credential issuance not found (issuanceId=missing)"));
    }
}
