/*
 * Copyright 2026 OmniOne.
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.status.generator;

import com.upokecenter.cbor.CBORObject;
import org.bouncycastle.util.encoders.Base64;
import org.omnione.did.mdoc.datamodel.IssuerSignedDocument;
import org.omnione.did.oid4vc.formatter.oid4vci.generator.VcGenerator;
import org.omnione.did.oid4vc.formatter.oid4vci.generator.dto.IssuerKeyInfo;
import org.omnione.did.oid4vc.formatter.util.KeyUtil;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIErrorCode;
import org.omnione.did.oid4vc.oid4vci.exception.OID4VCIException;
import org.omnione.did.oid4vc.oid4vci.spi.CredentialStatusAllocation;
import org.omnione.did.oid4vc.oid4vci.spi.MdocStatusCredentialGenerator;
import org.springframework.stereotype.Component;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Compatibility adapter for formatter 3.0.0, whose package-private MsoBuilder has no public
 * extension API. This reflective bridge is isolated here until the formatter exposes an MSO
 * extension input; replace it without changing the SDK issuance flow when that API is available.
 * TODO(formatter-mso-extension): replace reflection with the public extension API tracked in
 * issuer-example-server/MDOC_STATUS_TECHNICAL_VERIFICATION.md.
 */
@Component
public class MdocStatusCredentialGeneratorAdapter implements MdocStatusCredentialGenerator {

    private static final String MDOC_PACKAGE = "org.omnione.did.mdoc.core.oid4vci.";
    private static final String MDOC = "mso_mdoc";
    private static final String MDOC_DID = "mso_mdoc-did";

    @Override
    public Set<String> supportedFormats() {
        return Set.of(MDOC, MDOC_DID);
    }

