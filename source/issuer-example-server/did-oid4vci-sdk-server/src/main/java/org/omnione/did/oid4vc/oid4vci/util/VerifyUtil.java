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

package org.omnione.did.oid4vc.oid4vci.util;

import org.omnione.did.oid4vc.formatter.exception.FormatterErrorCode;
import org.omnione.did.oid4vc.formatter.exception.FormatterException;
import org.omnione.did.oid4vc.formatter.util.KeyUtil;
import org.omnione.did.oid4vc.formatter.util.SignatureUtil;

import java.security.PublicKey;
import java.util.Base64;

public class VerifyUtil {
    public static void verify(String origin, String signatureStr, byte[] compressPublicKeyBytes) throws FormatterException {
        System.out.println("Signature Util Verifiy");
        try {
            byte[] rawSignature = Base64.getUrlDecoder().decode(signatureStr);
            // Ensure signature is in correct format (e.g. handle 65-byte recovery ID or prefixes)
            byte[] signatureBytes = SignatureUtil.convertSignature(rawSignature);

            byte[] uncompressedPubKey = KeyUtil.unCompressPublicKey(compressPublicKeyBytes);
            PublicKey publicKey = KeyUtil.getPublicKeyObject(uncompressedPubKey);

            java.security.Signature signature = java.security.Signature.getInstance("SHA256withECDSA");
            signature.initVerify(publicKey);
            signature.update(origin.getBytes());

            boolean isValid;
            if (signatureBytes.length == 64) {
                byte[] derSignature = convertP1363ToDER(signatureBytes);
                isValid = signature.verify(derSignature);
            } else {
                isValid = signature.verify(signatureBytes);
            }

            if (!isValid) {
                throw new FormatterException(FormatterErrorCode.ERR_CODE_VP_VERIFICATION_FAILED, "ECDSA signature verification failed: result is false");
            }
        } catch (java.security.SignatureException e) {
            throw new FormatterException(FormatterErrorCode.ERR_CODE_VP_VERIFICATION_FAILED, "ECDSA signature verification failed: " + e.getMessage(), e);
        } catch (java.security.InvalidKeyException e) {
            throw new FormatterException(FormatterErrorCode.ERR_CODE_CRYPTO_INVALID_KEY, "Invalid EC public key: " + e.getMessage(), e);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new FormatterException(FormatterErrorCode.ERR_CODE_CRYPTO_ALGORITHM_NOT_AVAILABLE, "ECDSA algorithm not available: " + e.getMessage(), e);
        }
    }

    private static byte[] convertP1363ToDER(byte[] p1363Signature) throws FormatterException {
        if (p1363Signature.length != 64) {
            throw new FormatterException(FormatterErrorCode.ERR_CODE_CRYPTO_DECODE_FAILED, "IEEE P1363 signature must be 64 bytes");
        }

        byte[] r = new byte[32];
        byte[] s = new byte[32];
        System.arraycopy(p1363Signature, 0, r, 0, 32);
        System.arraycopy(p1363Signature, 32, s, 0, 32);

        r = removeLeadingZeros(r);
        s = removeLeadingZeros(s);

        if ((r[0] & 0x80) != 0) {
            byte[] temp = new byte[r.length + 1];
            temp[0] = 0;
            System.arraycopy(r, 0, temp, 1, r.length);
            r = temp;
        }
        if ((s[0] & 0x80) != 0) {
            byte[] temp = new byte[s.length + 1];
            temp[0] = 0;
            System.arraycopy(s, 0, temp, 1, s.length);
            s = temp;
        }

        int rTotalLength = 2 + r.length;
        int sTotalLength = 2 + s.length;
        int sequenceContentLength = rTotalLength + sTotalLength;
        int totalLength = 2 + sequenceContentLength;

        byte[] derSignature = new byte[totalLength];
        int offset = 0;

        derSignature[offset++] = 0x30;
        derSignature[offset++] = (byte) sequenceContentLength;

        derSignature[offset++] = 0x02;
        derSignature[offset++] = (byte) r.length;
        System.arraycopy(r, 0, derSignature, offset, r.length);
        offset += r.length;

        derSignature[offset++] = 0x02;
        derSignature[offset++] = (byte) s.length;
        System.arraycopy(s, 0, derSignature, offset, s.length);

        return derSignature;
    }

    private static byte[] removeLeadingZeros(byte[] bytes) {
        int leadingZeros = 0;
        for (int i = 0; i < bytes.length - 1; i++) {
            if (bytes[i] == 0) {
                leadingZeros++;
            } else {
                break;
            }
        }

        if (leadingZeros == 0) {
            return bytes;
        }

        byte[] result = new byte[bytes.length - leadingZeros];
        System.arraycopy(bytes, leadingZeros, result, 0, result.length);
        return result;
    }

}
