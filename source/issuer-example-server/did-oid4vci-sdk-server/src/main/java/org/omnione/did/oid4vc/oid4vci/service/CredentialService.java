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

import org.omnione.did.oid4vc.formatter.oid4vci.generator.dto.IssuerKeyInfo;
import org.omnione.did.oid4vc.oid4vci.adapter.Oid4vcIssuer;
import org.omnione.did.oid4vc.oid4vci.dto.credential.*;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIErrorCode;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIException;
import org.omnione.did.oid4vc.oid4vci.property.IssuerProperties;
import org.omnione.did.oid4vc.oid4vci.dto.credentialoffer.*;
import org.omnione.did.oid4vc.oid4vci.api.dto.PreAuthorizeResponse;
import org.omnione.did.oid4vc.oid4vci.dto.metadata.IssuerMetadataResponse;
import org.omnione.did.oid4vc.oid4vci.dto.nonce.NonceResponse;
import org.omnione.did.oid4vc.oid4vci.dto.notification.NotificationRequest;
import org.omnione.did.oid4vc.oid4vci.registry.GeneratorRegistry;
import org.omnione.did.oid4vc.oid4vci.registry.StatusCredentialGeneratorRegistry;
import org.omnione.did.oid4vc.oid4vci.spi.CredentialConfigurationSource;
import org.omnione.did.oid4vc.oid4vci.spi.CredentialStatusAllocation;
import org.omnione.did.oid4vc.oid4vci.spi.CredentialStatusLifecycle;
import org.omnione.did.oid4vc.oid4vci.spi.ProofKeyResolver;
import org.omnione.did.oid4vc.oid4vci.spi.model.CredentialConfigurationDefinition;
import org.omnione.did.oid4vc.oid4vci.service.store.CNonceStore;
import org.omnione.did.oid4vc.oid4vci.service.store.CredentialOfferStore;
import org.omnione.did.oid4vc.oid4vci.service.store.SessionStore;
import org.omnione.did.oid4vc.oid4vci.util.Constants;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.EncryptionMethod;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWEAlgorithm;
import com.nimbusds.jose.JWEHeader;
import com.nimbusds.jose.JWEObject;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.Payload;
import com.nimbusds.jose.crypto.ECDSAVerifier;
import com.nimbusds.jose.crypto.ECDHEncrypter;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.SignedJWT;
import org.omnione.did.oid4vc.oid4vci.util.VerifyUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.*;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.interfaces.ECPublicKey;
import java.security.interfaces.RSAPublicKey;
import java.text.ParseException;
import java.util.*;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.omnione.did.crypto.util.MultiBaseUtils;
import org.omnione.did.crypto.enums.MultiBaseType;
import org.omnione.did.crypto.exception.CryptoException;
import java.math.BigInteger;

@Service
public class CredentialService {

    private static final Logger logger = LoggerFactory.getLogger(CredentialService.class);

    private final IssuerProperties issuerProperties;
    private final CredentialConfigurationSource credentialConfigurationSource;
    private final GeneratorRegistry generatorRegistry;
    private final StatusCredentialGeneratorRegistry statusGeneratorRegistry;
    private final UserDataProvider userDataProvider;
    private final KeyDataProvider keyDataProvider;
    private final SharedStateService sharedStateService;
    private final ObjectMapper objectMapper;
    private final CredentialIssuerFeignService credentialIssuerFeignService;
    private final CredentialOfferStore credentialOfferStore;
    private final SessionStore sessionStore;
    private final CNonceStore cNonceStore;
    private final Optional<CredentialStatusLifecycle> credentialStatusLifecycle;
    private Optional<ProofKeyResolver> proofKeyResolver = Optional.empty();

