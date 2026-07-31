package com.example.did.oid4vc.issuer.controller;

import com.example.did.oid4vc.issuer.service.status.StatusListOperationsService;
import com.example.did.oid4vc.issuer.service.status.model.StatusListOperationResult;
import com.example.did.oid4vc.issuer.service.status.model.StatusListRotationCommand;
import lombok.RequiredArgsConstructor;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.context.annotation.Profile;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@Profile("!local")
@RequestMapping("/admin/status-lists")
@RequiredArgsConstructor
public class AdminStatusListController {
    private final StatusListOperationsService operationsService;

    @PostMapping("/rotate")
    public StatusListOperationResponse rotate(@RequestBody StatusListRotationCommand command)
            throws OID4VCIException {
        StatusListOperationResult result = operationsService.rotateSigningKey(command);
        return new StatusListOperationResponse(
                result.listId(), result.listUri(), result.signingKeyId());
    }

    @PostMapping("/deactivate-expired")
    public List<Long> deactivateExpired() {
        return operationsService.deactivateExpiredLists(LocalDateTime.now());
    }

    public record StatusListOperationResponse(Long listId, String listUri, String signingKeyId) {
    }
}
