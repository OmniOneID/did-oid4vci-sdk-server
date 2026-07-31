package com.example.did.oid4vc.issuer.service.status;

import com.example.did.oid4vc.issuer.service.status.model.StatusListOperationResult;
import com.example.did.oid4vc.issuer.service.status.model.StatusListRotationCommand;
import com.example.did.oid4vc.issuer.db.entity.IssuanceState;
import com.example.did.oid4vc.issuer.db.entity.Oid4vcCredentialIssuanceEntity;
import com.example.did.oid4vc.issuer.db.entity.Oid4vcStatusListEntity;
import com.example.did.oid4vc.issuer.db.repository.Oid4vcCredentialIssuanceRepository;
import com.example.did.oid4vc.issuer.db.repository.Oid4vcCredentialStatusHistoryRepository;
import com.example.did.oid4vc.issuer.db.repository.Oid4vcStatusListRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.profiles.active=test",
        "spring.liquibase.enabled=true",
        "spring.liquibase.change-log=classpath:/db/changelog/master.xml",
        "spring.jpa.hibernate.ddl-auto=none"
})
@Import(JpaStatusListOperationsService.class)
class StatusListOperationsServiceTest {
    @SpringBootConfiguration
    @EnableAutoConfiguration
    @EntityScan("com.example.did.oid4vc.issuer.db.entity")
    @EnableJpaRepositories("com.example.did.oid4vc.issuer.db.repository")
    @EnableJpaAuditing
    static class TestApplication { }

    @Autowired StatusListOperationsService operations;
    @Autowired Oid4vcStatusListRepository lists;
    @Autowired Oid4vcCredentialIssuanceRepository issuances;
    @Autowired Oid4vcCredentialStatusHistoryRepository history;

    @BeforeEach
    void clean() {
        history.deleteAll();
        issuances.deleteAll();
        lists.deleteAll();
    }

    @Test
    void rotationStopsNewAllocationOnOldListButPreservesIt() throws Exception {
        Oid4vcStatusListEntity old = saveList("old-key", true, 3);
        StatusListOperationResult replacement = operations.rotateSigningKey(
                new StatusListRotationCommand("dc+sd-jwt",
                        "https://issuer.example/status-lists/new", "new-key", 2, 100, 300));

        assertThat(lists.findById(old.getId()).orElseThrow().isEnabled()).isFalse();
        assertThat(lists.findById(old.getId())).isPresent();
        assertThat(replacement.signingKeyId()).isEqualTo("new-key");
        assertThat(lists.findAllByFormatAndEnabledTrueOrderByIdAsc("dc+sd-jwt"))
                .extracting(Oid4vcStatusListEntity::getId).containsExactly(replacement.listId());
    }

    @Test
    void deactivatesUsedListOnlyAfterAllIssuedCredentialsExpire() {
        Oid4vcStatusListEntity expiredList = saveList("key-1", true, 1);
        saveIssuance(expiredList, LocalDateTime.now().minusMinutes(1));
        Oid4vcStatusListEntity emptyList = saveList("key-2", true, 0);

        assertThat(operations.deactivateExpiredLists(LocalDateTime.now()))
                .containsExactly(expiredList.getId());
        assertThat(lists.findById(expiredList.getId()).orElseThrow().isEnabled()).isFalse();
        assertThat(lists.findById(emptyList.getId()).orElseThrow().isEnabled()).isTrue();
    }

    private Oid4vcStatusListEntity saveList(String key, boolean enabled, long nextIndex) {
        Oid4vcStatusListEntity list = new Oid4vcStatusListEntity();
        list.setListUri("https://issuer.example/status-lists/" + key);
        list.setFormat("dc+sd-jwt");
        list.setSigningKeyId(key);
        list.setEnabled(enabled);
        list.setNextIndex(nextIndex);
        return lists.saveAndFlush(list);
    }

    private void saveIssuance(Oid4vcStatusListEntity list, LocalDateTime expiresAt) {
        Oid4vcCredentialIssuanceEntity issuance = new Oid4vcCredentialIssuanceEntity();
        issuance.setIssuanceId(UUID.randomUUID().toString());
        issuance.setUserId("user");
        issuance.setConfigId("config");
        issuance.setFormat(list.getFormat());
        issuance.setStatusList(list);
        issuance.setStatusListIndex(0);
        issuance.setIssuanceState(IssuanceState.ISSUED);
        issuance.setExpiresAt(expiresAt);
        issuances.saveAndFlush(issuance);
    }
}
