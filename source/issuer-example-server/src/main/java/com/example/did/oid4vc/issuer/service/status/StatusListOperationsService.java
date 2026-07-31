package com.example.did.oid4vc.issuer.service.status;

import com.example.did.oid4vc.issuer.service.status.model.StatusListOperationResult;
import com.example.did.oid4vc.issuer.service.status.model.StatusListRotationCommand;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIException;

import java.time.LocalDateTime;
import java.util.List;

public interface StatusListOperationsService {
    StatusListOperationResult rotateSigningKey(StatusListRotationCommand command)
            throws OID4VCIException;
    List<Long> deactivateExpiredLists(LocalDateTime now);
}
