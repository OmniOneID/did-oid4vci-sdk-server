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

package com.example.did.oid4vc.issuer;

/*
import org.bouncycastle.cert.X509v3CertificateBuilder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.util.Base64;
*/

import javax.security.auth.x500.X500Principal;
import java.math.BigInteger;
import java.security.*;
import java.security.cert.X509Certificate;
import java.security.interfaces.ECPrivateKey;
import java.security.spec.ECGenParameterSpec;
import java.util.Collections;
import java.util.Date;
import java.util.List;

public class CertSample {
//    public IssuerIdentity generateIdentity() throws Exception {
//        // EC 키 쌍 생성 (secp256r1)
//        KeyPairGenerator keyGen = KeyPairGenerator.getInstance("EC");
//        keyGen.initialize(new ECGenParameterSpec("secp256r1"));
//        KeyPair keyPair = keyGen.generateKeyPair();
//
//        // Self-Signed 인증서 생성 빌더 설정
//        X500Principal issuerName = new X500Principal("CN=MyECIssuer, O=MyCompany");
//        BigInteger serialNumber = BigInteger.valueOf(System.currentTimeMillis());
//        Date notBefore = new Date(System.currentTimeMillis() - 1000L * 60 * 60 * 24);
//        Date notAfter = new Date(System.currentTimeMillis() + 1000L * 60 * 60 * 24 * 365);
//
//        // 빌더 생성 (공개키도 EC Public Key가 들어감)
//        X509v3CertificateBuilder certBuilder = new JcaX509v3CertificateBuilder(
//                issuerName,
//                serialNumber,
//                notBefore,
//                notAfter,
//                issuerName,
//                keyPair.getPublic()
//        );
//
//        // 서명 알고리즘 (SHA256withECDSA)
//        ContentSigner contentSigner = new JcaContentSignerBuilder("SHA256withECDSA")
//                .build(keyPair.getPrivate());
//
//        X509Certificate certificate = new JcaX509CertificateConverter()
//                .setProvider("BC")
//                .getCertificate(certBuilder.build(contentSigner));
//
//        return new IssuerIdentity((ECPrivateKey) keyPair.getPrivate(), certificate);
//    }
//
//    // VC 발급 및 서명
//    public String signCredential(IssuerIdentity identity, String payloadJson) throws Exception {
//        // x5c 헤더 구성
//        // 인증서를 Base64로 인코딩 (DER 포맷 -> Base64 String)
//        List<Base64> certChain = Collections.singletonList(
//                Base64.encode(identity.certificate.getEncoded())
//        );
//
//        // JWS Header 생성 (ES256 알고리즘 사용)
//        JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.ES256) // ★ ES256 변경
//                .type(JOSEObjectType.JWT)
//                .x509CertChain(certChain)
//                .build();
//
//        // Payload 생성
//        Payload payload = new Payload(payloadJson);
//
//        // 서명 수행 (ECDSASigner 사용)
//        JWSObject jwsObject = new JWSObject(header, payload);
//
//        JWSSigner signer = new ECDSASigner(identity.privateKey);
//
//        jwsObject.sign(signer);
//
//        return jwsObject.serialize();
//    }
//
//    public static class IssuerIdentity {
//        public ECPrivateKey privateKey;
//        public X509Certificate certificate;
//
//        public IssuerIdentity(ECPrivateKey privateKey, X509Certificate certificate) {
//            this.privateKey = privateKey;
//            this.certificate = certificate;
//        }
//    }
}