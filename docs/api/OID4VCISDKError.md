# OID4VCI SDK Error Codes

This document defines the error codes used by OID4VCI SDK v3.0.0. The source of truth is `OID4VCIErrorCode`; all concrete error codes start with the `SSDKOVC` prefix.

When an `OID4VCIException` reaches the SDK's `GlobalExceptionHandler`, the response uses the HTTP status defined by the error code (`OID4VCIErrorCodeInterface.getHttpStatus()`). A code that does not define a status returns `400 Bad Request`. The **HTTP Status** column below lists the status of each code.

The response body is an `ErrorResponse` with `timestamp`, `status` (HTTP status), `error` (the error code, e.g. `SSDKOVC03000`), `message` (the error message, followed by the detailed reason in parentheses when one is set), and `path` (the request path).

## 1. Credential Offer (01)
Errors related to the issuance offer process.

| Error Code | Message | HTTP Status | Description |
|------------|---------|-------------|-------------|
| SSDKOVC01000 | Credential offer not found | 400 | The requested Credential Offer could not be found. |
| SSDKOVC01001 | Credential offer has expired | 400 | The Credential Offer has expired. |
| SSDKOVC01002 | Invalid credential offer status | 400 | The status of the Credential Offer is incorrect. |
| SSDKOVC01003 | Failed to generate credential offer | 400 | Failed to generate the Credential Offer. |

## 2. Issuance (02)
Errors related to the verifiable credential issuance process.

| Error Code | Message | HTTP Status | Description |
|------------|---------|-------------|-------------|
| SSDKOVC02000 | Invalid issuance request | 400 | The issuance request parameters are incorrect. |
| SSDKOVC02001 | Unsupported credential format | 400 | The requested credential format is not supported. |
| SSDKOVC02002 | Requested credential configuration not found | 400 | The requested credential configuration (Configuration ID) could not be found. |
| SSDKOVC02003 | Failed to generate credential | 400 | An error occurred during credential generation. |
| SSDKOVC02004 | User not found | 400 | The user could not be identified. |
| SSDKOVC02005 | Deferred transaction not found | 400 | The deferred issuance transaction could not be found. |

**Credential response encryption**: when the issuer metadata sets `credential_response_encryption.encryption_required` to `true`, `SSDKOVC02000` is also returned if the request's `credential_response_encryption.jwk` is missing, cannot be parsed, or is not an EC public key, or if the requested `alg`/`enc` is not supported (only `ECDH-ES` or `ECDH-ES+A256KW` with `A256GCM`). A failure while encrypting the response returns `SSDKOVC02003`.

## 3. Proof / Nonce (03)
Errors related to proof of possession and nonce validation.

| Error Code | Message | HTTP Status | Description |
|------------|---------|-------------|-------------|
| SSDKOVC03000 | Invalid proof of possession | 400 | Verification of the proof of possession (Proof) failed. |
| SSDKOVC03001 | Proof of possession is missing | 400 | The proof of possession data is missing. |
| SSDKOVC03002 | Unsupported proof type | 400 | The requested proof type is not supported. |
| SSDKOVC03003 | Invalid or expired c_nonce | 400 | The c_nonce is invalid, has expired, or has already been used. |
| SSDKOVC03004 | Failed to parse proof | 400 | Failed to parse the Proof data. |

Reasons returned by the credential endpoint for JWT proofs (shown in parentheses in `message`):

| Error Code | Reason | Cause |
|------------|--------|-------|
| SSDKOVC03000 | Exactly one of 'kid', 'jwk', or 'x5c' must identify the proof key. | The proof JWT header contains none, or more than one, of `kid`, `jwk`, and `x5c`. |
| SSDKOVC03000 | No proof key resolver is configured for 'kid'. | The proof uses `kid`, but no `ProofKeyResolver` bean is registered. |
| SSDKOVC03000 | All proof JWTs must use the same holder DID. | The proofs in one request resolve to different holder DIDs. |
| SSDKOVC03000 | A DID 'kid' is required for status-enabled credentials. | The credential format starts with `dc+sd-jwt` or `mso_mdoc`, and no proof was resolved to a holder DID through `ProofKeyResolver`. This check applies even when no `CredentialStatusLifecycle` bean is registered. |
| SSDKOVC03000 | The proof JWT does not identify a verification key. | `ProofKeyResolver` returned no public JWK for the `kid`. |
| SSDKOVC03003 | c_nonce verification failed. | The proof `nonce` is not in the `CNonceStore`. |
| SSDKOVC03003 | c_nonce was already consumed or expired. | `CNonceStore.consume` returned `false` after all proofs were validated (for example, another request has already used the c_nonce). A c_nonce can be used only once. |

## 4. JWS/JWT (04)
Errors related to signing and token processing.

| Error Code | Message | HTTP Status | Description |
|------------|---------|-------------|-------------|
| SSDKOVC04000 | Failed to sign JWT | 400 | Failed to generate the JWT signature. |
| SSDKOVC04001 | Failed to verify JWS | 400 | Failed to verify the JWS signature. |
| SSDKOVC04002 | Invalid JWT format | 400 | The JWT format is incorrect. |
| SSDKOVC04003 | Unsupported signing algorithm | 400 | The requested signing algorithm is not supported. |

