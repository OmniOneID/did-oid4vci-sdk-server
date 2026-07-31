/*
 * Copyright 2026 OmniOne.
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.status.generator;

import COSE.Message;
import COSE.MessageTag;
import COSE.OneKey;
import COSE.Sign1Message;
import com.upokecenter.cbor.CBORObject;
import org.junit.jupiter.api.Test;
import org.omnione.did.oid4vc.formatter.oid4vci.generator.dto.IssuerKeyInfo;
import org.omnione.did.oid4vc.oid4vci.spi.CredentialStatusAllocation;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class MdocStatusCredentialGeneratorAdapterTest {

    @Test
    void embedsStatusInSignedMsoInsteadOfNamespace() throws Exception {
        KeyPairGenerator keyPairGenerator = KeyPairGenerator.getInstance("EC");
        keyPairGenerator.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair issuerKey = keyPairGenerator.generateKeyPair();
        KeyPair holderKey = keyPairGenerator.generateKeyPair();
        ECPublicKey holderPublicKey = (ECPublicKey) holderKey.getPublic();

        IssuerKeyInfo keyInfo = new IssuerKeyInfo();
        keyInfo.setPrivateKey(Base64.getEncoder().encodeToString(issuerKey.getPrivate().getEncoded()));
        keyInfo.setX5cList(List.of());
        keyInfo.setCredentialSchemaUrl("eu.europa.ec.eudi.pid.1");
        keyInfo.setProofJwk(Map.of(
                "kty", "EC",
                "crv", "P-256",
                "x", coordinate(holderPublicKey.getW().getAffineX().toByteArray()),
                "y", coordinate(holderPublicKey.getW().getAffineY().toByteArray())));

        CredentialStatusAllocation allocation = new CredentialStatusAllocation(
                "issuance-id", "https://issuer.example.com/status-lists/mdoc-1", 9L);
        String credential = (String) new MdocStatusCredentialGeneratorAdapter().generate(
                "mso-mdoc", null, Map.of("family_name", "Kim"), keyInfo, allocation);

        CBORObject issuerSigned = CBORObject.DecodeFromBytes(
                Base64.getUrlDecoder().decode(credential));
        CBORObject issuerAuth = issuerSigned.get("issuerAuth");
        Sign1Message sign1 = (Sign1Message) Message.DecodeFromBytes(
                issuerAuth.EncodeToBytes(), MessageTag.Sign1);
        assertThat(sign1.validate(new OneKey(issuerKey.getPublic(), null))).isTrue();

        CBORObject taggedMso = CBORObject.DecodeFromBytes(sign1.GetContent());
        CBORObject mso = CBORObject.DecodeFromBytes(taggedMso.GetByteString());
        assertThat(mso.get("status").get("status_list").get("uri").AsString())
                .isEqualTo(allocation.uri());
        assertThat(mso.get("status").get("status_list").get("idx").AsInt64())
                .isEqualTo(allocation.index());

        CBORObject items = issuerSigned.get("nameSpaces").get("eu.europa.ec.eudi.pid.1");
        assertThat(items.getValues().stream()
                .map(item -> CBORObject.DecodeFromBytes(item.GetByteString()))
                .map(item -> item.get("elementIdentifier").AsString()))
                .doesNotContain("status");
    }

    private String coordinate(byte[] value) {
        byte[] unsigned = new byte[32];
        int sourceOffset = Math.max(0, value.length - unsigned.length);
        int length = Math.min(value.length, unsigned.length);
        System.arraycopy(value, sourceOffset, unsigned, unsigned.length - length, length);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(unsigned);
    }
}
