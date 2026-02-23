package com.example.did.oid4vc.issuer.db.repository;

import com.example.did.oid4vc.issuer.db.entity.Oid4vcUserClaimsEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface Oid4vcUserClaimsRepository extends JpaRepository<Oid4vcUserClaimsEntity, Long> {
    Optional<Oid4vcUserClaimsEntity> findByUserIdAndCredentialType(String userId, String credentialType);
}
