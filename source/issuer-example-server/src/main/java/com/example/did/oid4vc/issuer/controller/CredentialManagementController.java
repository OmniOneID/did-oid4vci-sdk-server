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
import com.example.did.oid4vc.issuer.service.status.CredentialManagementService;
import com.example.did.oid4vc.issuer.service.status.model.CredentialIssuanceView;
import com.example.did.oid4vc.issuer.service.status.model.CredentialStatusHistoryView;
import lombok.RequiredArgsConstructor;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.context.annotation.Profile;

import java.util.List;

@RestController
@Profile("!local")
@RequestMapping("/admin/credentials")
@RequiredArgsConstructor
public class CredentialManagementController {

    private final CredentialManagementService credentialManagementService;

    @GetMapping("/{issuanceId}")
    public CredentialIssuanceView getCredential(@PathVariable String issuanceId)
            throws OID4VCIException {
        return credentialManagementService.findByIssuanceId(issuanceId);
    }

    @GetMapping
    public List<CredentialIssuanceView> getCredentialsByUser(@RequestParam String userId)
            throws OID4VCIException {
        return credentialManagementService.findAllByUserId(userId);
    }

    @GetMapping("/{issuanceId}/status-history")
    public List<CredentialStatusHistoryView> getStatusHistory(@PathVariable String issuanceId)
            throws OID4VCIException {
        return credentialManagementService.findStatusHistory(issuanceId);
    }

    @PutMapping("/{issuanceId}/status")
    public CredentialIssuanceView changeStatus(
            @PathVariable String issuanceId,
            @RequestBody CredentialStatusChangeRequest request,
            Authentication authentication) throws OID4VCIException {
        return credentialManagementService.changeStatus(
                issuanceId,
                request.status(),
                request.reason(),
                authentication.getName());
    }
}