    @Override
    public Object generate(
            String format,
            VcGenerator delegate,
            Map<String, Object> claims,
            IssuerKeyInfo keyInfo,
            CredentialStatusAllocation allocation) throws OID4VCIException {
        try {
            Class<?> profileClass = Class.forName(MDOC_PACKAGE + "DocumentProfile");
            Object profile = invokeStatic(profileClass, "fromCredentialType",
                    new Class<?>[]{String.class}, keyInfo.getCredentialSchemaUrl());
            CBORObject deviceKeyInfo = createDeviceKeyInfo(keyInfo);

            Class<?> builderClass = Class.forName(MDOC_PACKAGE + "MsoBuilder");
            Constructor<?> constructor = builderClass.getDeclaredConstructor();
            constructor.setAccessible(true);
            Object builder = constructor.newInstance();
            Method prepare = accessible(builderClass.getDeclaredMethod(
                    "prepare", profileClass, Map.class, CBORObject.class));
            IssuerSignedDocument document = (IssuerSignedDocument) prepare.invoke(
                    builder, profile, claims, deviceKeyInfo);

            document.setTaggedMsoBytes(addStatus(document.getTaggedMsoBytes(), allocation));
            Object issuerAuthSigner = createIssuerAuthSigner(format, keyInfo);
            Method sign = accessible(issuerAuthSigner.getClass().getInterfaces()[0]
                    .getDeclaredMethod("sign", byte[].class));
            CBORObject issuerAuth = (CBORObject) sign.invoke(
                    issuerAuthSigner, (Object) document.getTaggedMsoBytes());

            String namespace = (String) accessible(profileClass.getDeclaredMethod("namespace"))
                    .invoke(profile);
            Method finalizeIssuerSigned = accessible(builderClass.getDeclaredMethod(
                    "finalizeIssuerSigned", String.class, List.class, CBORObject.class));
            return finalizeIssuerSigned.invoke(builder, namespace,
                    document.getIssuerSignedItems(), issuerAuth);
        } catch (ReflectiveOperationException | RuntimeException e) {
            Throwable cause = e instanceof InvocationTargetException invocation
                    ? invocation.getTargetException() : e;
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_ISSUE_GENERATE_FAILED,
                    "Failed to generate mdoc with an issuer-signed status reference.", cause);
        }
    }

    private CBORObject createDeviceKeyInfo(IssuerKeyInfo keyInfo) throws ReflectiveOperationException {
        Class<?> factory = Class.forName(MDOC_PACKAGE + "DeviceKeyInfoFactory");
        if (keyInfo.getProofJwk() != null) {
            return (CBORObject) invokeStatic(factory, "fromJwk",
                    new Class<?>[]{Map.class}, keyInfo.getProofJwk());
        }
        byte[] compressed = Base64.decode(keyInfo.getPublicKey());
        PublicKey publicKey = KeyUtil.getPublicKeyObject(KeyUtil.unCompressPublicKey(compressed));
        return (CBORObject) invokeStatic(factory, "fromPublicKey",
                new Class<?>[]{PublicKey.class}, publicKey);
    }

    private Object createIssuerAuthSigner(String format, IssuerKeyInfo keyInfo)
            throws ReflectiveOperationException {
        if (!supportedFormats().contains(format)) {
            throw new IllegalArgumentException("Unsupported mdoc format: " + format);
        }

        Class<?> signers = Class.forName(MDOC_PACKAGE + "CoseIssuerAuthSigners");
        Class<?> compactSignerType = Class.forName(MDOC_PACKAGE + "CompactSigner");

        if (MDOC_DID.equals(format)) {
            Object compactSigner = createCompactSigner(compactSignerType, keyInfo);
            return invokeStatic(signers, "compactDid",
                    new Class<?>[]{compactSignerType, String.class, String.class, String.class},
                    compactSigner,
                    keyInfo.getIssuerKid(),
                    keyInfo.getIssuerKeyAlgorithm(),
                    keyInfo.getPublicKey());
        }

        if (keyInfo.getCompactSigner() != null) {
            Object compactSigner = createCompactSigner(compactSignerType, keyInfo);
            String keyId = keyInfo.getIssuerKid().substring(
                    keyInfo.getIssuerKid().lastIndexOf('#') + 1);
            return invokeStatic(signers, "compactX5c",
                    new Class<?>[]{compactSignerType, String.class, List.class},
                    compactSigner, keyId, keyInfo.getX5cList());
        }
        if (keyInfo.getPrivateKey() != null) {
            PrivateKey privateKey = KeyUtil.getPrivateKeyObject(Base64.decode(keyInfo.getPrivateKey()));
            return invokeStatic(signers, "privateKey",
                    new Class<?>[]{PrivateKey.class, List.class}, privateKey, keyInfo.getX5cList());
        }
        throw new IllegalArgumentException("CompactSigner or private key is required for mso_mdoc issuance");
    }

    private Object createCompactSigner(Class<?> compactSignerType, IssuerKeyInfo keyInfo) {
        if (keyInfo.getCompactSigner() == null) {
            throw new IllegalArgumentException("CompactSigner is required for mso_mdoc-did issuance");
        }
        return Proxy.newProxyInstance(
                compactSignerType.getClassLoader(), new Class<?>[]{compactSignerType},
                (proxy, method, arguments) -> keyInfo.getCompactSigner()
                        .sign((String) arguments[0], (byte[]) arguments[1]));
    }

    private byte[] addStatus(byte[] taggedMsoBytes, CredentialStatusAllocation allocation) {
        CBORObject tagged = CBORObject.DecodeFromBytes(taggedMsoBytes);
        CBORObject mso = CBORObject.DecodeFromBytes(tagged.GetByteString());
        CBORObject statusList = CBORObject.NewMap()
                .Add("uri", allocation.uri())
                .Add("idx", allocation.index());
        mso.Add("status", CBORObject.NewMap().Add("status_list", statusList));
        return CBORObject.FromObject(mso.EncodeToBytes()).WithTag(24).EncodeToBytes();
    }

    private Object invokeStatic(
            Class<?> type, String name, Class<?>[] parameterTypes, Object... arguments)
            throws ReflectiveOperationException {
        return accessible(type.getDeclaredMethod(name, parameterTypes)).invoke(null, arguments);
    }

    private <T extends java.lang.reflect.AccessibleObject> T accessible(T object) {
        object.setAccessible(true);
        return object;
    }
}
