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

package com.example.did.oid4vc.issuer.service.status;

import com.example.did.oid4vc.issuer.service.status.model.CredentialIssuanceView;
import com.example.did.oid4vc.issuer.db.entity.Oid4vcCredentialIssuanceEntity;
import com.example.did.oid4vc.issuer.db.entity.Oid4vcStatusListEntity;
import com.example.did.oid4vc.issuer.db.repository.Oid4vcCredentialIssuanceRepository;
import com.example.did.oid4vc.issuer.db.repository.Oid4vcCredentialStatusHistoryRepository;
import com.example.did.oid4vc.issuer.db.repository.Oid4vcStatusListRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIErrorCode;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIException;
import org.omnione.did.oid4vc.oid4vci.status.model.CredentialStatus;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest(properties = {
        "spring.profiles.active=test",
        "spring.liquibase.enabled=true",
        "spring.liquibase.change-log=classpath:/db/changelog/master.xml",
        "spring.jpa.hibernate.ddl-auto=none"
})
@Import(JpaCredentialManagementService.class)
class CredentialManagementServiceTest {

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @EntityScan("com.example.did.oid4vc.issuer.db.entity")
    @EnableJpaRepositories("com.example.did.oid4vc.issuer.db.repository")
    @EnableJpaAuditing
    static class TestApplication {
    }

    @Autowired
    private CredentialManagementService service;

    @Autowired
    private Oid4vcStatusListRepository statusListRepository;

    @Autowired
    private Oid4vcCredentialIssuanceRepository issuanceRepository;

    @Autowired
    private Oid4vcCredentialStatusHistoryRepository historyRepository;

    private Oid4vcStatusListEntity statusList;
    private Oid4vcCredentialIssuanceEntity issuance;

    @BeforeEach
    void setUp() {
        statusList = new Oid4vcStatusListEntity();
        statusList.setListUri("https://issuer.example.com/status-lists/management-test");
        statusList.setFormat("dc+sd-jwt");
        statusList.setSigningKeyId("did:example:issuer#status");
        statusListRepository.saveAndFlush(statusList);

        issuance = new Oid4vcCredentialIssuanceEntity();
        issuance.setIssuanceId(UUID.randomUUID().toString());
        issuance.setUserId("user-1");
        issuance.setConfigId("test-config");
        issuance.setFormat(statusList.getFormat());
        issuance.setStatusList(statusList);
        issuance.setStatusListIndex(3L);
        issuanceRepository.saveAndFlush(issuance);
    }

    @Test
    void queriesCredentialByIssuanceIdAndUserId() throws Exception {
        CredentialIssuanceView single = service.findByIssuanceId(issuance.getIssuanceId());

        assertThat(single.userId()).isEqualTo("user-1");
        assertThat(single.statusListUri()).isEqualTo(statusList.getListUri());
        assertThat(service.findAllByUserId("user-1"))
                .extracting(CredentialIssuanceView::issuanceId)
                .containsExactly(issuance.getIssuanceId());
    }

    @Test
    void changesStatusAndWritesAuditHistoryAndInvalidationVersion() throws Exception {
        CredentialIssuanceView changed = service.changeStatus(
                issuance.getIssuanceId(),
                CredentialStatus.SUSPENDED,
                "administrative review",
                "operator-1");

        assertThat(changed.credentialStatus()).isEqualTo(CredentialStatus.SUSPENDED);
        assertThat(changed.statusChangedAt()).isNotNull();
        assertThat(service.findStatusHistory(issuance.getIssuanceId()))
                .singleElement()
                .satisfies(history -> {
                    assertThat(history.previousStatus()).isEqualTo(CredentialStatus.VALID);
                    assertThat(history.newStatus()).isEqualTo(CredentialStatus.SUSPENDED);
                    assertThat(history.reason()).isEqualTo("administrative review");
                    assertThat(history.changedBy()).isEqualTo("operator-1");
                });
        assertThat(statusListRepository.findById(statusList.getId()).orElseThrow().getListVersion())
                .isEqualTo(1L);
    }