    public CredentialService(IssuerProperties issuerProperties,
                             CredentialConfigurationSource credentialConfigurationSource,
                             GeneratorRegistry generatorRegistry,
                             StatusCredentialGeneratorRegistry statusGeneratorRegistry,
                             UserDataProvider userDataProvider,
                             KeyDataProvider keyDataProvider,
                             SharedStateService sharedStateService,
                             ObjectMapper objectMapper,
                             CredentialIssuerFeignService credentialIssuerFeignService,
                             CredentialOfferStore credentialOfferStore,
                             SessionStore sessionStore,
                             CNonceStore cNonceStore,
                             Optional<CredentialStatusLifecycle> credentialStatusLifecycle) {
        this.issuerProperties = issuerProperties;
        this.credentialConfigurationSource = credentialConfigurationSource;
        this.generatorRegistry = generatorRegistry;
        this.statusGeneratorRegistry = statusGeneratorRegistry;
        this.userDataProvider = userDataProvider;
        this.keyDataProvider = keyDataProvider;
        this.sharedStateService = sharedStateService;
        this.objectMapper = objectMapper;
        this.credentialIssuerFeignService = credentialIssuerFeignService;
        this.credentialOfferStore = credentialOfferStore;
        this.sessionStore = sessionStore;
        this.cNonceStore = cNonceStore;
        this.credentialStatusLifecycle = credentialStatusLifecycle;
    }

    @Autowired(required = false)
    void setProofKeyResolver(ProofKeyResolver proofKeyResolver) {
        this.proofKeyResolver = Optional.ofNullable(proofKeyResolver);
    }