For JWT proofs identified by `jwk` or by a `kid` resolved through `ProofKeyResolver`, the signature is verified with that key: `SSDKOVC04001` is returned when the signature does not verify, and `SSDKOVC04003` when the key is neither an EC nor an RSA key. `CredentialRevocationTokenVerifier` also returns `SSDKOVC04001` when the signature of a credential revocation token is invalid.

## 5. Metadata (05)
Errors related to metadata processing.

| Error Code | Message | HTTP Status | Description |
|------------|---------|-------------|-------------|
| SSDKOVC05000 | Failed to load issuer metadata | 400 | Failed to load the issuer metadata. |
| SSDKOVC05001 | Invalid metadata format | 400 | The metadata format is incorrect. |
| SSDKOVC05002 | Required metadata field is missing | 400 | A required metadata field is missing. |

## 6. Store (06)
Errors related to data storage.

| Error Code | Message | HTTP Status | Description |
|------------|---------|-------------|-------------|
| SSDKOVC06000 | Failed to save to store | 400 | Failed to save data to the store. |
| SSDKOVC06001 | Failed to load from store | 400 | Failed to load data from the store. |
| SSDKOVC06002 | Failed to delete from store | 400 | Failed to delete data from the store. |

## 7. Status List (07)
Errors related to Token Status List generation and credential status management. The SDK raises `SSDKOVC07000` from the public `GET /status-lists/{listId}` endpoint. The other codes are intended for `CredentialStatusLifecycle` and status management implementations; the example server raises them from its JPA status lifecycle and administrative APIs.

| Error Code | Message | HTTP Status | Description |
|------------|---------|-------------|-------------|
| SSDKOVC07000 | Status List not found | 404 | The requested Status List does not exist (`StatusListSnapshotSource` returned no snapshot for the list ID), or the Status List of a credential issuance could not be found. |
| SSDKOVC07001 | No active Status List is available | 409 | No enabled Status List with remaining capacity exists for the credential format when a status index is allocated. |
| SSDKOVC07002 | Credential issuance not found | 404 | The credential issuance (issuance ID) could not be found. |
| SSDKOVC07003 | Invalid credential status transition | 400 | The requested status change is not allowed (`VALID` → `SUSPENDED`/`INVALID`, `SUSPENDED` → `VALID`/`INVALID`; `INVALID` and `RESERVED` are terminal), or the issuance is no longer in the `ALLOCATED` state when it is marked as issued or failed. |
| SSDKOVC07004 | Invalid Status List configuration | 400 | The Status List parameters are invalid (e.g. a blank `format`, `listUri`, or `signingKeyId`, `bits` other than 1, 2, 4, or 8, a non-positive `capacity` or `ttlSeconds`), or the status value does not fit in the list's `bits`. |
| SSDKOVC07005 | Status List operation conflict | 409 | The Status List operation conflicts with existing data (e.g. the `listUri` of a rotation request already exists). |

## 8. Credential Revocation (08)
Errors raised by `CredentialRevocationTokenVerifier.verify(token, keyResolver)` while validating a holder's credential revocation token. The SDK does not expose a revocation endpoint; an issuer that implements one returns these codes through `GlobalExceptionHandler`.

| Error Code | Message | HTTP Status | Description |
|------------|---------|-------------|-------------|
| SSDKOVC08000 | Invalid credential revocation request | 400 | The `revocation_token` is missing or is not a compact JWS, or no `CredentialRevocationKeyResolver` was supplied. |
| SSDKOVC08001 | Invalid credential revocation token | 400 | The token cannot be parsed or breaks a token rule: `alg` is not `ES256`; `typ` is not `opendid-credential-revocation+jwt`; `kid` is missing, is not a DID URL, or its DID differs from `iss`; `iat`, `exp`, `nonce`, or `credential_status.status_list.uri` is missing; `exp` is not after `iat` or is more than 5 minutes after it; `iat` is more than 60 seconds in the future; or `credential_status.status_list.idx` is not a non-negative integer. |
| SSDKOVC08002 | Credential revocation token has expired | 400 | The token's `exp` is more than 60 seconds in the past. |
| SSDKOVC08003 | Failed to resolve the revocation verification key | 400 | The key returned by `CredentialRevocationKeyResolver` is not an EC P-256 public key. Resolver implementations can also use this code when the holder key cannot be resolved. |

## 9. General (99)
Common errors.

| Error Code | Message | HTTP Status | Description |
|------------|---------|-------------|-------------|
| SSDKOVC99000 | Invalid parameter | 400 | The parameter is invalid. |
| SSDKOVC99001 | Parameter cannot be null | 400 | The parameter cannot be null. |
| SSDKOVC99002 | Parameter cannot be empty | 400 | The parameter cannot be empty. |
| SSDKOVC99999 | Unexpected error occurred | 400 | An unexpected server error occurred. |
