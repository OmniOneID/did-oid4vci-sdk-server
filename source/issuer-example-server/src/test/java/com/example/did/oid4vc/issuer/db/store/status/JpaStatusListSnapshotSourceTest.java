/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package com.example.did.oid4vc.issuer.db.store.status;

import com.example.did.oid4vc.issuer.db.entity.Oid4vcCredentialIssuanceEntity;
import com.example.did.oid4vc.issuer.db.entity.Oid4vcStatusListEntity;
import com.example.did.oid4vc.issuer.db.repository.Oid4vcCredentialIssuanceRepository;
import com.example.did.oid4vc.issuer.db.repository.Oid4vcStatusListRepository;
import org.junit.jupiter.api.Test;
import org.omnione.did.oid4vc.oid4vci.status.model.CredentialStatus;
import org.omnione.did.oid4vc.oid4vci.status.model.StatusListSnapshot;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.profiles.active=test",
        "spring.liquibase.enabled=true",
        "spring.liquibase.change-log=classpath:/db/changelog/master.xml",
        "spring.jpa.hibernate.ddl-auto=none"
})
@Import(JpaStatusListSnapshotSource.class)
class JpaStatusListSnapshotSourceTest {

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @EntityScan("com.example.did.oid4vc.issuer.db.entity")
    @EnableJpaRepositories("com.example.did.oid4vc.issuer.db.repository")
    @EnableJpaAuditing
    static class TestApplication {
    }

    @Autowired
    private JpaStatusListSnapshotSource snapshotSource;

    @Autowired
    private Oid4vcStatusListRepository statusListRepository;

    @Autowired
    private Oid4vcCredentialIssuanceRepository issuanceRepository;

    @Test
    void mapsJpaEntitiesToPersistenceIndependentSnapshot() {
        Oid4vcStatusListEntity statusList = new Oid4vcStatusListEntity();
        statusList.setListUri("https://issuer.example.com/status-lists/1");
        statusList.setFormat("dc+sd-jwt");
        statusList.setBits(2);
        statusList.setCapacity(8);
        statusList.setTtlSeconds(300);
        statusList.setSigningKeyId("did:example:issuer#status");
        statusList.setListVersion(4);
        statusListRepository.saveAndFlush(statusList);
        saveIssuance(statusList, 0, CredentialStatus.INVALID);
        saveIssuance(statusList, 1, CredentialStatus.SUSPENDED);

        StatusListSnapshot snapshot = snapshotSource
                .findById(statusList.getId().toString()).orElseThrow();

        assertThat(snapshot.descriptor().id()).isEqualTo(statusList.getId().toString());
        assertThat(snapshot.descriptor().uri()).isEqualTo(statusList.getListUri());
        assertThat(snapshot.descriptor().format()).isEqualTo(statusList.getFormat());
        assertThat(snapshot.descriptor().signingKeyId()).isEqualTo(statusList.getSigningKeyId());
        assertThat(snapshot.descriptor().bits()).isEqualTo(2);
        assertThat(snapshot.descriptor().capacity()).isEqualTo(8);
        assertThat(snapshot.descriptor().ttlSeconds()).isEqualTo(300);
        assertThat(snapshot.descriptor().version()).isEqualTo(4);
        assertThat(snapshot.statuses()).containsExactly(
                java.util.Map.entry(0L, CredentialStatus.INVALID.getValue()),
                java.util.Map.entry(1L, CredentialStatus.SUSPENDED.getValue()));
    }

    @Test
    void returnsEmptyForInvalidOrMissingDatabaseIdentifier() {
        assertThat(snapshotSource.findById("not-a-number")).isEmpty();
        assertThat(snapshotSource.findById("999999")).isEmpty();
    }

    private void saveIssuance(
            Oid4vcStatusListEntity statusList,
            long index,
            CredentialStatus status) {
        Oid4vcCredentialIssuanceEntity issuance = new Oid4vcCredentialIssuanceEntity();
        issuance.setIssuanceId(UUID.randomUUID().toString());
        issuance.setUserId("user-" + index);
        issuance.setConfigId("test-config");
        issuance.setFormat(statusList.getFormat());
        issuance.setStatusList(statusList);
        issuance.setStatusListIndex(index);
        issuance.setCredentialStatus(status);
        issuanceRepository.saveAndFlush(issuance);
    }
}