    public CredentialOfferResponse processCredentialOffer(String requestId, CredentialOfferRequest request, String configurationId) throws OID4VCIException {
        CredentialOfferResponse response = new CredentialOfferResponse();
        if (requestId.startsWith("p")) {
            PreAuthorizeResponse storedPreAuthorizeResponse = credentialOfferStore.consume(requestId);

            if (storedPreAuthorizeResponse == null) {
                throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_OFFER_NOT_FOUND, "Invalid or expired offer request.");
            }
            logger.info("Retrieved from session: requestId={}, preAuthorizedCode={}", requestId,
                    storedPreAuthorizeResponse.getPreAuthorizedCode());
            response = createCredentialOffer(request, storedPreAuthorizeResponse, Constants.PRE_AUTHORIZED_CODE_TYPE, configurationId);
        } else if (requestId.startsWith("a")) {
            response = createCredentialOffer(request, Constants.AUTHORIZATION_CODE_TYPE, configurationId);
        }
        return response;
    }

    public TestCredentialOfferResponse createTestCredentialOffer(String userId, String configurationId) throws OID4VCIException {
        logger.info("createCredentialOfferForTest request");
        PreAuthorizeResponse preAuthorizeResponse = credentialIssuerFeignService.getPreAuthorizedCode(userId);
        CredentialOfferRequest request = new CredentialOfferRequest();
        request.setUserId(userId);
        CredentialOfferResponse response = createCredentialOffer(request, preAuthorizeResponse,
                Constants.PRE_AUTHORIZED_CODE_TYPE, configurationId);
        TestCredentialOfferResponse testResponse = new TestCredentialOfferResponse();
        testResponse.setCredentialIssuer(response.getCredentialIssuer());
        testResponse.setGrants(response.getGrants());
        testResponse.setCredentialIssuer(response.getCredentialIssuer());
        if (preAuthorizeResponse != null)
            testResponse.setTxCode(preAuthorizeResponse.getUserPin());

        return testResponse;
    }

    public CredentialOfferResponse createCredentialOffer(CredentialOfferRequest request,
                                                         PreAuthorizeResponse preAuthorizeResponse,
                                                         String grantType,
                                                         String configurationIds) throws OID4VCIException {
        GrantsDto grantsDto = new GrantsDto();

        // Add Authorization Code Flow if requested
        if (Constants.AUTHORIZATION_CODE_TYPE.equals(grantType) || "authorization_code".equals(grantType)) {
            String issuerState = generateIssuerState();
            sessionStore.saveIssuerState(issuerState, request.getUserId());

            AuthorizationCodeGrantDto authCodeGrant = new AuthorizationCodeGrantDto();
            authCodeGrant.setIssuerState(issuerState);

            grantsDto.setAuthorizationCode(authCodeGrant);
        }

        // Add Pre-Authorized Code Flow if requested AND preAuthorizeResponse is provided
        if (("pre-authorized_code".equals(grantType) || Constants.PRE_AUTHORIZED_CODE_TYPE.equals(grantType)) 
                && preAuthorizeResponse != null) {
            String preAuthorizedCode = preAuthorizeResponse.getPreAuthorizedCode();
            String userPin = preAuthorizeResponse.getUserPin();

            sessionStore.savePreAuthorizedCode(preAuthorizedCode, request.getUserId());

            PreAuthorizedCodeGrantDto preAuthGrant = new PreAuthorizedCodeGrantDto();
            preAuthGrant.setPreAuthorizedCode(preAuthorizedCode);

            if (userPin != null && !userPin.isEmpty()) {
                TxCodeDto txCodeDto = new TxCodeDto();
                txCodeDto.setInputMode("numeric");
                txCodeDto.setLength(userPin.length());
                txCodeDto.setDescription("Please enter the PIN.");
                preAuthGrant.setTxCode(txCodeDto);
            }

            grantsDto.setPreAuthorizedCode(preAuthGrant);
        }

        CredentialOfferResponse response = new CredentialOfferResponse();
        response.setCredentialIssuer(getIssuerMetadata().getCredentialIssuer());
        response.setCredentialConfigurationIds(getConfigurationIds(configurationIds));

        response.setGrants(grantsDto);
        return response;
    }

    public CredentialOfferResponse createCredentialOffer(CredentialOfferRequest request, String grantType, String configurationId) throws OID4VCIException {
        if (!grantType.equals(Constants.AUTHORIZATION_CODE_TYPE)) {
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_GENERAL_INVALID_PARAMETER, "This method is only for authorization_code grant type");
        }
        return createCredentialOffer(request, null, grantType, configurationId);
    }

    private Set<String> getConfigurationIds(String configurationId) throws OID4VCIException {
        IssuerMetadataResponse metadata = getIssuerMetadata();
        Map<String, Object> configurationsSupported = metadata.getCredentialConfigurationsSupported();
        
        if (configurationsSupported == null || configurationsSupported.isEmpty()) {
            return Collections.emptySet();
        }

        if (configurationId != null || !configurationId.isEmpty()) {
            return Set.of(configurationId);
        }

        return configurationsSupported.keySet();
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

    public Object getDeferredCredential(String transactionId, Jwt accessToken) throws OID4VCIException {
        CredentialRequest request = sessionStore.consumeDeferredCredentialRequest(transactionId);
        if (request == null) {
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_ISSUE_DEFERRED_TRANSACTION_NOT_FOUND, "Invalid transaction_id");
        }
        return issueImmediateCredential(request, accessToken);
    }

    public NonceResponse handleNonce() {
        NonceResponse response = new NonceResponse();
        String cNonce = generateCNonce();
        response.setCNonce(cNonce);

        cNonceStore.save(cNonce);

        return response;
    }

    public void handleNotification(NotificationRequest request) {
        logger.info("Received notification: {}", request.getNotificationId());
        // todo: Figure out how to handle this
    }

    private Object issueImmediateCredential(CredentialRequest request, Jwt accessToken) throws OID4VCIException {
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

            CredentialConfigurationDefinition credentialConfigurationDefinition = resolveCredentialConfiguration(
                    credentialConfigurationId, credentialIdentifier);
            String credentialType = resolveCredentialType(credentialConfigurationDefinition, credentialIdentifier);

            logger.info("Resolved credential config: configId={}, format={}, credentialType={}",
                    credentialConfigurationDefinition.configId(),
                    credentialConfigurationDefinition.format(),
                    credentialType);

            List<Map<String, Object>> proofJwks = new ArrayList<>();
            String subjectDid = null;
            String verifiedNonce = null;

            if (request.getProofs() != null) {
                Proofs proofs = request.getProofs();
                boolean hasDiVp = proofs.getDiVp() != null && !proofs.getDiVp().isEmpty();
                boolean hasJwt = proofs.getJwt() != null && !proofs.getJwt().isEmpty();
                boolean hasAttestation = proofs.getAttestation() != null && !proofs.getAttestation().isEmpty();

                int proofCount = (hasDiVp ? 1 : 0) + (hasJwt ? 1 : 0) + (hasAttestation ? 1 : 0);

                if (proofCount == 0) {
                    throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_PROOF_MISSING, "The 'proofs' object is empty.");
                }
                if (proofCount > 1) {
                    throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_PROOF_INVALID,
                            "Multiple proof types detected. Provide only one of 'di_vp', 'jwt', or 'attestation'.");
                }

                if (hasJwt) {
                    for (String jwtStr : proofs.getJwt()) {
                        SignedJWT signedJWT = SignedJWT.parse(jwtStr);

                        Map<String, Object> proofJwk = null;
                        String proofSubjectDid = null;
                        String proofKeyId = signedJWT.getHeader().getKeyID();
                        int proofKeyReferenceCount = (proofKeyId == null ? 0 : 1)
                                + (signedJWT.getHeader().getJWK() == null ? 0 : 1)
                                + (signedJWT.getHeader().getX509CertChain() == null
                                        || signedJWT.getHeader().getX509CertChain().isEmpty() ? 0 : 1);
                        if (proofKeyReferenceCount != 1) {
                            throw new OID4VCIException(
                                    OID4VCIErrorCode.ERR_CODE_PROOF_INVALID,
                                    "Exactly one of 'kid', 'jwk', or 'x5c' must identify the proof key.");
                        }
                        if (proofKeyId != null) {
                            ProofKeyResolver.ResolvedProofKey resolved = proofKeyResolver
                                    .orElseThrow(() -> new OID4VCIException(
                                            OID4VCIErrorCode.ERR_CODE_PROOF_INVALID,
                                            "No proof key resolver is configured for 'kid'."))
                                    .resolve(proofKeyId);
                            proofSubjectDid = resolved.subjectDid();
                            proofJwk = resolved.publicJwk();
                        } else if (signedJWT.getHeader().getJWK() != null) {
                            proofJwk = signedJWT.getHeader().getJWK().toJSONObject();
                        }
                        if (proofSubjectDid != null) {
                            if (subjectDid != null && !subjectDid.equals(proofSubjectDid)) {
                                throw new OID4VCIException(
                                        OID4VCIErrorCode.ERR_CODE_PROOF_INVALID,
                                        "All proof JWTs must use the same holder DID.");
                            }
                            subjectDid = proofSubjectDid;
                        }
                        
                        // Preserve the verified Holder key for credential key binding.
                        if (proofJwk != null) {
                            logger.info("Resolved JWK for proof header key");
                            proofJwks.add(proofJwk);
                        }

                        String nonceFromProof = signedJWT.getJWTClaimsSet().getStringClaim("nonce");
                        if (nonceFromProof != null && !nonceFromProof.isEmpty()) {
                            logger.info("Nonce from proof JWT: {}", nonceFromProof);
                            if (verifiedNonce != null && verifiedNonce.equals(nonceFromProof)) {
                                logger.info("c_nonce already verified in current request: {}", nonceFromProof);
                            } else if (cNonceStore.contains(nonceFromProof)) {
                                logger.info("c_nonce verification successful: {}", nonceFromProof);
                                verifiedNonce = nonceFromProof;
                            } else {
                                logger.warn("c_nonce verification failed for proof nonce: {}", nonceFromProof);
                                throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_PROOF_INVALID_NONCE, "c_nonce verification failed.");
                            }
                        }

                        handleJwtSignatureVerification(jwtStr, signedJWT, proofJwk);
                    }
                }
                else if (hasDiVp) {
                    for (String vpStr : proofs.getDiVp()) {
                        // TODO: VP 파싱 로직에서 challenge 추출 필요
                        // String challengeFromProof = parseChallengeFromVp(vpStr); 
                        String challengeFromProof = null; // 임시

                        if (challengeFromProof != null && !challengeFromProof.isEmpty()) {
                            if (cNonceStore.contains(challengeFromProof)) {
                                logger.info("c_nonce(challenge) verification successful. Removing from store: {}", challengeFromProof);
                                cNonceStore.remove(challengeFromProof);
                            } else {
                                throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_PROOF_INVALID_NONCE, "c_nonce verification failed.");
                            }
                        }
                        // TODO: VP 서명 검증 호출 (domain 필드 검증 포함)
                    }
                }
                else if (hasAttestation) {
                    for (String attStr : proofs.getAttestation()) {
                        SignedJWT attestationJWT = SignedJWT.parse(attStr);

                        // c_nonce 검증 (Attestation은 JWT 형식이므로 'nonce' 파라미터 사용)
                        String nonceFromAtt = attestationJWT.getJWTClaimsSet().getStringClaim("nonce");
                        if (nonceFromAtt != null && !nonceFromAtt.isEmpty()) {
                            if (cNonceStore.contains(nonceFromAtt)) {
                                logger.info("c_nonce(attestation) verification successful. Removing from store: {}", nonceFromAtt);
                                cNonceStore.remove(nonceFromAtt);
                            } else {
                                logger.info("c_nonce(attestation) not found in store. Skipping validation.");
                            }
                        }
                        // TODO: Attestation 서명 및 alg 검증 호출
                    }
                }
            } else {
                logger.info("No proofs provided. Skipping proof validation.");
            }

            // Extract User ID from Access Token
            String userId = accessToken.getSubject();
            if (userId == null) {
                throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_ISSUE_USER_NOT_FOUND, "User ID (sub) is missing from the access token.");
            }

            if (isStatusEnabledFormat(credentialConfigurationDefinition.format())
                    && (subjectDid == null || subjectDid.isBlank())) {
                throw new OID4VCIException(
                        OID4VCIErrorCode.ERR_CODE_PROOF_INVALID,
                        "A DID 'kid' is required for status-enabled credentials.");
            }
            if (verifiedNonce != null) {
                logger.info("Consuming verified c_nonce after proof and holder validation");
                if (!cNonceStore.consume(verifiedNonce)) {
                    throw new OID4VCIException(
                            OID4VCIErrorCode.ERR_CODE_PROOF_INVALID_NONCE,
                            "c_nonce was already consumed or expired.");
                }
            }

            CredentialResponse response = new CredentialResponse();
            List<Credential> credentialList = new ArrayList<>();

            if (credentialType != null) {
                List<Map<String, Object>> jwksToIssue = proofJwks.isEmpty()
                        ? Collections.singletonList(null)
                        : proofJwks;

                for (Map<String, Object> proofJwk : jwksToIssue) {
                    Map<String, Object> claims = new LinkedHashMap<>(
                            userDataProvider.getUserClaims(userId, credentialType));
                    IssuerKeyInfo keyInfo = keyDataProvider.getKeyInfo(userId, credentialType);

                    Optional<CredentialStatusAllocation> statusAllocation =
                            allocateCredentialStatus(userId, subjectDid,
                                    credentialConfigurationDefinition);

                    if (proofJwk != null) {
                        keyInfo.setProofJwk(proofJwk);
                    }

                    Object rawCredential;
                    try {
                        String format = credentialConfigurationDefinition.format();
                        Oid4vcIssuer protocolIssuer = new Oid4vcIssuer(
                                generatorRegistry.getByFormat(format),
                                credentialConfigurationDefinition.identifiers());
                        rawCredential = statusAllocation.isPresent()
                                ? protocolIssuer.issueCredential(
                                        claims, keyInfo, statusAllocation.orElseThrow())
                                : protocolIssuer.issueCredential(claims, keyInfo);
                        if (statusAllocation.isPresent()) {
                            CredentialStatusAllocation allocation = statusAllocation.orElseThrow();
                            if (credentialConfigurationDefinition.format().startsWith("dc+sd-jwt")) {
                                verifySignedSdJwtStatus(rawCredential, allocation);
                            }
                            credentialStatusLifecycle.orElseThrow()
                                    .markIssued(allocation.issuanceId(), rawCredential);
                        }
                    } catch (Exception issuanceFailure) {
                        logger.error("mdoc credential generation failed", issuanceFailure);
                        markStatusIssuanceFailed(statusAllocation, issuanceFailure);
                        if (issuanceFailure instanceof OID4VCIException oid4vciException) {
                            throw oid4vciException;
                        }
                        throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_ISSUE_GENERATE_FAILED,
                                "Credential generation failed.", issuanceFailure);
                    }

                    Credential credential = new Credential();
                    credential.setCredential(rawCredential);
                    credentialList.add(credential);
                }
            }

            response.setCredentials(credentialList);

            return encryptCredentialResponseIfRequired(response, request.getCredentialResponseEncryption());

        } catch (ParseException e) {
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_PROOF_PARSE_FAILED, "Failed to parse proof JWT", e);
        }
    }

    private Optional<CredentialStatusAllocation> allocateCredentialStatus(
            String userId,
            String subjectDid,
            CredentialConfigurationDefinition definition) throws OID4VCIException {
        if (!definition.format().startsWith("dc+sd-jwt")
                && !definition.format().startsWith("mso_mdoc")) {
            return Optional.empty();
        }
        if (credentialStatusLifecycle.isEmpty()) {
            return Optional.empty();
        }
        return credentialStatusLifecycle.orElseThrow().allocate(
                userId, subjectDid, definition.configId(), definition.format());
    }

    private boolean isStatusEnabledFormat(String format) {
        return format != null && (format.startsWith("dc+sd-jwt")
                || format.startsWith("mso_mdoc"));
    }

    private void markStatusIssuanceFailed(
            Optional<CredentialStatusAllocation> allocation,
            Exception issuanceFailure) {
        if (allocation.isEmpty()) {
            return;
        }
        try {
            credentialStatusLifecycle.orElseThrow().markFailed(
                    allocation.orElseThrow().issuanceId(),
                    OID4VCIErrorCode.ERR_CODE_ISSUE_GENERATE_FAILED.getCode(),
                    issuanceFailure.getMessage());
        } catch (Exception stateFailure) {
            issuanceFailure.addSuppressed(stateFailure);
            logger.error("Failed to mark credential issuance as FAILED: issuanceId={}",
                    allocation.orElseThrow().issuanceId(), stateFailure);
        }
    }

    @SuppressWarnings("unchecked")
    private void verifySignedSdJwtStatus(
            Object credential,
            CredentialStatusAllocation allocation) throws OID4VCIException {
        try {
            String issuerSignedJwt = String.valueOf(credential).split("~", 2)[0];
            Map<String, Object> status = SignedJWT.parse(issuerSignedJwt)
                    .getJWTClaimsSet().getJSONObjectClaim("status");
            Map<String, Object> statusList = status == null
                    ? null : (Map<String, Object>) status.get("status_list");
            Number index = statusList == null ? null : (Number) statusList.get("idx");
            if (statusList == null
                    || !allocation.uri().equals(statusList.get("uri"))
                    || index == null
                    || index.longValue() != allocation.index()) {
                throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_ISSUE_GENERATE_FAILED,
                        "SD-JWT status claim is missing from the issuer-signed payload.");
            }
        } catch (ParseException | ClassCastException e) {
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_ISSUE_GENERATE_FAILED,
                    "Failed to verify the issuer-signed SD-JWT status claim.", e);
        }
    }

    private Object encryptCredentialResponseIfRequired(CredentialResponse response,
                                                       CredentialRequest.CredentialResponseEncryption requestEncryption)
            throws OID4VCIException {
        IssuerMetadataResponse.CredentialResponseEncryption issuerEncryption =
                getIssuerMetadata().getCredentialResponseEncryption();

        if (issuerEncryption == null || !issuerEncryption.isEncryptionRequired()) {
            return response;
        }

        if (requestEncryption == null || requestEncryption.getJwk() == null || requestEncryption.getJwk().isEmpty()) {
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_ISSUE_INVALID_REQUEST,
                    "credential_response_encryption.jwk is required by issuer metadata.");
        }

        String alg = resolveEncryptionAlgorithm(requestEncryption, issuerEncryption);
        String enc = resolveEncryptionMethod(requestEncryption, issuerEncryption);

        try {
            String responseJson = objectMapper.writeValueAsString(response);
            return encryptAsJwe(responseJson, requestEncryption.getJwk(), alg, enc);
        } catch (IOException e) {
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_ISSUE_GENERATE_FAILED,
                    "Failed to serialize credential response for encryption.", e);
        }
    }

    private String resolveEncryptionAlgorithm(CredentialRequest.CredentialResponseEncryption requestEncryption,
                                              IssuerMetadataResponse.CredentialResponseEncryption issuerEncryption)
            throws OID4VCIException {
        Object jwkAlg = requestEncryption.getJwk().get("alg");
        String requestedAlg = firstNonBlank(requestEncryption.getAlg(), jwkAlg instanceof String ? (String) jwkAlg : null);
        List<String> supportedAlgorithms = issuerEncryption.getAlgValuesSupported();

        if (requestedAlg == null) {
            requestedAlg = chooseSupportedValue(supportedAlgorithms, List.of("ECDH-ES+A256KW", "ECDH-ES"));
        }

        if (!isSupported(requestedAlg, supportedAlgorithms)) {
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_ISSUE_INVALID_REQUEST,
                    "Unsupported credential response encryption alg: " + requestedAlg);
        }
        if (!"ECDH-ES".equals(requestedAlg) && !"ECDH-ES+A256KW".equals(requestedAlg)) {
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_ISSUE_INVALID_REQUEST,
                    "Only ECDH-ES and ECDH-ES+A256KW are supported for credential response encryption.");
        }
        return requestedAlg;
    }

    private String resolveEncryptionMethod(CredentialRequest.CredentialResponseEncryption requestEncryption,
                                           IssuerMetadataResponse.CredentialResponseEncryption issuerEncryption)
            throws OID4VCIException {
        String requestedEnc = firstNonBlank(requestEncryption.getEnc(), "A256GCM");
        List<String> supportedMethods = issuerEncryption.getEncValuesSupported();

        if (!isSupported(requestedEnc, supportedMethods)) {
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_ISSUE_INVALID_REQUEST,
                    "Unsupported credential response encryption enc: " + requestedEnc);
        }
        if (!"A256GCM".equals(requestedEnc)) {
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_ISSUE_INVALID_REQUEST,
                    "Only A256GCM is supported for credential response encryption.");
        }
        return requestedEnc;
    }

    private String encryptAsJwe(String payload, Map<String, Object> recipientJwk, String alg, String enc)
            throws OID4VCIException {
        try {
            JWK jwk = JWK.parse(recipientJwk);
            if (!(jwk instanceof ECKey ecKey)) {
                throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_ISSUE_INVALID_REQUEST,
                        "credential_response_encryption.jwk must be an EC public key.");
            }

            JWEAlgorithm jweAlgorithm = JWEAlgorithm.parse(alg);
            EncryptionMethod encryptionMethod = EncryptionMethod.parse(enc);
            JWEHeader.Builder headerBuilder = new JWEHeader.Builder(jweAlgorithm, encryptionMethod);

            if (ecKey.getKeyID() != null && !ecKey.getKeyID().isBlank()) {
                headerBuilder.keyID(ecKey.getKeyID());
            }

            JWEObject jweObject = new JWEObject(headerBuilder.build(), new Payload(payload));
            jweObject.encrypt(new ECDHEncrypter(ecKey));
            return jweObject.serialize();
        } catch (ParseException e) {
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_ISSUE_INVALID_REQUEST,
                    "Invalid credential_response_encryption.jwk.", e);
        } catch (JOSEException e) {
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_ISSUE_GENERATE_FAILED,
                    "Failed to encrypt credential response as JWE.", e);
        }
    }

    private boolean isSupported(String requestedValue, List<String> supportedValues) {
        return requestedValue != null
                && (supportedValues == null || supportedValues.isEmpty() || supportedValues.contains(requestedValue));
    }

    private String chooseSupportedValue(List<String> supportedValues, List<String> preferredValues) {
        if (supportedValues == null || supportedValues.isEmpty()) {
            return preferredValues.get(0);
        }
        return preferredValues.stream()
                .filter(supportedValues::contains)
                .findFirst()
                .orElse(supportedValues.get(0));
    }

    private String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private CredentialConfigurationDefinition resolveCredentialConfiguration(String credentialConfigurationId,
                                                                            String credentialIdentifier) throws OID4VCIException {
        Optional<CredentialConfigurationDefinition> resolved = Optional.empty();

        if (credentialConfigurationId != null && !credentialConfigurationId.isBlank()) {
            resolved = credentialConfigurationSource.findByConfigId(credentialConfigurationId);
            if (resolved.isEmpty()) {
                throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_ISSUE_CREDENTIAL_NOT_FOUND,
                        "Credential configuration not found: " + credentialConfigurationId);
            }
        } else if (credentialIdentifier != null && !credentialIdentifier.isBlank()) {
            resolved = credentialConfigurationSource.findByIdentifier(credentialIdentifier);
            if (resolved.isEmpty()) {
                throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_ISSUE_UNSUPPORTED_FORMAT,
                        "No credential configuration found for identifier: " + credentialIdentifier);
            }
        }

        return resolved.orElseThrow(() ->
                new OID4VCIException(OID4VCIErrorCode.ERR_CODE_GENERAL_INVALID_PARAMETER,
                        "Unable to resolve credential configuration."));
    }

    private String resolveCredentialType(CredentialConfigurationDefinition definition, String requestedIdentifier)
            throws OID4VCIException {
        if (requestedIdentifier != null && !requestedIdentifier.isBlank()) {
            return requestedIdentifier;
        }

        if (definition.identifiers() != null && !definition.identifiers().isEmpty()) {
            return definition.identifiers().iterator().next();
        }

        throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_GENERAL_INVALID_PARAMETER,
                "No credential identifier is configured for: " + definition.configId());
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

    private void handleJwtSignatureVerification(
            String jwt, SignedJWT signedJWT, Map<String, Object> proofJwk)
            throws OID4VCIException {
        JWSHeader header = signedJWT.getHeader();
        if (header.getX509CertChain() != null && !header.getX509CertChain().isEmpty()) {
            verifyProofWithX5c(jwt, header, signedJWT);
        } else if (proofJwk != null) {
            verifyProofWithJwk(signedJWT, proofJwk);
        } else {
            throw new OID4VCIException(
                    OID4VCIErrorCode.ERR_CODE_PROOF_INVALID,
                    "The proof JWT does not identify a verification key.");
        }
    }

    private void verifyProofWithJwk(SignedJWT signedJwt, Map<String, Object> proofJwk)
            throws OID4VCIException {
        try {
            JWK jwk = JWK.parse(proofJwk);
            JWSVerifier verifier;
            if (jwk instanceof ECKey ecKey) {
                verifier = new ECDSAVerifier(ecKey.toECPublicKey());
            } else if (jwk instanceof RSAKey rsaKey) {
                verifier = new RSASSAVerifier(rsaKey.toRSAPublicKey());
            } else {
                throw new OID4VCIException(
                        OID4VCIErrorCode.ERR_CODE_JWS_UNSUPPORTED_ALGORITHM,
                        "Unsupported proof key type.");
            }
            if (!signedJwt.verify(verifier)) {
                throw new OID4VCIException(
                        OID4VCIErrorCode.ERR_CODE_JWS_VERIFY_FAILED,
                        "Proof JWT signature verification failed.");
            }
        } catch (OID4VCIException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new OID4VCIException(
                    OID4VCIErrorCode.ERR_CODE_JWS_VERIFY_FAILED,
                    "Proof JWT signature verification failed.", exception);
        }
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

            // Chain Validation (including Root CA)
            X509Certificate rootCert = null;
            String rootCaFileName = issuerProperties.getRootCaFileName() != null ? issuerProperties.getRootCaFileName() : "rootCA.crt";
            Path rootCaPath = Paths.get(issuerProperties.getDataDir(), rootCaFileName);
            try (InputStream is = Files.newInputStream(rootCaPath)) {
                rootCert = (X509Certificate) certFactory.generateCertificate(is);
            } catch (IOException e) {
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
                    } catch (InvalidKeyException | CertificateException | NoSuchAlgorithmException |
                             NoSuchProviderException | SignatureException e) {
                         // Check if it IS the root (self-signed handling if x5c included root)
                         if (!Arrays.equals(cert.getEncoded(), rootCert.getEncoded())) {
                             throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_PROOF_INVALID, "Certificate chain not trusted by local Root CA");
                         }
                    }
                }
            }
            logger.info("x5c chain verification successful");

            // Verify Signature using the leaf certificate's public key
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

                    String signingInput = jwtString.substring(0, jwtString.lastIndexOf('.'));
                    String signature = signedJWT.getSignature().toString();

                    VerifyUtil.verify(signingInput, signature, compressed);
                } catch (Exception e) {
                    logger.error("Proof signature verification failed via SignatureUtil: {}", e.getMessage());
                    throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_PROOF_INVALID, "Proof signature verification failed: " + e.getMessage());
                }
            } else {
                throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_PROOF_INVALID, "Unsupported public key type in x5c leaf certificate");
            }

        } catch (NullPointerException | CertificateException | NoSuchAlgorithmException | InvalidKeyException |
                 NoSuchProviderException | SignatureException e) {
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_PROOF_INVALID, "x5c verification failed: " + e.getMessage(), e);
        }
    }
}