    @Test
    void allowsSuspendedCredentialToReturnToValid() throws Exception {
        service.changeStatus(
                issuance.getIssuanceId(), CredentialStatus.SUSPENDED, "review", "operator-1");

        CredentialIssuanceView changed = service.changeStatus(
                issuance.getIssuanceId(), CredentialStatus.VALID, "review complete", "operator-1");

        assertThat(changed.credentialStatus()).isEqualTo(CredentialStatus.VALID);
        assertThat(service.findStatusHistory(issuance.getIssuanceId())).hasSize(2);
    }

    @Test
    void rejectsTransitionFromInvalidAndDoesNotWriteExtraHistory() throws Exception {
        service.changeStatus(
                issuance.getIssuanceId(), CredentialStatus.INVALID, "revoked", "operator-1");

        assertThatThrownBy(() -> service.changeStatus(
                issuance.getIssuanceId(), CredentialStatus.VALID, "restore", "operator-1"))
                .isInstanceOfSatisfying(OID4VCIException.class, exception -> {
                    assertThat(exception.getErrorCode()).isEqualTo(
                            OID4VCIErrorCode.ERR_CODE_STATUS_LIST_INVALID_TRANSITION.getCode());
                    assertThat(exception.getErrorReason()).contains("INVALID -> VALID");
                });
        assertThat(historyRepository.findAllByCredentialIssuanceIdOrderByChangedAtAsc(issuance.getId()))
                .hasSize(1);
    }

    @Test
    void treatsRepeatedStatusRequestAsIdempotent() throws Exception {
        service.changeStatus(
                issuance.getIssuanceId(), CredentialStatus.SUSPENDED, "review", "operator-1");

        service.changeStatus(
                issuance.getIssuanceId(), CredentialStatus.SUSPENDED, "retry", "operator-1");

        assertThat(historyRepository.findAllByCredentialIssuanceIdOrderByChangedAtAsc(issuance.getId()))
                .hasSize(1);
        assertThat(statusListRepository.findById(statusList.getId()).orElseThrow().getListVersion())
                .isEqualTo(1L);
    }

    @Test
    void requiresReasonAndReturnsNotFoundForUnknownCredential() {
        assertThatThrownBy(() -> service.changeStatus(
                issuance.getIssuanceId(), CredentialStatus.INVALID, " ", "operator-1"))
                .isInstanceOfSatisfying(OID4VCIException.class, exception -> {
                    assertThat(exception.getErrorCode()).isEqualTo(
                            OID4VCIErrorCode.ERR_CODE_GENERAL_INVALID_PARAMETER.getCode());
                    assertThat(exception.getErrorReason()).contains("reason");
                });
        assertThatThrownBy(() -> service.findByIssuanceId("unknown"))
                .isInstanceOfSatisfying(OID4VCIException.class, exception -> {
                    assertThat(exception.getErrorCode()).isEqualTo(
                            OID4VCIErrorCode.ERR_CODE_STATUS_LIST_CREDENTIAL_NOT_FOUND.getCode());
                    assertThat(exception.getHttpStatus()).isEqualTo(404);
                });
    }

    @Test
    void rejectsStatusThatDoesNotFitStatusListBits() {
        statusList.setBits(1);
        statusListRepository.saveAndFlush(statusList);

        assertThatThrownBy(() -> service.changeStatus(
                issuance.getIssuanceId(),
                CredentialStatus.SUSPENDED,
                "review",
                "operator-1"))
                .isInstanceOfSatisfying(OID4VCIException.class, exception -> {
                    assertThat(exception.getErrorCode()).isEqualTo(
                            OID4VCIErrorCode.ERR_CODE_STATUS_LIST_INVALID_CONFIGURATION.getCode());
                    assertThat(exception.getErrorReason()).contains("does not fit in 1 bits");
                });

        assertThat(historyRepository.findAllByCredentialIssuanceIdOrderByChangedAtAsc(
                issuance.getId())).isEmpty();
    }
}
