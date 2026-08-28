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

package com.example.did.oid4vc.issuer.db.repository;

import com.example.did.oid4vc.issuer.db.entity.IssuanceState;
import com.example.did.oid4vc.issuer.db.entity.Oid4vcCredentialIssuanceEntity;
import com.example.did.oid4vc.issuer.db.entity.Oid4vcCredentialStatusHistoryEntity;
import com.example.did.oid4vc.issuer.db.entity.Oid4vcStatusListEntity;
import org.junit.jupiter.api.Test;
import org.omnione.did.oid4vc.oid4vci.status.model.CredentialStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest(properties = {
        "spring.profiles.active=test",
        "spring.liquibase.enabled=true",
        "spring.liquibase.change-log=classpath:/db/changelog/master.xml",
        "spring.jpa.hibernate.ddl-auto=none"
})
class CredentialStatusRepositoryTest {

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @EntityScan("com.example.did.oid4vc.issuer.db.entity")
    @EnableJpaRepositories("com.example.did.oid4vc.issuer.db.repository")
    @EnableJpaAuditing
    static class TestApplication {
    }

    @Autowired
    private Oid4vcStatusListRepository statusListRepository;

    @Autowired
    private Oid4vcCredentialIssuanceRepository issuanceRepository;

    @Autowired
    private Oid4vcCredentialStatusHistoryRepository historyRepository;

    @Test
    void savesAndQueriesCredentialIssuanceAndStatusHistory() {
        Oid4vcStatusListEntity statusList = saveStatusList("mso_mdoc", "mdoc-1");
        Oid4vcCredentialIssuanceEntity issuance = saveIssuance(statusList, 7L, "user-1");

        Oid4vcCredentialStatusHistoryEntity history = new Oid4vcCredentialStatusHistoryEntity();
        history.setCredentialIssuance(issuance);
        history.setPreviousStatus(CredentialStatus.VALID);
        history.setNewStatus(CredentialStatus.SUSPENDED);
        history.setReason("administrative review");
        history.setChangedBy("admin-1");
        history.setChangedAt(LocalDateTime.now());
        historyRepository.saveAndFlush(history);

        assertThat(statusListRepository.findByListUri(statusList.getListUri())).isPresent();
        assertThat(issuanceRepository.findByIssuanceId(issuance.getIssuanceId()))
                .get()
                .extracting(Oid4vcCredentialIssuanceEntity::getCredentialStatus)
                .isEqualTo(CredentialStatus.VALID);
        assertThat(issuanceRepository.findAllByUserIdOrderByCreatedAtDesc("user-1"))
                .extracting(Oid4vcCredentialIssuanceEntity::getStatusListIndex)
                .containsExactly(7L);
        assertThat(historyRepository.findAllByCredentialIssuanceIdOrderByChangedAtAsc(issuance.getId()))
                .extracting(Oid4vcCredentialStatusHistoryEntity::getNewStatus)
                .containsExactly(CredentialStatus.SUSPENDED);
    }

    @Test
    void rejectsDuplicateStatusListIndex() {
        Oid4vcStatusListEntity statusList = saveStatusList("dc+sd-jwt", "sd-jwt-1");
        saveIssuance(statusList, 11L, "user-1");

        assertThatThrownBy(() -> saveIssuance(statusList, 11L, "user-2"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private Oid4vcStatusListEntity saveStatusList(String format, String suffix) {
        Oid4vcStatusListEntity entity = new Oid4vcStatusListEntity();
        entity.setListUri("https://issuer.example.com/status-lists/" + suffix);
        entity.setFormat(format);
        entity.setSigningKeyId("issuer-key-1");
        return statusListRepository.saveAndFlush(entity);
    }

    private Oid4vcCredentialIssuanceEntity saveIssuance(
            Oid4vcStatusListEntity statusList,
            long statusListIndex,
            String userId) {
        Oid4vcCredentialIssuanceEntity entity = new Oid4vcCredentialIssuanceEntity();
        entity.setIssuanceId(UUID.randomUUID().toString());
        entity.setUserId(userId);
        entity.setConfigId("test-config");
        entity.setFormat(statusList.getFormat());
        entity.setStatusList(statusList);
        entity.setStatusListIndex(statusListIndex);
        entity.setCredentialStatus(CredentialStatus.VALID);
        entity.setIssuanceState(IssuanceState.ALLOCATED);
        return issuanceRepository.saveAndFlush(entity);
    }
}
