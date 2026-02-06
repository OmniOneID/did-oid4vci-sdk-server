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

package org.omnione.did.oid4vc.oid4vci.vc.format.generator.impl;

import org.bouncycastle.util.encoders.Base64;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIErrorCode;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIException;
import org.omnione.did.oid4vc.oid4vci.vc.format.generator.VcGenerator;
import org.omnione.did.oid4vc.oid4vci.vc.format.generator.util.KeyUtil;
import org.omnione.did.sdjwt.core.oid4vci.CompactSigner;
import org.omnione.did.sdjwt.core.oid4vci.OID4VCIssuer;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class SdJwtGeneratorWithCert implements VcGenerator {
    @Override
    public String generate(Map<String, Object> claims, Map<String, Object> keyInfo) throws OID4VCIException {
        System.out.println("SdJwtGeneratorWithCert generate");
        try {
            String privateKey = (String) keyInfo.get("privateKey");
            String publicKey = (String) keyInfo.get("publicKey");
            List<String> x5cChainList = getX5cHeader();
            // get credential 시 받아야함
            List<String> holderX5cChain = getHolderX5cHeader();
            String issuerkeyAlgorithm = (String) keyInfo.getOrDefault("issuerkeyAlgorithm", "Secp256r1");
            String credentialSchemaUrl = (String) keyInfo.getOrDefault("credentialSchemaUrl", "https://credentials.gov.kr/identity_credential");
            CompactSigner compactSigner = (CompactSigner) keyInfo.get("compactSigner");
//            String keyId = (String) keyInfo.get("keyId");

            PrivateKey privateKeyObject = KeyUtil.getPrivateKeyObject(Base64.decode(privateKey));
            PublicKey publicKeyObject = KeyUtil.getPublicKeyObject(KeyUtil.unCompressPublicKey(Base64.decode(publicKey)));

            OID4VCIssuer issuer = new OID4VCIssuer(compactSigner, "assert", "Secp256r1", "http://10.48.17.124:8080", x5cChainList);


            // holderX5cChain을 전달하면 cnf.jwk 내에 x5c가 포함됨 (RFC 7517)
            System.out.println("\nSD-JWT 발급 완료 (Issuer x5c 헤더, Holder cnf.jwk.x5c 포함)");
            return issuer.issueCredential(credentialSchemaUrl, claims, holderX5cChain);
        } catch (Exception e) {
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_ISSUE_GENERATE_FAILED, "Failed to generate SD-JWT credential", e);
        }
    }

    public List<String> getX5cHeader() throws Exception {
        List<String> x5c = new ArrayList<>();
        x5c.add(loadCertBase64("issuer.crt"));
        x5c.add(loadCertBase64("intermediate.crt"));
        System.out.println("x5c issuer.crt : " + x5c.get(0));
        System.out.println("x5c intermediate.crt : " + x5c.get(1));
        return x5c;
    }

    public List<String> getHolderX5cHeader() throws Exception {
        List<String> x5c = new ArrayList<>();
        x5c.add(loadCertBase64("holder.crt"));
        System.out.println("x5c holder.crt : " + x5c.getFirst());
        return x5c;
    }

    private String loadCertBase64(String path) throws Exception {
        String pem = new String(Files.readAllBytes(Paths.get(path)));
        return pem.replace("-----BEGIN CERTIFICATE-----", "")
                .replace("-----END CERTIFICATE-----", "")
                .replaceAll("\\s", "");
    }
}
