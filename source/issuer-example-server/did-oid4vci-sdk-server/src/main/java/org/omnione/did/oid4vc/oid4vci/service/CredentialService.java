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

package org.omnione.did.oid4vc.oid4vci.service;

import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIErrorCode;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIException;
import org.omnione.did.oid4vc.oid4vci.property.IssuerProperties;
import org.omnione.did.oid4vc.oid4vci.dto.credential.Credential;
import org.omnione.did.oid4vc.oid4vci.dto.credential.CredentialRequest;
import org.omnione.did.oid4vc.oid4vci.dto.credential.CredentialResponse;
import org.omnione.did.oid4vc.oid4vci.dto.credential.DeferredIssuanceResponse;
import org.omnione.did.oid4vc.oid4vci.dto.credentialoffer.*;
import org.omnione.did.oid4vc.oid4vci.api.dto.PreAuthorizeResponse;
import org.omnione.did.oid4vc.oid4vci.dto.metadata.IssuerMetadataResponse;
import org.omnione.did.oid4vc.oid4vci.dto.nonce.NonceResponse;
import org.omnione.did.oid4vc.oid4vci.dto.notification.NotificationRequest;
import org.omnione.did.oid4vc.oid4vci.service.store.CredentialOfferStore;
import org.omnione.did.oid4vc.oid4vci.service.store.SessionStore;
import org.omnione.did.oid4vc.oid4vci.spi.ProtocolIssuer;
import org.omnione.did.oid4vc.oid4vci.util.Constants;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.crypto.ECDSAVerifier;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jwt.SignedJWT;
import org.omnione.did.oid4vc.oid4vci.util.VerifyUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.SecureRandom;
import java.security.Security;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.interfaces.ECPublicKey;
import java.security.interfaces.RSAPublicKey;
import java.text.ParseException;
import java.util.*;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.omnione.did.oid4vc.oid4vci.vc.format.generator.util.KeyUtil;
import org.omnione.did.crypto.util.MultiBaseUtils;
import org.omnione.did.crypto.enums.MultiBaseType;
import org.omnione.did.crypto.exception.CryptoException;
import java.math.BigInteger;

@Service
public class CredentialService {

    private static final Logger logger = LoggerFactory.getLogger(CredentialService.class);

    private final IssuerProperties issuerProperties;
    private final List<ProtocolIssuer> protocolIssuers;
    private final UserDataProvider userDataProvider;
    private final KeyDataProvider keyDataProvider;
    private final SharedStateService sharedStateService;
    private final ObjectMapper objectMapper;
    private final CredentialIssuerFeignService credentialIssuerFeignService;
    private final CredentialOfferStore credentialOfferStore;
    private final SessionStore sessionStore;

    public CredentialService(IssuerProperties issuerProperties,
                             List<ProtocolIssuer> protocolIssuers,
                             UserDataProvider userDataProvider,
                             KeyDataProvider keyDataProvider,
                             SharedStateService sharedStateService,
                             ObjectMapper objectMapper,
                             CredentialIssuerFeignService credentialIssuerFeignService,
                             CredentialOfferStore credentialOfferStore,
                             SessionStore sessionStore) {
        this.issuerProperties = issuerProperties;
        this.protocolIssuers = protocolIssuers;
        this.userDataProvider = userDataProvider;
        this.keyDataProvider = keyDataProvider;
        this.sharedStateService = sharedStateService;
        this.objectMapper = objectMapper;
        this.credentialIssuerFeignService = credentialIssuerFeignService;
        this.credentialOfferStore = credentialOfferStore;
        this.sessionStore = sessionStore;
    }

