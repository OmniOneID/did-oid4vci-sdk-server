package org.omnione.did.oid4vc.oid4vci.service;

import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;
import org.omnione.did.sdjwt.core.oid4vci.OID4VCIssuer;
import org.omnione.did.sdjwt.datamodel.DisclosureFrame;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.spec.ECGenParameterSpec;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SdJwtStatusClaimIntegrationTest {

    @Test
    void statusClaimRemainsInIssuerSignedPayloadAndIsNotDisclosed() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair issuerKey = generator.generateKeyPair();
        KeyPair holderKey = generator.generateKeyPair();

        Map<String, Object> statusList = Map.of(
                "uri", "https://issuer.example.com/status-lists/1",
                "idx", 37L);
        Map<String, Object> claims = Map.of(
                "given_name", "Alice",
                "status", Map.of("status_list", statusList));

        OID4VCIssuer issuer = new OID4VCIssuer(
                issuerKey.getPrivate(), "did:example:issuer#key-1");
        DisclosureFrame disclosureFrame = new DisclosureFrame().addSdField("given_name");
        String credential = issuer.issueCredential(
                "https://issuer.example.com/schema", claims, disclosureFrame, holderKey.getPublic());

        String[] parts = credential.split("~", -1);
        Map<String, Object> signedStatus = SignedJWT.parse(parts[0])
                .getJWTClaimsSet().getJSONObjectClaim("status");

        assertThat(signedStatus).containsEntry("status_list", statusList);
        assertThat(java.util.Arrays.stream(parts).skip(1))
                .noneMatch(disclosure -> disclosure.contains("status"));
    }
}
