package org.omnione.did.oid4vc.oid4vci.revocation.service;

import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIErrorCode;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIException;
import org.omnione.did.oid4vc.oid4vci.revocation.model.VerifiedCredentialRevocation;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.security.PublicKey;
import java.util.Date;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CredentialRevocationTokenVerifierTest {

    private static final Instant NOW = Instant.parse("2026-10-14T01:00:00Z");
    private static final String DID = "did:omn:holder";
    private static final String KID = DID + "?versionId=1#auth";

    private ECKey key;
    private PublicKey publicKey;
    private CredentialRevocationTokenVerifier verifier;

    @BeforeEach
    void setUp() throws Exception {
        key = new ECKeyGenerator(Curve.P_256).keyID(KID).generate();
        publicKey = key.toECPublicKey();
        verifier = new CredentialRevocationTokenVerifier(
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void verifiesSignedHolderRequestWithoutAudience() throws Exception {
        String token = token(NOW, NOW.plusSeconds(300));

        VerifiedCredentialRevocation result = verifier.verify(
                token, (holderDid, keyId) -> publicKey);

        assertThat(result.holderDid()).isEqualTo(DID);
        assertThat(result.keyId()).isEqualTo(KID);
        assertThat(result.nonce()).isEqualTo("nonce-1");
        assertThat(result.statusListUri()).isEqualTo("https://issuer.example/status-lists/1");
        assertThat(result.statusListIndex()).isEqualTo(42);
    }

    @Test
    void rejectsTokenLongerThanFiveMinutes() throws Exception {
        String token = token(NOW, NOW.plusSeconds(301));

        assertThatThrownBy(() -> verifier.verify(
                token, (holderDid, keyId) -> publicKey))
                .isInstanceOfSatisfying(OID4VCIException.class, exception ->
                        assertThat(exception.getErrorCode()).isEqualTo(
                                OID4VCIErrorCode.ERR_CODE_REVOCATION_INVALID_TOKEN.getCode()));
    }

    private String token(Instant issuedAt, Instant expiresAt) throws Exception {
        SignedJWT jwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.ES256)
                        .type(new JOSEObjectType(CredentialRevocationTokenVerifier.TOKEN_TYPE))
                        .keyID(KID)
                        .build(),
                new JWTClaimsSet.Builder()
                        .issuer(DID)
                        .issueTime(Date.from(issuedAt))
                        .expirationTime(Date.from(expiresAt))
                        .claim("nonce", "nonce-1")
                        .claim("credential_status", Map.of(
                                "status_list", Map.of(
                                        "uri", "https://issuer.example/status-lists/1",
                                        "idx", 42)))
                        .build());
        jwt.sign(new ECDSASigner(key));
        return jwt.serialize();
    }
}
