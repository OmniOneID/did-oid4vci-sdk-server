/*
 * Copyright 2026 OmniOne.
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.status.generator;

import org.bouncycastle.util.encoders.Base64;
import org.omnione.did.oid4vc.formatter.oid4vci.generator.VcGenerator;
import org.omnione.did.oid4vc.formatter.oid4vci.generator.dto.IssuerKeyInfo;
import org.omnione.did.oid4vc.formatter.util.KeyUtil;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIErrorCode;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIException;
import org.omnione.did.oid4vc.oid4vci.spi.CredentialStatusAllocation;
import org.omnione.did.oid4vc.oid4vci.spi.SdJwtStatusCredentialGenerator;
import org.omnione.did.sdjwt.core.oid4vci.OID4VCIssuer;
import org.omnione.did.sdjwt.crypto.JWSSigner;
import org.omnione.did.sdjwt.crypto.impl.ECDSASigner;
import org.omnione.did.sdjwt.crypto.impl.RSASSASigner;
import org.omnione.did.sdjwt.datamodel.DisclosureFrame;
import org.omnione.did.sdjwt.exception.SDJWTException;
import org.springframework.stereotype.Component;

import java.security.PrivateKey;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.RSAPrivateKey;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Generates SD-JWT credentials whose status reference remains issuer-signed and undisclosed.
 */
@Component
public class SdJwtStatusCredentialGeneratorAdapter implements SdJwtStatusCredentialGenerator {

    private static final String SD_JWT = "dc+sd-jwt";
    private static final String SD_JWT_DID = "dc+sd-jwt-did";
    private static final String SD_JWT_CERT = "dc+sd-jwt-cert";

    @Override
    public Set<String> supportedFormats() {
        return Set.of(SD_JWT, SD_JWT_DID, SD_JWT_CERT);
    }

    @Override
    public Object generate(
            String format,
            VcGenerator delegate,
            Map<String, Object> claims,
            IssuerKeyInfo keyInfo,
            CredentialStatusAllocation allocation) throws OID4VCIException {
        try {
            Map<String, Object> issuanceClaims = new LinkedHashMap<>(claims);
            issuanceClaims.put("status", Map.of("status_list", Map.of(
                    "uri", allocation.uri(), "idx", allocation.index())));
            DisclosureFrame disclosureFrame = new DisclosureFrame();
            issuanceClaims.keySet().stream()
                    .filter(claimName -> !"status".equals(claimName))
                    .forEach(disclosureFrame::addSdField);

            OID4VCIssuer issuer = createIssuer(format, keyInfo);
            String credential;
            if (keyInfo.getProofJwk() != null) {
                credential = issuer.issueCredential(keyInfo.getCredentialSchemaUrl(),
                        issuanceClaims, disclosureFrame, keyInfo.getProofJwk());
            } else {
                List<String> holderX5c = keyInfo.getHolderX5c();
                if (holderX5c == null || holderX5c.isEmpty()) {
                    throw new SDJWTException("Holder binding JWK or X5C is required");
                }
                credential = issuer.issueCredential(keyInfo.getCredentialSchemaUrl(),
                        issuanceClaims, disclosureFrame, holderX5c);
            }
            return ensureDidHeader(format, credential, keyInfo);
        } catch (Exception e) {
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_ISSUE_GENERATE_FAILED,
                    "Failed to generate SD-JWT with an issuer-signed status claim.", e);
        }
    }

    private OID4VCIssuer createIssuer(String format, IssuerKeyInfo keyInfo) {
        if (!supportedFormats().contains(format)) {
            throw new SDJWTException("Unsupported SD-JWT format: " + format);
        }
        if (keyInfo.getCompactSigner() != null) {
            org.omnione.did.sdjwt.core.oid4vci.CompactSigner signer = (keyId, hash) -> {
                try {
                    return keyInfo.getCompactSigner().sign(keyId, hash);
                } catch (Exception e) {
                    throw new SDJWTException("SD-JWT signing failed", e);
                }
            };
            if (SD_JWT_DID.equals(format)) {
                return new OID4VCIssuer(
                        signer, keyInfo.getIssuerKid(), keyInfo.getIssuerKeyAlgorithm());
            }
            String keyId = keyInfo.getIssuerKid().substring(
                    keyInfo.getIssuerKid().lastIndexOf('#') + 1);
            return new OID4VCIssuer(signer, keyId, keyInfo.getIssuerKeyAlgorithm(),
                    pureDid(keyInfo.getIssuerKid()), keyInfo.getX5cList());
        }
        PrivateKey privateKey = KeyUtil.getPrivateKeyObject(Base64.decode(keyInfo.getPrivateKey()));
        if (SD_JWT_DID.equals(format)) {
            return new OID4VCIssuer(privateKey, keyInfo.getIssuerKid());
        }
        return new OID4VCIssuer(privateKey, pureDid(keyInfo.getIssuerKid()), keyInfo.getX5cList());
    }

    private String pureDid(String issuerKid) {
        return issuerKid.split("[?#]", 2)[0];
    }

    /**
     * The bundled SD-JWT 3.0.0 artifact always writes {@code typ=dc+sd-jwt}, including for its
     * DID constructor. Re-sign only the issuer JWT with the DID-specific header while preserving
     * its payload and disclosures. Remove this compatibility step when the corrected artifact,
     * which selects the type from kid/x5c, is bundled.
     */
    private String ensureDidHeader(String format, String credential, IssuerKeyInfo keyInfo) {
        if (!SD_JWT_DID.equals(format)) {
            return credential;
        }

        int disclosureStart = credential.indexOf('~');
        String issuerJwt = disclosureStart < 0 ? credential : credential.substring(0, disclosureStart);
        String disclosures = disclosureStart < 0 ? "" : credential.substring(disclosureStart);
        org.omnione.did.sdjwt.crypto.SignedJWT original =
                org.omnione.did.sdjwt.crypto.SignedJWT.parse(issuerJwt);
        Map<String, Object> header = new LinkedHashMap<>(original.getHeader());
        header.put("typ", SD_JWT_DID);
        header.put("kid", keyInfo.getIssuerKid());
        header.remove("x5c");

        org.omnione.did.sdjwt.crypto.SignedJWT corrected =
                new org.omnione.did.sdjwt.crypto.SignedJWT(header, original.getJWTClaimsSet());
        corrected.sign(createSigner(keyInfo));
        return corrected.serialize() + disclosures;
    }

    private JWSSigner createSigner(IssuerKeyInfo keyInfo) {
        if (keyInfo.getCompactSigner() != null) {
            org.omnione.did.sdjwt.core.oid4vci.CompactSigner signer = (keyId, hash) -> {
                try {
                    return keyInfo.getCompactSigner().sign(keyId, hash);
                } catch (Exception e) {
                    throw new SDJWTException("SD-JWT signing failed", e);
                }
            };
            String keyId = keyInfo.getIssuerKid().substring(
                    keyInfo.getIssuerKid().lastIndexOf('#') + 1);
            return new ECDSASigner(signer, keyId);
        }

        PrivateKey privateKey = KeyUtil.getPrivateKeyObject(Base64.decode(keyInfo.getPrivateKey()));
        if (privateKey instanceof ECPrivateKey ecPrivateKey) {
            return new ECDSASigner(ecPrivateKey);
        }
        if (privateKey instanceof RSAPrivateKey rsaPrivateKey) {
            return new RSASSASigner(rsaPrivateKey);
        }
        throw new SDJWTException("Unsupported private key type");
    }
}
