/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.status.api;

import org.junit.jupiter.api.Test;
import org.omnione.did.oid4vc.oid4vci.error.GlobalExceptionHandler;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIErrorCode;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIException;
import org.omnione.did.oid4vc.oid4vci.status.model.StatusListToken;
import org.omnione.did.oid4vc.oid4vci.status.service.StatusListTokenService;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

class StatusListControllerTest {

    @Test
    void returnsStatusListJwtWithPublicCacheAndCorsHeaders() throws Exception {
        StatusListTokenService service = mock(StatusListTokenService.class);
        when(service.generate("list-1"))
                .thenReturn(new StatusListToken("header.payload.signature", 300));
        MockMvc mvc = standaloneSetup(new StatusListController(service)).build();

        mvc.perform(get("/status-lists/list-1")
                        .header("Origin", "https://wallet.example"))
                .andExpect(status().isOk())
                .andExpect(content().string("header.payload.signature"))
                .andExpect(content().contentType(StatusListController.STATUS_LIST_JWT_MEDIA_TYPE))
                .andExpect(header().string("Cache-Control", "max-age=300, public"))
                .andExpect(header().string(
                        "Access-Control-Allow-Origin", "*"));
    }

    @Test
    void returnsNotFoundWhenStatusListDoesNotExist() throws Exception {
        StatusListTokenService service = mock(StatusListTokenService.class);
        when(service.generate("missing"))
                .thenThrow(new OID4VCIException(
                        OID4VCIErrorCode.ERR_CODE_STATUS_LIST_NOT_FOUND,
                        "statusListId=missing"));
        MockMvc mvc = standaloneSetup(new StatusListController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        mvc.perform(get("/status-lists/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value(
                        OID4VCIErrorCode.ERR_CODE_STATUS_LIST_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(
                        "Status List not found (statusListId=missing)"));
    }
}
