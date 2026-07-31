/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.status.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CredentialStatusPolicyTest {

    @Test
    void definesStableTokenStatusValuesAndBitsCompatibility() {
        assertThat(CredentialStatus.VALID.getValue()).isZero();
        assertThat(CredentialStatus.INVALID.getValue()).isEqualTo(1);
        assertThat(CredentialStatus.SUSPENDED.getValue()).isEqualTo(2);
        assertThat(CredentialStatus.RESERVED.getValue()).isEqualTo(3);
        assertThat(CredentialStatus.INVALID.fitsInBits(1)).isTrue();
        assertThat(CredentialStatus.SUSPENDED.fitsInBits(1)).isFalse();
        assertThat(CredentialStatus.RESERVED.fitsInBits(2)).isTrue();
    }

    @Test
    void allowsOnlySupportedAdministrativeTransitions() {
        assertThat(CredentialStatusTransitionPolicy.isAllowed(
                CredentialStatus.VALID, CredentialStatus.SUSPENDED)).isTrue();
        assertThat(CredentialStatusTransitionPolicy.isAllowed(
                CredentialStatus.VALID, CredentialStatus.INVALID)).isTrue();
        assertThat(CredentialStatusTransitionPolicy.isAllowed(
                CredentialStatus.SUSPENDED, CredentialStatus.VALID)).isTrue();
        assertThat(CredentialStatusTransitionPolicy.isAllowed(
                CredentialStatus.SUSPENDED, CredentialStatus.INVALID)).isTrue();
        assertThat(CredentialStatusTransitionPolicy.isAllowed(
                CredentialStatus.VALID, CredentialStatus.VALID)).isTrue();
        assertThat(CredentialStatusTransitionPolicy.isAllowed(
                CredentialStatus.INVALID, CredentialStatus.VALID)).isFalse();
        assertThat(CredentialStatusTransitionPolicy.isAllowed(
                CredentialStatus.RESERVED, CredentialStatus.VALID)).isFalse();
    }

    @Test
    void validatesGenericStatusValuesAgainstConfiguredBits() {
        StatusListValidator.validateStatusValue(2, CredentialStatus.RESERVED.getValue());

        assertThatThrownBy(() -> StatusListValidator.validateStatusValue(
                1, CredentialStatus.SUSPENDED.getValue()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("does not fit");
    }
}
