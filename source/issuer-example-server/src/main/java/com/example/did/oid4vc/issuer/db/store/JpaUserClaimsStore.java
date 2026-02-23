package com.example.did.oid4vc.issuer.db.store;

import com.example.did.oid4vc.issuer.db.entity.Oid4vcUserClaimsEntity;
import com.example.did.oid4vc.issuer.db.repository.Oid4vcUserClaimsRepository;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import lombok.RequiredArgsConstructor;
import org.omnione.did.oid4vc.oid4vci.service.UserClaimsStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Service("jpaUserClaimsStore")
@Primary
@RequiredArgsConstructor
@ConditionalOnProperty(name = "spring.datasource.url")
public class JpaUserClaimsStore implements UserClaimsStore {

    private final Oid4vcUserClaimsRepository repository;
    private final Gson gson = new Gson();

    @Override
    public void saveClaims(String userId, String credentialType, Map<String, Object> claims) {
        Oid4vcUserClaimsEntity entity = repository.findByUserIdAndCredentialType(userId, credentialType)
                .orElse(new Oid4vcUserClaimsEntity());
        
        entity.setUserId(userId);
        entity.setCredentialType(credentialType);
        entity.setClaims(gson.toJson(claims));
        
        repository.save(entity);
    }

    @Override
    public Map<String, Object> getClaims(String userId, String credentialType) {
        return repository.findByUserIdAndCredentialType(userId, credentialType)
                .map(entity -> (Map<String, Object>) gson.fromJson(entity.getClaims(), new TypeToken<Map<String, Object>>(){}.getType()))
                .orElse(null);
    }

    @Override
    public Map<String, Map<String, Object>> getAllEntries() {
        Map<String, Map<String, Object>> result = new HashMap<>();
        repository.findAll().forEach(entity -> {
            Map<String, Object> claims = gson.fromJson(entity.getClaims(), new TypeToken<Map<String, Object>>(){}.getType());
            result.put(entity.getUserId() + ":" + entity.getCredentialType(), claims);
        });
        return result;
    }
}
