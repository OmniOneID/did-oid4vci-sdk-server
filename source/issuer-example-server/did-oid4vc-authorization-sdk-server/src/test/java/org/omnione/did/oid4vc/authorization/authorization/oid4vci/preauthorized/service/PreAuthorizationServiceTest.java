package org.omnione.did.oid4vc.authorization.authorization.oid4vci.preauthorized.service;

import org.junit.jupiter.api.Test;
import org.omnione.did.oid4vc.authorization.authorization.repository.InMemoryPreAuthorizedCodeRepository;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PreAuthorizationServiceTest {

    private final PreAuthorizationService service =
            new PreAuthorizationService(new InMemoryPreAuthorizedCodeRepository());

    @Test
    void createsTransactionCodeByDefaultForBackwardCompatibility() {
        var code = service.create("user123", Set.of("UniversityDegree"), null);

        assertNotNull(code.getUserPin());
        assertEquals(6, code.getUserPin().length());
    }

    @Test
    void createsCodeWithoutTransactionCodeWhenNotRequired() {
        var code = service.create("user123", Set.of("UniversityDegree"), null, false);

        assertNull(code.getUserPin());
        assertEquals(code, service.findByCode(code.getValue()).orElseThrow());
    }
}
