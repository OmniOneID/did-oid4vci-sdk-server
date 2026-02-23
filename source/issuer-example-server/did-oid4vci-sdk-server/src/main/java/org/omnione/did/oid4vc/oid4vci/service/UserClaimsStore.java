package org.omnione.did.oid4vc.oid4vci.service;

import java.util.Map;

public interface UserClaimsStore {
    void saveClaims(String userId, String credentialType, Map<String, Object> claims);
    Map<String, Object> getClaims(String userId, String credentialType);
    Map<String, Map<String, Object>> getAllEntries();
}