    public CredentialOfferResponse processCredentialOffer(String requestId, CredentialOfferRequest request) throws OID4VCIException {
        CredentialOfferResponse response = new CredentialOfferResponse();
        if (requestId.startsWith("p")) {
            PreAuthorizeResponse storedPreAuthorizeResponse = credentialOfferStore.consume(requestId);

            if (storedPreAuthorizeResponse == null) {
                throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_OFFER_NOT_FOUND, "Invalid or expired offer request.");
            }
            logger.info("Retrieved from session: requestId={}, preAuthorizedCode={}", requestId,
                    storedPreAuthorizeResponse.getPreAuthorizedCode());
            response = createCredentialOffer(request, storedPreAuthorizeResponse, Constants.PRE_AUTHORIZED_CODE_TYPE);
        } else if (requestId.startsWith("a")) {
            response = createCredentialOffer(request, Constants.AUTHORIZATION_CODE_TYPE);
        }
        return response;
    }

    public TestCredentialOfferResponse createTestCredentialOffer(String userId) throws OID4VCIException {
        logger.info("createCredentialOfferForTest request");
        PreAuthorizeResponse preAuthorizeResponse = credentialIssuerFeignService.getPreAuthorizedCode();
        CredentialOfferRequest request = new CredentialOfferRequest();
        request.setUserId(userId);
        CredentialOfferResponse response = createCredentialOffer(request, preAuthorizeResponse,
                Constants.PRE_AUTHORIZED_CODE_TYPE);
        TestCredentialOfferResponse testResponse = new TestCredentialOfferResponse();
        testResponse.setCredentialIssuer(response.getCredentialIssuer());
        testResponse.setGrants(response.getGrants());
        testResponse.setCredentialIssuer(response.getCredentialIssuer());
        if (preAuthorizeResponse != null)
            testResponse.setTxCode(preAuthorizeResponse.getUserPin());

        return testResponse;
    }

    public CredentialOfferResponse createCredentialOffer(CredentialOfferRequest request,
                                                         PreAuthorizeResponse preAuthorizeResponse, String grantType) throws OID4VCIException {
        GrantsDto grantsDto = new GrantsDto();
        if (grantType.equals(Constants.AUTHORIZATION_CODE_TYPE)) {
            String issuerState = generateIssuerState();
            sessionStore.saveIssuerState(issuerState, request.getUserId());

            AuthorizationCodeGrantDto authCodeGrant = new AuthorizationCodeGrantDto();
            authCodeGrant.setIssuerState(issuerState);

            grantsDto.setAuthorizationCode(authCodeGrant);
        }

        if (grantType.equals(Constants.PRE_AUTHORIZED_CODE_TYPE)) {
            String preAuthorizedCode = "";
            String userPin = "";
            if (preAuthorizeResponse != null) {
                preAuthorizedCode = preAuthorizeResponse.getPreAuthorizedCode();
                userPin = preAuthorizeResponse.getUserPin();
            }
            sessionStore.savePreAuthorizedCode(preAuthorizedCode, request.getUserId());

            PreAuthorizedCodeGrantDto preAuthGrant = new PreAuthorizedCodeGrantDto();
            preAuthGrant.setPreAuthorizedCode(preAuthorizedCode);

            if (userPin != null && !userPin.isEmpty()) {
                TxCodeDto txCodeDto = new TxCodeDto();
                txCodeDto.setInputMode("direct");
                txCodeDto.setLength(userPin.length());
                txCodeDto.setDescription("Please enter the PIN.");
                preAuthGrant.setTxCode(txCodeDto);
            }

            grantsDto.setPreAuthorizedCode(preAuthGrant);
        }

        CredentialOfferResponse response = new CredentialOfferResponse();
        response.setCredentialIssuer(getIssuerMetadata().getCredentialIssuer());
        response.setCredentialConfigurationIds(getConfigurationIds());

        response.setGrants(grantsDto);
        return response;
    }

    public CredentialOfferResponse createCredentialOffer(CredentialOfferRequest request, String grantType) throws OID4VCIException {
        if (!grantType.equals(Constants.AUTHORIZATION_CODE_TYPE)) {
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_GENERAL_INVALID_PARAMETER, "This method is only for authorization_code grant type");
        }
        return createCredentialOffer(request, null, grantType);
    }

    // todo: admin?
    private Set<String> getConfigurationIds() throws OID4VCIException {
        List<String> targetCredentialIds = List.of("VerifiableIdSD", "StudentID");
        Set<String> configurationIds = new HashSet<>();

        for (String id : targetCredentialIds) {
            if (getIssuerMetadata().getCredentialConfigurationsSupported().containsKey(id)) {
                configurationIds.add(id);
            } else {
                throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_ISSUE_CREDENTIAL_NOT_FOUND, "Requested credential configuration ID not found: " + id);
            }
        }
        return configurationIds;

    }

    public IssuerMetadataResponse getIssuerMetadata() throws OID4VCIException {
        String dataDir = issuerProperties.getDataDir();
        String metadataFilePath = issuerProperties.getMetadataFilePath();
        if (metadataFilePath == null || metadataFilePath.isBlank()) {
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_METADATA_LOAD_FAILED, "issuer.metadata-file-path is not configured in application.yml");
        }

        Path fullPath = Paths.get(dataDir, metadataFilePath);

        try (InputStream is = Files.newInputStream(fullPath)) {
            return objectMapper.readValue(is, IssuerMetadataResponse.class);
        } catch (IOException e) {
            logger.error("Failed to load issuer metadata from path: {}", fullPath, e);
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_METADATA_LOAD_FAILED, "Failed to load issuer metadata from path: " + fullPath, e);
        }
    }

    public Object issueCredential(CredentialRequest request, Jwt accessToken) throws OID4VCIException {
        boolean deferred = false; // todo: Figure out how to handle this

        if (deferred) {
            String transactionId = generateTransactionId();
            sessionStore.saveDeferredCredentialRequest(transactionId, request);
            DeferredIssuanceResponse response = new DeferredIssuanceResponse();
            response.setTransactionId(transactionId);
            return response;
        } else {
            return issueImmediateCredential(request, accessToken);
        }
    }

    public CredentialResponse getDeferredCredential(String transactionId, Jwt accessToken) throws OID4VCIException {
        CredentialRequest request = sessionStore.consumeDeferredCredentialRequest(transactionId);
        if (request == null) {
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_ISSUE_DEFERRED_TRANSACTION_NOT_FOUND, "Invalid transaction_id");
        }
        return issueImmediateCredential(request, accessToken);
    }

    public NonceResponse handleNonce() {
        NonceResponse response = new NonceResponse();
        response.setCNonce(generateCNonce());

        return response;
    }

    public void handleNotification(NotificationRequest request) {
        logger.info("Received notification: {}", request.getNotificationId());
        // todo: Figure out how to handle this
    }

    private CredentialResponse issueImmediateCredential(CredentialRequest request, Jwt accessToken) throws OID4VCIException {
        // todo: Clarify if using credential_configuration_id or credentialIdentifier.
        try {
            final String credentialConfigurationId = request.getCredentialConfigurationId();
            final String credentialIdentifier = request.getCredentialIdentifier();

            if ((credentialConfigurationId == null || credentialConfigurationId.isBlank())
                    && (credentialIdentifier == null || credentialIdentifier.isBlank())) {
                throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_GENERAL_INVALID_PARAMETER,
                        "Either 'credential_configuration_id' or 'credential_identifier' MUST be present.");
            }
            if (credentialConfigurationId != null && credentialIdentifier != null) {
                throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_GENERAL_INVALID_PARAMETER,
                        "'credential_configuration_id' and 'credential_identifier' MUST NOT be used together.");
            }

            if (request.getProof() == null || !"jwt".equals(request.getProof().getProofType())) {
                throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_PROOF_MISSING, "Unsupported or missing proof type. 'jwt' proof is required.");
            }

            if (request.getProof().getJwt() != null) {
                String jwtString = request.getProof().getJwt();
                SignedJWT signedJWT = SignedJWT.parse(jwtString);
                JWSHeader header = signedJWT.getHeader();

                if (header.getX509CertChain() != null && !header.getX509CertChain().isEmpty()) {
                    verifyProofWithX5c(jwtString, header, signedJWT);
                } else if (header.getKeyID() != null) {
                    // todo : did로 수행
                }
            }

            // Conditional c_nonce verification
            String cNonceFromToken = accessToken.getClaimAsString("c_nonce");

            // Perform proof verification only when c_nonce is present in the Access Token.
            if (cNonceFromToken != null && !cNonceFromToken.isBlank()) {
                logger.info("c_nonce found in Access Token. Performing proof validation.");

                if (request.getProof() == null || !"jwt".equals(request.getProof().getProofType())) {
                    throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_PROOF_MISSING,
                            "Unsupported or missing proof type. 'jwt' proof is required when c_nonce is present.");
                }

                String proofJwtString = request.getProof().getJwt();
                SignedJWT proofJwt = SignedJWT.parse(proofJwtString);
                String nonceFromProof = proofJwt.getJWTClaimsSet().getStringClaim("nonce");

                logger.info("c_nonce from Access Token: [{}]", cNonceFromToken);
                logger.info("  nonce from Proof JWT   : [{}]", nonceFromProof);

                if (!cNonceFromToken.equals(nonceFromProof)) {
                    throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_PROOF_INVALID_NONCE,
                            "Invalid c_nonce. Proof nonce does not match c_nonce from the access token.");
                }
                logger.info("c_nonce verification successful.");

            } else {
                // If c_nonce is absent, assume tx_code flow and skip proof validation.
                logger.info("No c_nonce in Access Token. Assuming tx_code flow, skipping proof validation.");
            }

            // Extract User ID from Access Token
            String userId = accessToken.getSubject();
            if (userId == null) {
                throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_ISSUE_USER_NOT_FOUND, "User ID (sub) is missing from the access token.");
            }

            String credentialType = null;

            if (credentialIdentifier != null && !credentialIdentifier.isBlank()) {
                credentialType = credentialIdentifier;

            } else if (credentialConfigurationId != null && !credentialConfigurationId.isBlank()) {
                final String requestedFormat = credentialIdentifier;
                // logic to find credential type from metadata if needed
                credentialType = credentialConfigurationId; // fallback or mapping
            }

            logger.info("  Determined credentialType for issuer lookup: [{}]", credentialType);

            Object rawCredential = null;

            // ProtocolIssuer
            if (credentialType != null) {
                final String type = credentialType;
                Optional<ProtocolIssuer> protocolIssuer = protocolIssuers.stream()
                        .filter(issuer -> issuer.supports(type))
                        .findFirst();

                if (protocolIssuer.isPresent()) {
                    logger.info("Found ProtocolIssuer for type: {}", credentialType);
                    Map<String, Object> claims = userDataProvider.getUserClaims(userId, credentialType);
                    Map<String, Object> keyInfo = keyDataProvider.getKeyInfo(userId, credentialType);
                    rawCredential = protocolIssuer.get().issueCredential(claims, keyInfo);
                }
            }

            CredentialResponse response = new CredentialResponse();

            Credential credential = new Credential();
            credential.setCredential(rawCredential);
            List<Credential> credentialList = new ArrayList<>();
            credentialList.add(credential);
            response.setCredentials(credentialList);

            return response;

        } catch (ParseException e) {
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_PROOF_PARSE_FAILED, "Failed to parse proof JWT", e);
        }
    }

    private String generateIssuerState() {
        SecureRandom random = new SecureRandom();
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String generateCNonce() {
        SecureRandom random = new SecureRandom();
        byte[] bytes = new byte[16];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String generateTransactionId() {
        return UUID.randomUUID().toString();
    }

    private void verifyProofWithX5c(String jwtString, JWSHeader header, SignedJWT signedJWT) throws OID4VCIException {
        try {
            List<com.nimbusds.jose.util.Base64> x5c = header.getX509CertChain();
            CertificateFactory certFactory = CertificateFactory.getInstance("X.509");
            List<X509Certificate> certificates = new ArrayList<>();

            for (com.nimbusds.jose.util.Base64 certBase64 : x5c) {
                byte[] certBytes = certBase64.decode();
                certificates.add((X509Certificate) certFactory.generateCertificate(new ByteArrayInputStream(certBytes)));
            }

            // 1. Chain Validation (including Root CA)
            X509Certificate rootCert = null;
            String rootCaFileName = issuerProperties.getRootCaFileName() != null ? issuerProperties.getRootCaFileName() : "rootCA.crt";
            Path rootCaPath = Paths.get(issuerProperties.getDataDir(), rootCaFileName);
            try (InputStream is = Files.newInputStream(rootCaPath)) {
                rootCert = (X509Certificate) certFactory.generateCertificate(is);
            } catch (Exception e) {
                 throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_PROOF_INVALID, "Failed to load Root CA for verification from: " + rootCaPath);
            }

            for (int i = 0; i < certificates.size(); i++) {
                X509Certificate cert = certificates.get(i);
                cert.checkValidity(); // Check dates

                if (i < certificates.size() - 1) {
                    X509Certificate issuerCert = certificates.get(i + 1);
                    cert.verify(issuerCert.getPublicKey()); // Verify signature against issuer
                } else {
                    // Last cert in x5c, verify against Root CA
                    try {
                        cert.verify(rootCert.getPublicKey());
                    } catch (Exception e) {
                         // Check if it IS the root (self-signed handling if x5c included root)
                         if (!Arrays.equals(cert.getEncoded(), rootCert.getEncoded())) {
                             throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_PROOF_INVALID, "Certificate chain not trusted by local Root CA");
                         }
                    }
                }
            }
            logger.info("x5c chain verification successful");

            // 2. Verify Signature using the leaf certificate's public key
            X509Certificate leafCert = certificates.get(0);
            java.security.PublicKey publicKey = leafCert.getPublicKey();

            if (publicKey instanceof ECPublicKey) {
                try {
                    // Compress Public Key
                    ECPublicKey ecPublicKey = (ECPublicKey) publicKey;
                    java.security.spec.ECPoint w = ecPublicKey.getW();
                    BigInteger x = w.getAffineX();
                    BigInteger y = w.getAffineY();

                    byte[] xBytes = x.toByteArray();
                    if (xBytes.length > 32) {
                        byte[] tmp = new byte[32];
                        System.arraycopy(xBytes, xBytes.length - 32, tmp, 0, 32);
                        xBytes = tmp;
                    } else if (xBytes.length < 32) {
                        byte[] tmp = new byte[32];
                        System.arraycopy(xBytes, 0, tmp, 32 - xBytes.length, xBytes.length);
                        xBytes = tmp;
                    }

                    byte[] compressed = new byte[33];
                    compressed[0] = y.testBit(0) ? (byte) 0x03 : (byte) 0x02;
                    System.arraycopy(xBytes, 0, compressed, 1, 32);

                    String compressedPubKeyMultibase = MultiBaseUtils.encode(compressed, MultiBaseType.base64);

                    String signingInput = jwtString.substring(0, jwtString.lastIndexOf('.'));
                    String signature = signedJWT.getSignature().toString();

                    VerifyUtil.verifySignature(signingInput, signature, compressedPubKeyMultibase);
                } catch (Exception e) {
                    logger.error("Proof signature verification failed via KeyUtil: {}", e.getMessage());
                    throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_PROOF_INVALID, "Proof signature verification failed");
                }
            } else {
                throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_PROOF_INVALID, "Unsupported public key type in x5c leaf certificate");
            }

        } catch (OID4VCIException e) {
            throw e;
        } catch (Exception e) {
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_PROOF_INVALID, "x5c verification failed: " + e.getMessage(), e);
        }
    }
}
