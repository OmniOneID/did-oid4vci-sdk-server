package com.example.did.oid4vc.issuer.db.store.status;

import com.example.did.oid4vc.issuer.service.status.JpaCredentialManagementService;
import com.example.did.oid4vc.issuer.service.status.CredentialManagementService;
import com.example.did.oid4vc.issuer.db.entity.IssuanceState;
import com.example.did.oid4vc.issuer.db.entity.Oid4vcCredentialIssuanceEntity;
import com.example.did.oid4vc.issuer.db.entity.Oid4vcStatusListEntity;
import com.example.did.oid4vc.issuer.db.repository.Oid4vcCredentialIssuanceRepository;
import com.example.did.oid4vc.issuer.db.repository.Oid4vcCredentialStatusHistoryRepository;
import com.example.did.oid4vc.issuer.db.repository.Oid4vcStatusListRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.omnione.did.oid4vc.oid4vci.spi.CredentialStatusAllocation;
import org.omnione.did.oid4vc.oid4vci.status.model.CredentialStatus;
import org.omnione.did.oid4vc.oid4vci.status.codec.EncodedStatusList;
import org.omnione.did.oid4vc.oid4vci.status.codec.StatusListEncoder;
import org.omnione.did.oid4vc.oid4vci.status.codec.TokenStatusListEncoder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Map;
import java.util.zip.InflaterInputStream;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.profiles.active=test",
        "spring.datasource.url=jdbc:h2:mem:jpa-credential-status;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.liquibase.enabled=true",
        "spring.liquibase.change-log=classpath:/db/changelog/master.xml",
        "spring.jpa.hibernate.ddl-auto=none"
})
@Import({JpaStatusIndexAllocator.class, JpaCredentialStatusLifecycle.class,
        JpaCredentialManagementService.class, TokenStatusListEncoder.class})
class JpaCredentialStatusLifecycleIntegrationTest {

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @EntityScan("com.example.did.oid4vc.issuer.db.entity")
    @EnableJpaRepositories("com.example.did.oid4vc.issuer.db.repository")
    @EnableJpaAuditing
    static class TestApplication {
    }

    @Autowired JpaCredentialStatusLifecycle lifecycle;
    @Autowired CredentialManagementService managementService;
    @Autowired StatusListEncoder encoder;
    @Autowired Oid4vcStatusListRepository statusListRepository;
    @Autowired Oid4vcCredentialIssuanceRepository issuanceRepository;
    @Autowired Oid4vcCredentialStatusHistoryRepository historyRepository;

    @BeforeEach
    void setUp() {
        historyRepository.deleteAll();
        issuanceRepository.deleteAll();
        statusListRepository.deleteAll();

        Oid4vcStatusListEntity list = new Oid4vcStatusListEntity();
        list.setListUri("https://issuer.example.com/status-lists/sd-jwt-1");
        list.setFormat("dc+sd-jwt");
        list.setCapacity(16);
        list.setSigningKeyId("issuer-key-1");
        statusListRepository.saveAndFlush(list);
    }

    @Test
    void allocationIssuanceStatusChangeAndEncodedVerificationWorkTogether() throws Exception {
        CredentialStatusAllocation allocation = lifecycle
                .allocate("alice", "pid-sd-jwt", "dc+sd-jwt").orElseThrow();
        String credential = "header.payload.signature~disclosure~";

        lifecycle.markIssued(allocation.issuanceId(), credential);
        Oid4vcCredentialIssuanceEntity issued = issuanceRepository
                .findByIssuanceId(allocation.issuanceId()).orElseThrow();
        assertThat(issued.getIssuanceState()).isEqualTo(IssuanceState.ISSUED);
        assertThat(issued.getTokenHash()).isEqualTo(hexSha256(credential));

        managementService.changeStatus(allocation.issuanceId(), CredentialStatus.INVALID,
                "revoked by issuer", "admin");
        EncodedStatusList encoded = encoder.encode(2, 16,
                Map.of(allocation.index(), CredentialStatus.INVALID.getValue()));
        byte[] bytes = new InflaterInputStream(new ByteArrayInputStream(
                Base64.getUrlDecoder().decode(encoded.encodedList()))).readAllBytes();

        int shift = (int) ((allocation.index() * 2) % 8);
        assertThat((bytes[(int) (allocation.index() * 2 / 8)] >> shift) & 0b11).isEqualTo(1);
        assertThat(historyRepository.count()).isEqualTo(1);
    }

