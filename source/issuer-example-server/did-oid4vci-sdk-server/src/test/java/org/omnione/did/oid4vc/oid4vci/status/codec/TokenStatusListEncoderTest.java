/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.status.codec;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TokenStatusListEncoderTest {

    private final TokenStatusListEncoder encoder = new TokenStatusListEncoder();

    @Test
    void matchesIetfDraft21TwoBitTestVector() {
        Map<Long, Integer> statuses = new LinkedHashMap<>();
        statuses.put(0L, 0b01);
        statuses.put(1993L, 0b10);
        statuses.put(25460L, 0b01);
        statuses.put(159495L, 0b11);
        statuses.put(495669L, 0b01);
        statuses.put(554353L, 0b01);
        statuses.put(645645L, 0b10);
        statuses.put(723232L, 0b01);
        statuses.put(854545L, 0b01);
        statuses.put(934534L, 0b10);
        statuses.put(1000345L, 0b11);

        EncodedStatusList encoded = encoder.encode(2, 1L << 20, statuses);

        assertThat(encoded.bits()).isEqualTo(2);
        assertThat(encoded.encodedList()).isEqualTo(
                "eNrt2zENACEQAEEuoaBABP5VIO01fCjIHTMStt9ovGV"
                        + "IAAAAAABAbiEBAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAEB5WwIAAAAAA"
                        + "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA"
                        + "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAID0ugQAAAAAAAAAAAAAAAAAQG12SgAAA"
                        + "AAAAAAAAAAAAAAAAAAAAAAAAOCSIQEAAAAAAAAAAAAAAAAAAAAAAAD8ExIAAAAAAAA"
                        + "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAwJEuAQAAAAAAAAAAAAAAAAAAAAAAAMB9S"
                        + "wIAAAAAAAAAAAAAAAAAAACoYUoAAAAAAAAAAAAAAEBqH81gAQw");
    }

    @Test
    void supportsEveryPermittedBitWidth() {
        assertThat(encoder.encode(1, 8, Map.of(7L, 1)).bits()).isEqualTo(1);
        assertThat(encoder.encode(2, 4, Map.of(3L, 3)).bits()).isEqualTo(2);
        assertThat(encoder.encode(4, 2, Map.of(1L, 15)).bits()).isEqualTo(4);
        assertThat(encoder.encode(8, 1, Map.of(0L, 255)).bits()).isEqualTo(8);
    }

    @Test
    void rejectsInvalidConfigurationIndexAndStatus() {
        assertThatThrownBy(() -> encoder.encode(3, 10, Map.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("bits");
        assertThatThrownBy(() -> encoder.encode(2, 0, Map.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("capacity");
        assertThatThrownBy(() -> encoder.encode(2, 10, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("statuses");
        assertThatThrownBy(() -> encoder.encode(2, 10, Map.of(10L, 1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("outside");
        assertThatThrownBy(() -> encoder.encode(2, 10, Map.of(1L, 4)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("does not fit");
    }

    @Test
    void rejectsCapacityThatCannotBeRepresentedAsAnArray() {
        assertThatThrownBy(() -> encoder.encode(8, Long.MAX_VALUE, Map.of()))
                .isInstanceOf(ArithmeticException.class);
        assertThatThrownBy(() -> encoder.encode(1, ((long) Integer.MAX_VALUE + 1) * 8, Map.of()))
                .isInstanceOf(ArithmeticException.class);
    }
}
