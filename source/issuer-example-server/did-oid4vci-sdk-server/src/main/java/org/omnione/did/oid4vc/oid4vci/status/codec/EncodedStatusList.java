/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.status.codec;

/**
 * Encoded Status List claim values.
 */
public record EncodedStatusList(int bits, String encodedList) {
}
