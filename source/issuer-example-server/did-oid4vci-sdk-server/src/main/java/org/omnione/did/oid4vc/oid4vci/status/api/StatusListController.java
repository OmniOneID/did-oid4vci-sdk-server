/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.status.api;

import lombok.RequiredArgsConstructor;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIException;
import org.omnione.did.oid4vc.oid4vci.status.model.StatusListToken;
import org.omnione.did.oid4vc.oid4vci.status.service.StatusListTokenService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/**
 * Public Token Status List protocol endpoint.
 */
@RestController
@Profile("!local")
@ConditionalOnProperty(
        prefix = "issuer.status-list",
        name = "endpoint-enabled",
        havingValue = "true",
        matchIfMissing = true)
@RequiredArgsConstructor
public class StatusListController {

    public static final String STATUS_LIST_JWT_MEDIA_TYPE = "application/statuslist+jwt";

    private final StatusListTokenService statusListTokenService;

    @CrossOrigin
    @GetMapping(value = "/status-lists/{listId}", produces = STATUS_LIST_JWT_MEDIA_TYPE)
    public ResponseEntity<String> getStatusList(@PathVariable String listId)
            throws OID4VCIException {
        StatusListToken token = statusListTokenService.generate(listId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(STATUS_LIST_JWT_MEDIA_TYPE))
                .cacheControl(CacheControl.maxAge(Duration.ofSeconds(token.ttlSeconds())).cachePublic())
                .body(token.value());
    }
}
