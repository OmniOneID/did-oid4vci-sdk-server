/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package com.example.did.oid4vc.issuer.controller;

import com.example.did.oid4vc.issuer.service.status.model.StatusListOperationResult;
import com.example.did.oid4vc.issuer.service.status.StatusListOperationsService;
import com.example.did.oid4vc.issuer.service.status.model.StatusListRotationCommand;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AdminStatusListControllerTest {

    @Test
    void returnsDtoWithoutExposingJpaEntity() throws Exception {
        StatusListOperationsService service = mock(StatusListOperationsService.class);
        when(service.rotateSigningKey(any())).thenReturn(new StatusListOperationResult(
                7L, "https://issuer.example/status-lists/7", "key-7"));
        AdminStatusListController controller = new AdminStatusListController(service);

        AdminStatusListController.StatusListOperationResponse response = controller.rotate(
                new StatusListRotationCommand(
                        "dc+sd-jwt",
                        "https://issuer.example/status-lists/7",
                        "key-7",
                        2,
                        100,
                        300));

        assertThat(response.listId()).isEqualTo(7L);
        assertThat(response.listUri()).isEqualTo("https://issuer.example/status-lists/7");
        assertThat(response.signingKeyId()).isEqualTo("key-7");
    }

    @Test
    void delegatesExpiredListDeactivation() {
        StatusListOperationsService service = mock(StatusListOperationsService.class);
        when(service.deactivateExpiredLists(any())).thenReturn(List.of(3L, 5L));
        AdminStatusListController controller = new AdminStatusListController(service);

        assertThat(controller.deactivateExpired()).containsExactly(3L, 5L);
    }
}
