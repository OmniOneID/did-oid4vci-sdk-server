package org.omnione.did.oid4vc.oid4vci.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@ConditionalOnMissingBean(name = "jpaUserClaimsStore")
public class InMemoryUserClaimsStore implements UserClaimsStore {
    private final Map<String, Map<String, Object>> store = new ConcurrentHashMap<>();

    @Override
    public void saveClaims(String userId, String credentialType, Map<String, Object> claims) {
        store.put(userId + ":" + credentialType, claims);
    }

    @Override
    public Map<String, Object> getClaims(String userId, String credentialType) {
        return store.get(userId + ":" + credentialType);
    }

    @Override
    public Map<String, Map<String, Object>> getAllEntries() {
        return new HashMap<>(store);
    }
}
