/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package com.example.did.oid4vc.issuer;

import com.example.did.oid4vc.issuer.db.store.status.JpaStatusListSnapshotSource;
import org.junit.jupiter.api.Test;
import org.omnione.did.oid4vc.oid4vci.status.api.StatusListController;
import org.omnione.did.oid4vc.oid4vci.status.codec.StatusListEncoder;
import org.omnione.did.oid4vc.oid4vci.status.service.StatusListTokenService;
import org.omnione.did.oid4vc.oid4vci.status.signing.CompactStatusListJwtSigner;
import org.omnione.did.oid4vc.oid4vci.status.spi.StatusListJwtSigner;
import org.omnione.did.oid4vc.oid4vci.status.spi.StatusListSnapshotSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.profiles.active=test",
        "spring.liquibase.enabled=true",
        "spring.liquibase.change-log=classpath:/db/changelog/master.xml",
        "spring.jpa.hibernate.ddl-auto=none",
        "issuer.status-list.bootstrap.enabled=false",
        "spring.task.scheduling.enabled=false",
        "issuer.base-url=http://localhost:18082",
        "clients.auth-server.url=localhost:18080",
        "oid4vc.auth.clients.issuer-server.url=http://localhost:18081",
        "oid4vc.auth.clients.android.client-id=test-android",
        "oid4vc.auth.clients.android.redirect-uris[0]=test-android://callback",
        "oid4vc.auth.clients.ios.client-id=test-ios",
        "oid4vc.auth.clients.ios.redirect-uris[0]=test-ios://callback"
})
class StatusListSdkServerWiringTest {

    @MockBean
    private ClientRegistrationRepository clientRegistrationRepository;

    @Autowired
    private StatusListController controller;

    @Autowired
    private StatusListTokenService tokenService;

    @Autowired
    private StatusListEncoder encoder;

    @Autowired
    private StatusListJwtSigner signer;

    @Autowired
    private StatusListSnapshotSource snapshotSource;

    @Test
    void assemblesSdkStatusListComponentsWithServerPersistenceAdapter() {
        assertThat(controller).isNotNull();
        assertThat(tokenService).isNotNull();
        assertThat(encoder).isNotNull();
        assertThat(signer).isInstanceOf(CompactStatusListJwtSigner.class);
        assertThat(snapshotSource).isInstanceOf(JpaStatusListSnapshotSource.class);
    }
}
