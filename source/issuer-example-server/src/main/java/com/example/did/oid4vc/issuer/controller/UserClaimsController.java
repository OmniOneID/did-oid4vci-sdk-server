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

import org.omnione.did.oid4vc.oid4vci.service.UserClaimsStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Controller
@RequiredArgsConstructor
public class UserClaimsController {

    private final UserClaimsStore userClaimsStore;

    @GetMapping("/claims-page")
    public String claimsPage() {
        return "claims-editor";
    }

    @PostMapping("/api/claims/save")
    @ResponseBody
    public String saveClaims(@RequestBody ClaimsRequest request) {
        userClaimsStore.saveClaims(request.getUserId(), request.getCredentialType(), request.getClaims());
        return "Claims saved successfully for user: " + request.getUserId();
    }

    @GetMapping("/api/claims/list")
    @ResponseBody
    public java.util.Map<String, java.util.Map<String, Object>> listAllClaims() {
        return userClaimsStore.getAllEntries();
    }

    @GetMapping("/api/claims/get")
    @ResponseBody
    public java.util.Map<String, Object> getClaims(@RequestParam String userId, @RequestParam String credentialType) {
        return userClaimsStore.getClaims(userId, credentialType);
    }

    @lombok.Data
    public static class ClaimsRequest {
        private String userId;
        private String credentialType;
        private Map<String, Object> claims;
    }
}
