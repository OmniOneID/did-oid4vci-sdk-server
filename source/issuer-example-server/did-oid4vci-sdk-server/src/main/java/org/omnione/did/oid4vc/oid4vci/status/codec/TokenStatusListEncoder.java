/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.status.codec;

import org.omnione.did.oid4vc.oid4vci.status.model.StatusListValidator;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.Map;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;

/**
 * Draft-compatible bit packing, ZLIB compression and Base64URL encoding implementation.
 */
@Component
public class TokenStatusListEncoder implements StatusListEncoder {

    @Override
    public EncodedStatusList encode(int bits, long capacity, Map<Long, Integer> statuses) {
        StatusListValidator.validateStatuses(bits, capacity, statuses);

        long bitLength = Math.multiplyExact(capacity, bits);
        long requiredBytes = Math.floorDiv(Math.addExact(bitLength, 7L), 8L);
        byte[] statusBytes = new byte[Math.toIntExact(requiredBytes)];
        int valueMask = (1 << bits) - 1;

        statuses.forEach((index, value) -> {
            long bitIndex = Math.multiplyExact(index, bits);
            int byteIndex = Math.toIntExact(bitIndex / 8);
            int shift = (int) (bitIndex % 8);
            statusBytes[byteIndex] = (byte) ((statusBytes[byteIndex] & 0xFF)
                    | ((value & valueMask) << shift));
        });

        return new EncodedStatusList(bits, compressAndEncode(statusBytes));
    }

    private String compressAndEncode(byte[] statusBytes) {
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            Deflater deflater = new Deflater(Deflater.BEST_COMPRESSION);
            try (DeflaterOutputStream compressed = new DeflaterOutputStream(output, deflater)) {
                compressed.write(statusBytes);
            }
            return Base64.getUrlEncoder().withoutPadding().encodeToString(output.toByteArray());
        } catch (IOException e) {
            throw new IllegalStateException("Failed to compress Status List", e);
        }
    }
}
