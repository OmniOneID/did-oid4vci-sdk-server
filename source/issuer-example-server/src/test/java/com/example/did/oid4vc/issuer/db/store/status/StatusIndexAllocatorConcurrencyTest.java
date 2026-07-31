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

package com.example.did.oid4vc.issuer.db.store.status;

import com.example.did.oid4vc.issuer.service.status.StatusIndexAllocator;
import com.example.did.oid4vc.issuer.db.entity.IssuanceState;
import com.example.did.oid4vc.issuer.db.entity.Oid4vcCredentialIssuanceEntity;
import com.example.did.oid4vc.issuer.db.entity.Oid4vcStatusListEntity;
import com.example.did.oid4vc.issuer.db.repository.Oid4vcCredentialIssuanceRepository;
import com.example.did.oid4vc.issuer.db.repository.Oid4vcCredentialStatusHistoryRepository;
import com.example.did.oid4vc.issuer.db.repository.Oid4vcStatusListRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.omnione.did.oid4vc.oid4vci.spi.CredentialStatusAllocation;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIErrorCode;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest(properties = {
                "spring.profiles.active=test",
                "spring.datasource.url=jdbc:h2:mem:status-allocation;DB_CLOSE_DELAY=-1",
                "spring.datasource.username=sa",
                "spring.datasource.password=",
                "spring.liquibase.enabled=true",
                "spring.liquibase.change-log=classpath:/db/changelog/master.xml",
                "spring.jpa.hibernate.ddl-auto=none"
        })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class StatusIndexAllocatorConcurrencyTest {

    private static final String FORMAT = "dc+sd-jwt";

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @EntityScan("com.example.did.oid4vc.issuer.db.entity")
    @EnableJpaRepositories("com.example.did.oid4vc.issuer.db.repository")
    @EnableJpaAuditing
    @Import(JpaStatusIndexAllocator.class)
    static class TestApplication {
    }

    @Autowired
    private StatusIndexAllocator allocator;

    @Autowired
    private Oid4vcStatusListRepository statusListRepository;

    @Autowired
    private Oid4vcCredentialIssuanceRepository issuanceRepository;

    @Autowired
    private Oid4vcCredentialStatusHistoryRepository historyRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private ExecutorService executor;

    @BeforeEach
    void setUp() {
        historyRepository.deleteAll();
        issuanceRepository.deleteAll();
        statusListRepository.deleteAll();
        executor = Executors.newFixedThreadPool(12);
    }

    @AfterEach
    void tearDown() {
        executor.shutdownNow();
    }

    @Test
    void allocatesUniqueIndexesForConcurrentRequests() throws Exception {
        Oid4vcStatusListEntity statusList = saveStatusList(FORMAT, 100L);
        int requestCount = 40;
        CountDownLatch ready = new CountDownLatch(requestCount);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<CredentialStatusAllocation>> futures = new ArrayList<>();

        for (int i = 0; i < requestCount; i++) {
            String userId = "user-" + i;
            Callable<CredentialStatusAllocation> task = () -> {
                ready.countDown();
                start.await();
                return allocator.allocate(userId, "test-config", FORMAT, LocalDateTime.now().plusYears(1));
            };
            futures.add(executor.submit(task));
        }

        while (ready.getCount() > 28) {
            Thread.onSpinWait();
        }
        start.countDown();

        List<Long> indexes = new ArrayList<>();
        for (Future<CredentialStatusAllocation> future : futures) {
            indexes.add(future.get().index());
        }

        assertThat(indexes).hasSize(requestCount);
        assertThat(new HashSet<>(indexes)).hasSize(requestCount);
        assertThat(indexes).containsExactlyInAnyOrderElementsOf(
                java.util.stream.LongStream.range(0, requestCount).boxed().toList());
        assertThat(issuanceRepository.count()).isEqualTo(requestCount);
        assertThat(statusListRepository.findById(statusList.getId()).orElseThrow().getNextIndex())
                .isEqualTo(requestCount);
    }

    @Test
    void twoAllocatorInstancesShareTheDatabaseLock() throws Exception {
        saveStatusList(FORMAT, 30L);
        StatusIndexAllocator instanceOne = new JpaStatusIndexAllocator(statusListRepository, issuanceRepository);
        StatusIndexAllocator instanceTwo = new JpaStatusIndexAllocator(statusListRepository, issuanceRepository);
        List<Future<CredentialStatusAllocation>> futures = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            StatusIndexAllocator selected = i % 2 == 0 ? instanceOne : instanceTwo;
            int request = i;
            futures.add(executor.submit(() -> new TransactionTemplate(transactionManager).execute(status -> {
                try {
                    return selected.allocate(
                            "multi-instance-" + request, "config", FORMAT, null);
                } catch (OID4VCIException exception) {
                    throw new IllegalStateException(exception);
                }
            })));
        }
        List<Long> indexes = new ArrayList<>();
        for (Future<CredentialStatusAllocation> future : futures) {
            indexes.add(future.get().index());
        }
        assertThat(new HashSet<>(indexes)).hasSize(20);
    }

    @Test
    void returnsClearErrorWhenNoListHasCapacity() throws Exception {
        saveStatusList(FORMAT, 1L);
        allocator.allocate("user-1", "test-config", FORMAT, null);

        assertThatThrownBy(() -> allocator.allocate("user-2", "test-config", FORMAT, null))
                .isInstanceOfSatisfying(OID4VCIException.class, exception -> {
                    assertThat(exception.getErrorCode()).isEqualTo(
                            OID4VCIErrorCode.ERR_CODE_STATUS_LIST_UNAVAILABLE.getCode());
                    assertThat(exception.getErrorReason()).contains(FORMAT);
                });
    }

    @Test
    void doesNotReuseIndexFromFailedIssuance() throws Exception {
        saveStatusList(FORMAT, 10L);
        CredentialStatusAllocation first = allocator.allocate(
                "user-1", "test-config", FORMAT, null);
        Oid4vcCredentialIssuanceEntity failed = issuanceRepository
                .findByIssuanceId(first.issuanceId())
                .orElseThrow();
        failed.setIssuanceState(IssuanceState.FAILED);
        issuanceRepository.saveAndFlush(failed);

        CredentialStatusAllocation second = allocator.allocate(
                "user-2", "test-config", FORMAT, null);

        assertThat(first.index()).isZero();
        assertThat(second.index()).isEqualTo(1L);
    }

    @Test
    void returnsClearErrorWhenNoActiveListExists() {
        assertThatThrownBy(() -> allocator.allocate("user-1", "test-config", "mso-mdoc", null))
                .isInstanceOfSatisfying(OID4VCIException.class, exception -> {
                    assertThat(exception.getErrorCode()).isEqualTo(
                            OID4VCIErrorCode.ERR_CODE_STATUS_LIST_UNAVAILABLE.getCode());
                    assertThat(exception.getErrorReason()).contains("mso-mdoc");
                });
    }

    private Oid4vcStatusListEntity saveStatusList(String format, long capacity) {
        Oid4vcStatusListEntity entity = new Oid4vcStatusListEntity();
        entity.setListUri("https://issuer.example.com/status-lists/" + format.replace('+', '-'));
        entity.setFormat(format);
        entity.setCapacity(capacity);
        entity.setSigningKeyId("issuer-key-1");
        return statusListRepository.saveAndFlush(entity);
    }
}
