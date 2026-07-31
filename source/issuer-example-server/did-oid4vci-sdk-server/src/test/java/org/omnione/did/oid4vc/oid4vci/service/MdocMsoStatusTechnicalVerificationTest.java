package org.omnione.did.oid4vc.oid4vci.service;

import com.upokecenter.cbor.CBORObject;
import org.junit.jupiter.api.Test;
import org.omnione.did.mdoc.datamodel.IssuerSignedDocument;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class MdocMsoStatusTechnicalVerificationTest {

    @Test
    void currentGeneratorPlacesStatusInNamespaceInsteadOfMso() throws Exception {
        IssuerSignedDocument document = prepare(Map.of(
                "family_name", "Kim",
                "status", Map.of("status_list", Map.of(
                        "uri", "https://issuer.example.com/status-lists/mdoc-1",
                        "idx", 7L))));

        CBORObject mso = decodeTagged(document.getTaggedMsoBytes());
        List<String> elementIdentifiers = document.getIssuerSignedItems().stream()
                .map(this::decodeTagged)
                .map(item -> item.get("elementIdentifier").AsString())
                .toList();

        assertThat(mso.ContainsKey("status")).isFalse();
        assertThat(elementIdentifiers).contains("status");
    }

    @Test
    void prototypeMsoStatusRoundTripsAndIsCoveredBySignature() throws Exception {
        CBORObject mso = decodeTagged(prepare(Map.of("family_name", "Kim"))
                .getTaggedMsoBytes());
        CBORObject statusList = CBORObject.NewMap()
                .Add("uri", "https://issuer.example.com/status-lists/mdoc-1")
                .Add("idx", 7);
        mso.Add("status", CBORObject.NewMap().Add("status_list", statusList));
        byte[] taggedMso = CBORObject.FromObject(mso.EncodeToBytes()).WithTag(24).EncodeToBytes();

        KeyPairGenerator keyGenerator = KeyPairGenerator.getInstance("EC");
        keyGenerator.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair keyPair = keyGenerator.generateKeyPair();
        Signature signer = Signature.getInstance("SHA256withECDSA");
        signer.initSign(keyPair.getPrivate());
        signer.update(taggedMso);
        byte[] signature = signer.sign();

        CBORObject decoded = decodeTagged(taggedMso);
        assertThat(decoded.get("status").get("status_list").get("uri").AsString())
                .isEqualTo("https://issuer.example.com/status-lists/mdoc-1");
        assertThat(decoded.get("status").get("status_list").get("idx").AsInt64())
                .isEqualTo(7L);
        assertThat(verify(keyPair, taggedMso, signature)).isTrue();

        decoded.get("status").get("status_list").set("idx", CBORObject.FromObject(8));
        byte[] modified = CBORObject.FromObject(decoded.EncodeToBytes()).WithTag(24).EncodeToBytes();
        assertThat(verify(keyPair, modified, signature)).isFalse();
    }

    private IssuerSignedDocument prepare(Map<String, Object> claims) throws Exception {
        Class<?> profileClass = Class.forName(
                "org.omnione.did.mdoc.core.oid4vci.DocumentProfile");
        Method profileFactory = profileClass.getDeclaredMethod(
                "fromCredentialType", String.class);
        profileFactory.setAccessible(true);
        Object profile = profileFactory.invoke(null, "eu.europa.ec.eudi.pid.1");

        Class<?> builderClass = Class.forName("org.omnione.did.mdoc.core.oid4vci.MsoBuilder");
        Constructor<?> constructor = builderClass.getDeclaredConstructor();
        constructor.setAccessible(true);
        Object builder = constructor.newInstance();
        Method prepare = builderClass.getDeclaredMethod(
                "prepare", profileClass, Map.class, CBORObject.class);
        prepare.setAccessible(true);

        CBORObject deviceKeyInfo = CBORObject.NewMap().Add("deviceKey", CBORObject.NewMap());
        return (IssuerSignedDocument) prepare.invoke(builder, profile, claims, deviceKeyInfo);
    }

    private CBORObject decodeTagged(CBORObject tagged) {
        return CBORObject.DecodeFromBytes(tagged.GetByteString());
    }

    private CBORObject decodeTagged(byte[] tagged) {
        return decodeTagged(CBORObject.DecodeFromBytes(tagged));
    }

    private boolean verify(KeyPair keyPair, byte[] data, byte[] signatureBytes) throws Exception {
        Signature verifier = Signature.getInstance("SHA256withECDSA");
        verifier.initVerify(keyPair.getPublic());
        verifier.update(data);
        return verifier.verify(signatureBytes);
    }
}
