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

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.ECDSAVerifier;
import java.security.interfaces.ECPublicKey;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.omnione.did.crypto.enums.EccCurveType;
import org.omnione.did.crypto.enums.MultiBaseType;
import org.omnione.did.crypto.exception.CryptoException;
import org.omnione.did.crypto.util.CryptoUtils;
import org.omnione.did.crypto.util.MultiBaseUtils;

import java.io.ByteArrayInputStream;
import java.security.PublicKey;
import java.security.Security;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.Base64;
import java.util.List;

public class IssuerTest {

//    public static void main(String[] args) {
//        try {
//            Security.addProvider(new BouncyCastleProvider());
//
//            System.out.println("=== 1. SDK 초기화 및 신원 생성 (키쌍 + Self-Signed 인증서) ===");
//            CertSample sdk = new CertSample();
//            CertSample.IssuerIdentity identity = sdk.generateIdentity();
//
//            System.out.println(" > 생성된 인증서 Subject: " + identity.certificate.getSubjectX500Principal());
//            System.out.println(" > 키 알고리즘: " + identity.privateKey.getAlgorithm()); // EC
//            System.out.println(" > 인증서 서명 알고리즘: " + identity.certificate.getSigAlgName()); // SHA256withECDSA
//
//            System.out.println("\n=== 2. Verifiable Credential 페이로드 정의 ===");
//            String vcPayload = "{"
//                    + "\"iss\": \"https://issuer.com\","
//                    + "\"sub\": \"https://issuer.com\","
//                    + "\"vc\": {"
//                    + "  \"type\": [\"VerifiableCredential\", \"EmployeeID\"],"
//                    + "  \"credentialSubject\": {"
//                    + "    \"name\": \"sjkim\","
//                    + "    \"role\": \"Developer\""
//                    + "  }"
//                    + "}"
//                    + "}";
//            System.out.println(" > Payload: " + vcPayload);
//
//            System.out.println("\n=== 3. X.509 기반 서명 수행 (JWS 생성) ===");
//            String signedJwt = sdk.signCredential(identity, vcPayload);
//            System.out.println(" > 생성된 JWT (JWS): " + signedJwt);
//
//            System.out.println("\n=== 4. (검증 테스트) Verifier 입장에서 서명 검증 ===");
//            verifyJws(signedJwt);
//
//        } catch (RuntimeException e) {
//            e.printStackTrace();
//        }
//    }
//
//    /**
//     * 검증 테스트용 헬퍼 메소드 (Verifier 로직 시뮬레이션)
//     */
//    public static void verifyJws(String jwsString) throws Exception {
//        // JWS 파싱
//        JWSObject jws = JWSObject.parse(jwsString);
//
//        // 헤더에서 x5c(인증서 체인) 추출
//        List<com.nimbusds.jose.util.Base64> x5c = jws.getHeader().getX509CertChain();
//        if (x5c == null || x5c.isEmpty()) {
//            throw new RuntimeException("x5c 헤더가 없습니다.");
//        }
//
//        // x5c 첫 번째 인증서를 X509Certificate 객체로 변환
//        byte[] certBytes = x5c.get(0).decode();
//        CertificateFactory certFactory = CertificateFactory.getInstance("X.509");
//        X509Certificate cert = (X509Certificate) certFactory.generateCertificate(new ByteArrayInputStream(certBytes));
//
//        System.out.println(" [검증] 헤더에서 인증서 추출 완료: " + cert.getSubjectX500Principal());
//
//        // 인증서에서 공개키(Public Key) 추출
//        ECPublicKey publicKey = (ECPublicKey) cert.getPublicKey();
//
//
//        byte[] compressedPubKey = CryptoUtils.compressPublicKey(publicKey.getEncoded(), EccCurveType.Secp256r1);
//        String compressedBase64String = MultiBaseUtils.encode(compressedPubKey, MultiBaseType.base64);
//        System.out.println(" 압축 공개키 길이 : " + compressedPubKey.length);
//        System.out.println(" 압축 공개키 : " + compressedBase64String);
//
////        String compressedKeyStr = "Ay/5wNs8D1oX+FDRYgnJUmZ/Ovnff+/73G8LD53+m1tk";
//
//        String sanitizedKey = compressedBase64String.replaceAll("\\s", "");
//        byte[] compressedBytes = Base64.getDecoder().decode(sanitizedKey);
//
//        // 서명 검증 (ES256)
//        JWSVerifier verifier = new ECDSAVerifier((java.security.interfaces.ECPublicKey) publicKey);
//        boolean isValid = jws.verify(verifier);
//
//        if (isValid) {
//            System.out.println(" [검증] 서명 검증 성공! (데이터가 조작되지 않았음)");
//        } else {
//            System.out.println(" [검증] 서명 검증 실패!");
//        }
//    }

}