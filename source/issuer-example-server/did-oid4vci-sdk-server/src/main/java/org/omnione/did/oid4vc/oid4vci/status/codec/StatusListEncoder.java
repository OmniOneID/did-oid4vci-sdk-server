/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package org.omnione.did.oid4vc.oid4vci.status.codec;

import java.util.Map;

/**
 * Encodes status values into the compressed representation used by a Status List Token.
 */
public interface StatusListEncoder {

    EncodedStatusList encode(int bits, long capacity, Map<Long, Integer> statuses);
}
