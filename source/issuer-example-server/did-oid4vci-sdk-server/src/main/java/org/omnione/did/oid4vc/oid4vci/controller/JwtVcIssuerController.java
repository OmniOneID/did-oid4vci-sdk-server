/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.omnione.did.oid4vc.oid4vci.controller;

import lombok.RequiredArgsConstructor;
import org.omnione.did.oid4vc.oid4vci.property.IssuerProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.GeneralSecurityException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.interfaces.ECPublicKey;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class JwtVcIssuerController {

    private final IssuerProperties issuerProperties;

    @Value("${issuer.base-url}")
//    @Value("${issuer.jwt-vc-issuer:${issuer.base-url}}")
    private String jwtVcIssuer;

    @GetMapping(value = "/.well-known/jwt-vc-issuer", produces = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> getJwtVcIssuer() {
        ECPublicKey publicKey = loadIssuerPublicKey();

        Map<String, Object> jwk = new LinkedHashMap<>();
        jwk.put("kty", "EC");
        jwk.put("crv", "P-256");
        jwk.put("x", encodeCoordinate(publicKey.getW().getAffineX()));
        jwk.put("y", encodeCoordinate(publicKey.getW().getAffineY()));
        jwk.put("alg", "ES256");

        Map<String, Object> jwks = new LinkedHashMap<>();
        jwks.put("keys", List.of(jwk));

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("issuer", jwtVcIssuer);
        response.put("jwks", jwks);
        return response;
    }

    private ECPublicKey loadIssuerPublicKey() {
        String dataDir = issuerProperties.getDataDir();
        String certFileName = issuerProperties.getIssuerCertFileName();
        Path certificatePath = dataDir == null || dataDir.isBlank()
                ? Paths.get(certFileName)
                : Paths.get(dataDir, certFileName);

        try (InputStream inputStream = Files.newInputStream(certificatePath)) {
            CertificateFactory certificateFactory = CertificateFactory.getInstance("X.509");
            X509Certificate certificate = (X509Certificate) certificateFactory.generateCertificate(inputStream);
            return (ECPublicKey) certificate.getPublicKey();
        } catch (IOException | GeneralSecurityException e) {
            throw new IllegalStateException("Failed to load issuer certificate: " + certificatePath, e);
        }
    }

    private String encodeCoordinate(BigInteger coordinate) {
        byte[] raw = coordinate.toByteArray();
        byte[] normalized = new byte[32];

        int sourceOffset = Math.max(0, raw.length - normalized.length);
        int copyLength = Math.min(raw.length, normalized.length);
        System.arraycopy(raw, sourceOffset, normalized, normalized.length - copyLength, copyLength);

        return Base64.getUrlEncoder().withoutPadding().encodeToString(normalized);
    }
}
