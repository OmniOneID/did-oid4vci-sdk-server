package com.example.did.oid4vc.issuer.service.status.model;

public record StatusListRotationCommand(String format, String listUri, String signingKeyId,
                                        int bits, long capacity, long ttlSeconds) {
}
