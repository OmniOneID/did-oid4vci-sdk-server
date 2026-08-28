package org.omnione.did.oid4vc.oid4vci.service;

import org.junit.jupiter.api.Test;
import org.omnione.did.oid4vc.oid4vci.api.AuthorizationFeign;
import org.omnione.did.oid4vc.oid4vci.api.dto.PreAuthorizeResponse;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.*;

class CredentialIssuerFeignServiceTest {

    private final AuthorizationFeign authorizationFeign = mock(AuthorizationFeign.class);
    private final CredentialIssuerFeignService service =
            new CredentialIssuerFeignService(authorizationFeign);

    @Test
    void requestsTransactionCodeByDefaultForBackwardCompatibility() {
        PreAuthorizeResponse response = new PreAuthorizeResponse();
        when(authorizationFeign.sendPreAuthorize(
                List.of("UniversityDegree"), "user123", true)).thenReturn(response);

        assertSame(response, service.getPreAuthorizedCode("user123"));
    }

    @Test
    void forwardsNoTransactionCodeOptionForUserInitiationFlow() {
        PreAuthorizeResponse response = new PreAuthorizeResponse();
        when(authorizationFeign.sendPreAuthorize(
                List.of("UniversityDegree"), "user123", false)).thenReturn(response);

        assertSame(response, service.getPreAuthorizedCode("user123", false));
    }
}