    @Test
    void mdocAllocationCanBeMarkedIssued() throws Exception {
        Oid4vcStatusListEntity list = new Oid4vcStatusListEntity();
        list.setListUri("https://issuer.example.com/status-lists/mdoc-1");
        list.setFormat("mso-mdoc");
        list.setCapacity(16);
        list.setSigningKeyId("issuer-key-1");
        statusListRepository.saveAndFlush(list);

        CredentialStatusAllocation allocation = lifecycle
                .allocate("alice", "pid-mdoc", "mso-mdoc").orElseThrow();
        lifecycle.markIssued(allocation.issuanceId(), "base64url-mdoc");

        assertThat(issuanceRepository.findByIssuanceId(allocation.issuanceId())
                .orElseThrow().getIssuanceState()).isEqualTo(IssuanceState.ISSUED);
        assertThat(allocation.uri()).isEqualTo(list.getListUri());
    }

    @Test
    void mdocDidAllocationCanBeMarkedIssued() throws Exception {
        Oid4vcStatusListEntity list = new Oid4vcStatusListEntity();
        list.setListUri("https://issuer.example.com/status-lists/mdoc-did-1");
        list.setFormat("mso-mdoc-did");
        list.setCapacity(16);
        list.setSigningKeyId("issuer-key-1");
        statusListRepository.saveAndFlush(list);

        CredentialStatusAllocation allocation = lifecycle
                .allocate("alice", "pid-mdoc-did", "mso-mdoc-did").orElseThrow();
        lifecycle.markIssued(allocation.issuanceId(), "base64url-mdoc-did");

        assertThat(issuanceRepository.findByIssuanceId(allocation.issuanceId())
                .orElseThrow().getIssuanceState()).isEqualTo(IssuanceState.ISSUED);
        assertThat(allocation.uri()).isEqualTo(list.getListUri());
    }

    @Test
    void unsupportedFormatDoesNotAllocateAnIssuance() throws Exception {
        assertThat(lifecycle.allocate("alice", "legacy-jwt", "jwt_vc_json")).isEmpty();
        assertThat(issuanceRepository.count()).isZero();
    }

    @Test
    void failedAttemptIsRecordedAndRetryUsesANewIndex() throws Exception {
        CredentialStatusAllocation failedAllocation = lifecycle
                .allocate("alice", "pid-sd-jwt", "dc+sd-jwt").orElseThrow();

        lifecycle.markFailed(failedAllocation.issuanceId(),
                "ISSUE_GENERATE_FAILED", "wallet signing failed");
        lifecycle.markFailed(failedAllocation.issuanceId(),
                "IGNORED_RETRY", "idempotent repeated failure notification");

        Oid4vcCredentialIssuanceEntity failed = issuanceRepository
                .findByIssuanceId(failedAllocation.issuanceId()).orElseThrow();
        assertThat(failed.getIssuanceState()).isEqualTo(IssuanceState.FAILED);
        assertThat(failed.getFailedAt()).isNotNull();
        assertThat(failed.getFailureCode()).isEqualTo("ISSUE_GENERATE_FAILED");
        assertThat(failed.getFailureMessage()).isEqualTo("wallet signing failed");
        assertThat(failed.getTokenHash()).isNull();

        CredentialStatusAllocation retry = lifecycle
                .allocate("alice", "pid-sd-jwt", "dc+sd-jwt").orElseThrow();
        assertThat(retry.index()).isEqualTo(failedAllocation.index() + 1);
        assertThat(retry.issuanceId()).isNotEqualTo(failedAllocation.issuanceId());
    }

    private String hexSha256(String value) throws Exception {
        return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8)));
    }
}
