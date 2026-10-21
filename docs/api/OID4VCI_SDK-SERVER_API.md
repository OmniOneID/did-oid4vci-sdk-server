---
puppeteer:
    pdf:
        format: A4
        displayHeaderFooter: true
        landscape: false
        scale: 0.8
        margin:
            top: 1.2cm
            right: 1cm
            bottom: 1cm
            left: 1cm
---

OID4VCI SDK Server API
==

- Subject: OID4VCI SDK Server API
- Author: Sangjun Kim
- Date: 2026-10-21
- Version: v1.2.0

| Version | Date       | Changes                   |
| ------- | ---------- | ------------------------- |
| v1.0.0  | 2026-02-02 | Initial release           |
| v1.1.0  | 2026-06-19 | Synchronized public APIs, SPI types, and data models with the SDK source |
| v1.2.0  | 2026-10-21 | Added Token Status List APIs and SPIs, JWE credential responses, holder DID proof rules (`ProofKeyResolver`), single-use c_nonce, and credential revocation building blocks; renamed mdoc formats to `mso_mdoc` / `mso_mdoc-did` |


<div style="page-break-after: always;"></div>

# Table of Contents
- [1. APIs](#1-apis)
    - [1.1 CredentialService](#11-credentialservice)
        - [1.1.1 processCredentialOffer](#111-processcredentialoffer)
        - [1.1.2 createTestCredentialOffer](#112-createtestcredentialoffer)
        - [1.1.3 issueCredential](#113-issuecredential)
        - [1.1.4 getDeferredCredential](#114-getdeferredcredential)
        - [1.1.5 getIssuerMetadata](#115-getissuermetadata)
        - [1.1.6 handleNonce](#116-handlenonce)
        - [1.1.7 handleNotification](#117-handlenotification)
        - [1.1.8 createCredentialOffer](#118-createcredentialoffer)
    - [1.2 IssuanceGatewayService](#12-issuancegatewayservice)
        - [1.2.1 generateCredentialOfferUri](#121-generatecredentialofferuri)
        - [1.2.2 getCredentialIdentifier](#122-getcredentialidentifier)
        - [1.2.3 generateQrFromUri](#123-generateqrfromuri)
    - [1.3 Status List and Management APIs](#13-status-list-and-management-apis)
        - [1.3.1 GET /status-lists/{listId}](#131-get-status-listslistid)
        - [1.3.2 StatusListTokenService.generate](#132-statuslisttokenservicegenerate)
        - [1.3.3 Credential Administration Endpoints](#133-credential-administration-endpoints)
        - [1.3.4 Status List Administration Endpoints](#134-status-list-administration-endpoints)
        - [1.3.5 Credential Status Transition Rules](#135-credential-status-transition-rules)
    - [1.4 Credential Revocation](#14-credential-revocation)
        - [1.4.1 CredentialRevocationTokenVerifier.verify](#141-credentialrevocationtokenverifierverify)
        - [1.4.2 Revocation Token Rules](#142-revocation-token-rules)
        - [1.4.3 Integrator Responsibilities](#143-integrator-responsibilities)
- [2. Interfaces (SPI)](#2-interfaces-spi)
    - [2.1 UserDataProvider](#21-userdataprovider)
    - [2.2 KeyDataProvider](#22-keydataprovider)
    - [2.3 ProtocolIssuer](#23-protocolissuer)
    - [2.4 CredentialConfigurationSource](#24-credentialconfigurationsource)
    - [2.5 Store Interfaces](#25-store-interfaces)
    - [2.6 Credential Status SPI](#26-credential-status-spi)
    - [2.7 ProofKeyResolver](#27-proofkeyresolver)
    - [2.8 Status List SPI](#28-status-list-spi)
    - [2.9 CredentialRevocationKeyResolver](#29-credentialrevocationkeyresolver)
- [3. Data Classes](#3-data-classes)
    - [3.1 CredentialRequest](#31-credentialrequest)
    - [3.2 Proofs](#32-proofs)
    - [3.3 CredentialResponse](#33-credentialresponse)
    - [3.4 IssuerMetadataResponse](#34-issuermetadataresponse)
    - [3.5 PreAuthorizeResponse](#35-preauthorizeresponse)
    - [3.6 DeferredIssuanceResponse](#36-deferredissuanceresponse)
    - [3.7 NotificationRequest](#37-notificationrequest)
    - [3.8 Status List Models](#38-status-list-models)
    - [3.9 CredentialRevocationRequest](#39-credentialrevocationrequest)
    - [3.10 CredentialRevocationResponse](#310-credentialrevocationresponse)
    - [3.11 VerifiedCredentialRevocation](#311-verifiedcredentialrevocation)

<div style="page-break-after: always;"></div>

## Overview

This document defines the Server SDK API for implementing the **OpenID for Verifiable Credential Issuance (OID4VCI)** protocol. It is designed to help Issuer server developers efficiently implement VC (Verifiable Credential) issuance functionality.

### Key Features
- Credential Offer generation and management (Pre-Authorized & Authorization Code Flow)
- Processing of credential issuance requests and Proof validation, including holder DID proofs resolved through `ProofKeyResolver` and single-use c_nonce values
- Deferred issuance DTO and store contracts (the current service issues immediately)
- Provision of Issuer Metadata and dynamic endpoint management
- Support for various VC formats: OpenDID VC (`open-did-vc`), SD-JWT VC (`dc+sd-jwt`, `dc+sd-jwt-did`), and mdoc (`mso_mdoc`, `mso_mdoc-did`)
- Optional JWE encryption of credential responses (`credential_response_encryption`)
- Token Status List issuance for SD-JWT and mdoc, including lifecycle persistence and administration
- Building blocks for holder-initiated credential revocation (token verifier, key resolver SPI, DTOs, and the `credential_revocation_endpoint` metadata field)

Error codes referenced in this document (`SSDKOVCxxyyy`) are listed in [OID4VCISDKError.md](OID4VCISDKError.md).
`GlobalExceptionHandler` returns an `OID4VCIException` as `{timestamp, status, error, message, path}`, where `error` is the error code and the HTTP status comes from the error code (400 unless stated otherwise).

<br>

<div style="page-break-after: always;"></div>

# 1. APIs

## 1.1 CredentialService

### 1.1.1 processCredentialOffer

### Class Name
`CredentialService`

### Function Name
`processCredentialOffer`

### Function Introduction
`Processes a client's request for a Credential Offer. Determines the appropriate Grant type based on the request ID and returns the Offer information.`

### Input Parameters

| Parameter | Type | Description | **M/O** | **Note** |
|-----------|------|-------------|---------|----------|
| requestId | String | Request identifier (Starts with 'p': Pre-Auth, 'a': Auth Code) | M | |
| request | CredentialOfferRequest | Offer request information | M | |
| configurationId | String | Credential configuration ID to include in the offer | M | |

### Output Parameters

| Type | Description | **M/O** | **Note** |
|------|-------------|---------|----------|
| CredentialOfferResponse | Generated Credential Offer information | M | |

### Function Declaration

```java
public CredentialOfferResponse processCredentialOffer(
    String requestId,
    CredentialOfferRequest request,
    String configurationId
) throws OID4VCIException
```

<br>

### 1.1.2 createTestCredentialOffer

### Class Name
`CredentialService`

### Function Name
`createTestCredentialOffer`

### Function Introduction
`Generates a Credential Offer for testing purposes. Immediately obtains a Pre-Authorized Code from the Authorization Server to set up a test environment.`

### Input Parameters

| Parameter | Type | Description | **M/O** | **Note** |
|-----------|------|-------------|---------|----------|
| userId | String | User identifier | M | |
| configurationId | String | Credential configuration ID to include in the offer | M | |

### Output Parameters

| Type | Description | **M/O** | **Note** |
|------|-------------|---------|----------|
| TestCredentialOfferResponse | Test Offer information and PIN code | M | |

### Function Declaration

```java
public TestCredentialOfferResponse createTestCredentialOffer(
    String userId,
    String configurationId
) throws OID4VCIException
```

<br>

### 1.1.3 issueCredential

### Class Name
`CredentialService`

### Function Name
`issueCredential`

### Function Introduction
`Processes a credential issuance request. Validates the Proof and the Access Token subject, generates the VC, and returns a CredentialResponse, or a compact JWE when the Issuer Metadata requires credential response encryption.`

### Input Parameters

| Parameter | Type | Description | **M/O** | **Note** |
|-----------|------|-------------|---------|----------|
| request | CredentialRequest | Issuance request details (configuration, Proof, response encryption) | M | See [3.1](#31-credentialrequest) |
| accessToken | Jwt | Access Token issued by the Authorization Server | M | `sub` is used as the user ID |

### Output Parameters

| Type | Description | **M/O** | **Note** |
|------|-------------|---------|----------|
| Object | `CredentialResponse`, or a compact JWE `String` when `credential_response_encryption.encryption_required` is `true` in the Issuer Metadata | M | The deferred branch (`DeferredIssuanceResponse`) is currently disabled |

### Function Declaration

```java
public Object issueCredential(CredentialRequest request, Jwt accessToken) throws OID4VCIException
```

### Proof Validation Rules

Exactly one of `credential_configuration_id` and `credential_identifier` must be present (`SSDKOVC99000`).
When `proofs` is omitted, proof validation is skipped; this is not allowed for status-enabled formats (rule 8).
`proofs` must contain exactly one non-empty proof type: an empty object fails with `SSDKOVC03001` and more than one type fails with `SSDKOVC03000`.
Only `proofs.jwt` is signature-verified; signature verification for `di_vp` and `attestation` is not implemented yet.

Each JWT proof is processed as follows.

| # | Rule | Error |
|---|------|-------|
| 1 | The JWT header contains exactly one of `kid`, `jwk`, or `x5c`. | `SSDKOVC03000` |
| 2 | `kid`: the key is resolved through the `ProofKeyResolver` bean ([2.7](#27-proofkeyresolver)). The returned `publicJwk` verifies the signature and the returned `subjectDid` becomes the holder DID. Without a `ProofKeyResolver` bean, a `kid` proof is rejected. | `SSDKOVC03000` (no resolver); signature errors as in rule 3 |
| 3 | `jwk`: the embedded EC or RSA public key verifies the signature. A `jwk` proof does not establish a holder DID. | `SSDKOVC04003` (key type), `SSDKOVC04001` (signature) |
| 4 | `x5c`: the chain is validated up to the Root CA at `issuer.data-dir` / `issuer.root-ca-file-name` (default `rootCA.crt`) and the signature is verified with the leaf EC key. | `SSDKOVC03000` |
| 5 | All `kid` proofs in one request resolve to the same holder DID. | `SSDKOVC03000` |
| 6 | A `nonce` claim, when present, matches a c_nonce held by `CNonceStore`. | `SSDKOVC03003` |
| 7 | The Access Token contains `sub`. | `SSDKOVC02004` |
| 8 | For status-enabled formats (`dc+sd-jwt*`, `mso_mdoc*`), a `kid` proof whose resolved `subjectDid` is not blank is required. The check applies whether or not a `CredentialStatusLifecycle` bean is registered, so issuing these formats requires a `ProofKeyResolver`. | `SSDKOVC03000` |
| 9 | After all proofs and checks pass, the verified c_nonce is consumed once with `CNonceStore.consume`. A c_nonce that was already consumed or has expired is rejected, so each c_nonce is single-use. | `SSDKOVC03003` |

Each `kid` or `jwk` proof key is set as `IssuerKeyInfo.proofJwk`, and one credential is generated per key.
When there is no such key, a single credential is generated without key binding.
For status-enabled formats, the holder DID is passed to `CredentialStatusLifecycle.allocate(userId, subjectDid, configId, format)` ([2.6](#26-credential-status-spi)).

### Credential Response Encryption

Encryption is controlled by `credential_response_encryption` in the Issuer Metadata ([3.4](#34-issuermetadataresponse)).
When that object is absent or `encryption_required` is `false`, the SDK returns `CredentialResponse`, even if the request contains `credential_response_encryption`.
When `encryption_required` is `true`:

- `credential_response_encryption.jwk` is required in the request and must be an EC public key (`SSDKOVC02000`).
- `alg` is taken from the request `alg`, then from the JWK `alg`. If neither is set, the SDK picks `ECDH-ES+A256KW` or `ECDH-ES` from `alg_values_supported` (or `ECDH-ES+A256KW` when that list is empty). Only `ECDH-ES` and `ECDH-ES+A256KW` are accepted.
- `enc` is taken from the request and defaults to `A256GCM`. Only `A256GCM` is accepted.
- A value outside a non-empty `alg_values_supported` / `enc_values_supported` list is rejected (`SSDKOVC02000`).
- The JWE payload is the JSON-serialized `CredentialResponse`. The JWK `kid`, when present, is copied to the JWE header. Encryption failures return `SSDKOVC02003`.

The SDK returns only the compact serialization. Setting the HTTP content type (OID4VCI uses `application/jwt`) is the controller's responsibility.

### Function Usage

```json
{
  "credential_configuration_id": "mDoc",
  "proofs": {
    "jwt": ["eyJ0eXAiOiJvcGVuaWQ0dmNpLXByb29mK2p3dCIsImFsZyI6IkVTMjU2Iiwia2lkIjoiZGlkOm9tbjpob2xkZXIja2V5LTEifQ..."]
  },
  "credential_response_encryption": {
    "jwk": { "kty": "EC", "crv": "P-256", "x": "...", "y": "...", "kid": "wallet-enc-1" },
    "alg": "ECDH-ES",
    "enc": "A256GCM"
  }
}
```

```java
Object result = credentialService.issueCredential(request, accessToken);
if (result instanceof String jwe) {
    // Encrypted response: return the compact JWE with Content-Type application/jwt.
} else {
    CredentialResponse response = (CredentialResponse) result;
}
```

<br>

### 1.1.4 getDeferredCredential

### Class Name
`CredentialService`

### Function Name
`getDeferredCredential`

### Function Introduction
`Consumes the credential request saved for a deferred transaction and issues it with the same rules as issueCredential.`

### Input Parameters

| Parameter | Type | Description | **M/O** | **Note** |
|-----------|------|-------------|---------|----------|
| transactionId | String | Deferred issuance transaction ID | M | `SSDKOVC02005` when not found |
| accessToken | Jwt | Valid Access Token | M | |

### Output Parameters

| Type | Description | **M/O** | **Note** |
|------|-------------|---------|----------|
| Object | `CredentialResponse`, or a compact JWE `String` when response encryption is required | M | Same as [1.1.3](#113-issuecredential) |

### Function Declaration

```java
public Object getDeferredCredential(String transactionId, Jwt accessToken) throws OID4VCIException
```

<br>

### 1.1.5 getIssuerMetadata

### Class Name
`CredentialService`

### Function Name
`getIssuerMetadata`

### Function Introduction
`Returns the Issuer Metadata information.`

### Output Parameters

| Type | Description | **M/O** | **Note** |
|------|-------------|---------|----------|
| IssuerMetadataResponse | Issuer Metadata object | M | |

<br>

### 1.1.6 handleNonce

### Class Name
`CredentialService`

### Function Name
`handleNonce`

### Function Introduction
`Generates a new c_nonce, saves it with CNonceStore.save, and returns it. The c_nonce is consumed once when a proof that carries it is accepted.`

### Output Parameters

| Type | Description | **M/O** | **Note** |
|------|-------------|---------|----------|
| NonceResponse | Generated Nonce information | M | |

<br>

### 1.1.7 handleNotification

### Class Name
`CredentialService`

### Function Name
`handleNotification`

### Function Introduction
`Processes a notification from the wallet (e.g., successful VC storage).`

### Input Parameters

| Parameter | Type | Description | **M/O** | **Note** |
|-----------|------|-------------|---------|----------|
| request | NotificationRequest | Notification details | M | |

### Function Declaration

```java
public void handleNotification(NotificationRequest request)
```

<br>

### 1.1.8 createCredentialOffer

Creates an offer for a pre-authorized or authorization-code flow. The authorization-code overload rejects other grant types.

```java
public CredentialOfferResponse createCredentialOffer(
    CredentialOfferRequest request,
    PreAuthorizeResponse preAuthorizeResponse,
    String grantType,
    String configurationId
) throws OID4VCIException

public CredentialOfferResponse createCredentialOffer(
    CredentialOfferRequest request,
    String grantType,
    String configurationId
) throws OID4VCIException
```

<br>

## 1.2 IssuanceGatewayService

### 1.2.1 generateCredentialOfferUri

### Class Name
`IssuanceGatewayService`

### Function Name
`generateCredentialOfferUri`

### Function Introduction
`Generates a Credential Offer URI and QR code data based on the user identifier and Grant type.`

### Input Parameters

| Parameter | Type | Description | **M/O** | **Note** |
|-----------|------|-------------|---------|----------|
| userId | String | User identifier | M | |
| grantType | String | Grant type (e.g., pre-authorized_code) | M | |
| offerType | String | `value` embeds the offer; other values use `credential_offer_uri` | M | |
| scheme | String | URI scheme; defaults to `openid-credential-offer://` when blank | O | |
| configurationId | String | Credential configuration ID to include in the offer | M | |

### Output Parameters

| Type | Description | **M/O** | **Note** |
|------|-------------|---------|----------|
| Map\<String, Object\> | Generated QR image and URL data | M | |

### Function Declaration

```java
public Map<String, Object> generateCredentialOfferUri(
    String userId,
    String grantType,
    String offerType,
    String scheme,
    String configurationId
)
    throws IOException, WriterException, NoSuchAlgorithmException, OID4VCIException
```

An overload adds `boolean txCodeRequired`. For a pre-authorized flow, `true`
requests a transaction code from the Authorization Server and `false` creates
an offer without one. The original overload defaults to `true`.

<br>

### 1.2.2 getCredentialIdentifier

Returns the credential identifiers configured for a credential configuration ID.

```java
public List<String> getCredentialIdentifier(String credentialConfigurationId)
```

### 1.2.3 generateQrFromUri

Generates QR image data from an existing URI.

```java
public Map<String, Object> generateQrFromUri(String uri)
    throws IOException, WriterException
```

<br>

## 1.3 Status List and Management APIs

Token Status List support is enabled for `dc+sd-jwt*` and `mso_mdoc*`
configurations when a `CredentialStatusLifecycle` implementation is registered.
The SDK allocates an index before generation (passing the holder DID), embeds the
status reference in the signed credential, and records either `ISSUED` or `FAILED`.
For SD-JWT, the SDK also checks that the issuer-signed `status.status_list` claim
matches the allocation before recording `ISSUED`.

The public endpoint ([1.3.1](#131-get-status-listslistid)) and `StatusListTokenService` are part of the SDK.
The administration endpoints ([1.3.3](#133-credential-administration-endpoints), [1.3.4](#134-status-list-administration-endpoints)) are implemented in the example server
(`CredentialManagementController`, `AdminStatusListController`), not in the SDK.

| Method and path | Provided by | Access | Description |
|-----------------|-------------|--------|-------------|
| `GET /status-lists/{listId}` | SDK | Public | Returns `application/statuslist+jwt` with public cache headers |
| `GET /admin/credentials/{issuanceId}` | Example server | `SCOPE_credential_admin` | Gets one issuance |
| `GET /admin/credentials?userId=...` | Example server | `SCOPE_credential_admin` | Lists a user's issuances |
| `GET /admin/credentials/{issuanceId}/status-history` | Example server | `SCOPE_credential_admin` | Gets audit history |
| `PUT /admin/credentials/{issuanceId}/status` | Example server | `SCOPE_credential_admin` | Changes status with a reason |
| `POST /admin/status-lists/rotate` | Example server | `SCOPE_credential_admin` | Replaces the enabled lists of a format with a new list |
| `POST /admin/status-lists/deactivate-expired` | Example server | `SCOPE_credential_admin` | Deactivates expired lists |

Every Status List component is annotated `@Profile("!local")` and is not created in the `local` profile:
the SDK `StatusListController` and `DefaultStatusListTokenService`, and the example server's
`JpaCredentialStatusLifecycle`, `JpaStatusListSnapshotSource`, administration controllers and services,
`StatusListBootstrap`, and `StatusListExpirationJob`.
`CompactStatusListJwtSigner` and `TokenStatusListEncoder` have no profile restriction.

### 1.3.1 GET /status-lists/{listId}

Served by the SDK `StatusListController`. CORS is enabled for this endpoint.

| Item | Value |
|------|-------|
| Access | Public |
| Path variable | `listId`: identifier passed to `StatusListSnapshotSource.findById` (the database ID in the example server) |
| Response body | Status List Token (compact JWS) |
| Content-Type | `application/statuslist+jwt` |
| Cache-Control | `max-age=<ttlSeconds>, public` |
| Errors | `SSDKOVC07000` (HTTP 404) when the list does not exist |
| Switch | `issuer.status-list.endpoint-enabled=false` disables the endpoint (default `true`) |

The token produced by `DefaultStatusListTokenService` and `CompactStatusListJwtSigner` has the following structure.

| Part | Field | Description |
|------|-------|-------------|
| Header | `alg` | `ES256` |
| Header | `kid` | `IssuerKeyInfo.issuerKid` of the Status List key |
| Header | `typ` | `statuslist+jwt` |
| Claims | `sub` | Status List URI (`StatusListDescriptor.uri`) |
| Claims | `iat` | Generation time (epoch seconds, from the `Clock` bean) |
| Claims | `exp` | `iat + ttlSeconds` |
| Claims | `ttl` | `ttlSeconds` |
| Claims | `status_list.bits` | Bits per status: 1, 2, 4, or 8 |
| Claims | `status_list.lst` | ZLIB/DEFLATE-compressed, base64url-encoded (no padding) status array |

Status values are `VALID` (0), `INVALID` (1), `SUSPENDED` (2), and `RESERVED` (3).
Each generated token increments the Micrometer counter `oid4vc.status.token.generated` (tag `format`).

<br>

### 1.3.2 StatusListTokenService.generate

### Class Name
`StatusListTokenService` (default implementation: `DefaultStatusListTokenService`)

### Function Name
`generate`

### Function Introduction
`Loads a Status List snapshot, encodes it, signs it as a Status List Token, and returns the token with its TTL.`

### Input Parameters

| Parameter | Type | Description | **M/O** | **Note** |
|-----------|------|-------------|---------|----------|
| statusListId | String | Status List identifier | M | `SSDKOVC99000` when blank |

### Output Parameters

| Type | Description | **M/O** | **Note** |
|------|-------------|---------|----------|
| StatusListToken | Signed token and TTL in seconds | M | `SSDKOVC07000` (HTTP 404) when the list does not exist |

### Function Declaration

```java
StatusListToken generate(String statusListId) throws OID4VCIException
```

`DefaultStatusListTokenService` depends on `StatusListSnapshotSource`, `StatusListEncoder`,
`StatusListJwtSigner`, and `java.time.Clock` ([2.8](#28-status-list-spi)).
The SDK registers `Clock.systemUTC()` only when no other `Clock` bean exists.

<br>

### 1.3.3 Credential Administration Endpoints

Implemented by the example server (`CredentialManagementController` and `JpaCredentialManagementService`).

| Method and path | Request | Response | Errors |
|-----------------|---------|----------|--------|
| `GET /admin/credentials/{issuanceId}` | - | `CredentialIssuanceView` | `SSDKOVC07002` (404) |
| `GET /admin/credentials?userId={userId}` | - | `List<CredentialIssuanceView>`, newest first | `SSDKOVC99000` when `userId` is blank |
| `GET /admin/credentials/{issuanceId}/status-history` | - | `List<CredentialStatusHistoryView>`, oldest first | `SSDKOVC07002` (404) |
| `PUT /admin/credentials/{issuanceId}/status` | `CredentialStatusChangeRequest` | `CredentialIssuanceView` | `SSDKOVC07002` (404), `SSDKOVC07003` (400), `SSDKOVC07004` (400), `SSDKOVC99000`, `SSDKOVC99001` |

`PUT /admin/credentials/{issuanceId}/status` applies the transition rules in [1.3.5](#135-credential-status-transition-rules).
Requesting the current status returns the issuance unchanged.
The new status value must fit in the list's `bits` (`SSDKOVC07004`); for example, `RESERVED` (3) needs `bits` of 2 or more.
A successful change increments the list version and writes a history row whose `changedBy` is the authenticated principal name.

**CredentialStatusChangeRequest**

| Property | Type | Description | **M/O** |
|----------|------|-------------|---------|
| status | CredentialStatus | New status: `VALID`, `INVALID`, `SUSPENDED`, or `RESERVED` | M |
| reason | String | Reason for the change, stored in the history | M |

```json
{ "status": "SUSPENDED", "reason": "Device reported lost" }
```

**CredentialIssuanceView**

| Property | Type | Description |
|----------|------|-------------|
| issuanceId | String | Issuance identifier returned by `allocate` |
| userId | String | User ID (Access Token `sub`) |
| configId | String | Credential configuration ID |
| format | String | Credential format |
| statusListUri | String | Status List URI embedded in the credential |
| statusListIndex | long | Index in the Status List |
| credentialStatus | CredentialStatus | Current status |
| issuanceState | IssuanceState | `ALLOCATED`, `ISSUED`, or `FAILED` |
| issuedAt | LocalDateTime | Time the issuance was recorded as `ISSUED` |
| expiresAt | LocalDateTime | Credential expiry used by list deactivation; `null` means no expiry |
| statusChangedAt | LocalDateTime | Time of the last status change |
| failedAt | LocalDateTime | Time the issuance was recorded as `FAILED` |
| failureCode | String | Failure error code |
| failureMessage | String | Failure message |
| createdAt | LocalDateTime | Creation time |
| updatedAt | LocalDateTime | Last update time |

**CredentialStatusHistoryView**

| Property | Type | Description |
|----------|------|-------------|
| previousStatus | CredentialStatus | Status before the change |
| newStatus | CredentialStatus | Status after the change |
| reason | String | Reason supplied in the request |
| changedBy | String | Principal that made the change |
| changedAt | LocalDateTime | Time of the change |

<br>

### 1.3.4 Status List Administration Endpoints

Implemented by the example server (`AdminStatusListController` and `JpaStatusListOperationsService`).

**POST /admin/status-lists/rotate**

Disables every enabled Status List of `format` and creates one new enabled list with the given settings.
New allocations for that format use the new list. Credentials issued earlier keep their old reference,
and disabled lists can still be fetched from `GET /status-lists/{listId}`.
`listUri` is stored as given and embedded in credentials allocated from the new list,
so it must be the URL at which the new list is served (in the example server, `{listId}` is the database ID returned as `listId`).

| Request property | Type | Description | **M/O** |
|------------------|------|-------------|---------|
| format | String | Credential format, e.g. `dc+sd-jwt` or `mso_mdoc` | M |
| listUri | String | Absolute URI of the new Status List; must not exist yet | M |
| signingKeyId | String | Key ID passed to `StatusListJwtSigner.sign` | M |
| bits | int | 1, 2, 4, or 8 | M |
| capacity | long | Number of indexes; greater than 0 | M |
| ttlSeconds | long | Token TTL in seconds; greater than 0 | M |

| Response property | Type | Description |
|-------------------|------|-------------|
| listId | Long | Database ID of the new list |
| listUri | String | URI of the new list |
| signingKeyId | String | Signing key ID of the new list |

Errors: `SSDKOVC07004` (400) for invalid values, `SSDKOVC07005` (409) when `listUri` already exists.

```json
{
  "format": "dc+sd-jwt",
  "listUri": "https://issuer.example.com/status-lists/3",
  "signingKeyId": "assert",
  "bits": 2,
  "capacity": 100000,
  "ttlSeconds": 300
}
```

**POST /admin/status-lists/deactivate-expired**

Takes no request body and returns the IDs of the lists it disabled (`List<Long>`).
A list is disabled when it is enabled, has allocated at least one index, and has no `ISSUED`
credential whose `expiresAt` is `null` or in the future.
The example server also runs this operation on the cron `issuer.status-list.deactivation-cron`
(default `0 0 * * * *`, every hour).

At startup, the example server creates one list for each status-tracked format that has no enabled list (`issuer.status-list.bootstrap.*`).
See the Integration Guide for these properties.

<br>

### 1.3.5 Credential Status Transition Rules

`CredentialStatusTransitionPolicy.isAllowed(current, requested)` (SDK) defines the allowed changes.
Requesting the current status is always allowed and makes no change.

| Current status | Allowed new status |
|----------------|--------------------|
| `VALID` | `SUSPENDED`, `INVALID` |
| `SUSPENDED` | `VALID`, `INVALID` |
| `INVALID` | None (terminal) |
| `RESERVED` | None (terminal) |

<br>

## 1.4 Credential Revocation

The SDK provides building blocks for holder-initiated revocation: `CredentialRevocationTokenVerifier`,
the `CredentialRevocationKeyResolver` SPI ([2.9](#29-credentialrevocationkeyresolver)), the DTOs
`CredentialRevocationRequest` / `CredentialRevocationResponse` ([3.9](#39-credentialrevocationrequest), [3.10](#310-credentialrevocationresponse)),
the `credential_revocation_endpoint` metadata field ([3.4](#34-issuermetadataresponse)), and the error codes `SSDKOVC08000`–`SSDKOVC08003` (HTTP 400).

**No revocation endpoint ships in the SDK or the example server.** The integrator exposes the endpoint and performs the steps in [1.4.3](#143-integrator-responsibilities).

### 1.4.1 CredentialRevocationTokenVerifier.verify

### Class Name
`CredentialRevocationTokenVerifier` (Spring `@Service`; uses the `Clock` bean)

### Function Name
`verify`

### Function Introduction
`Parses and verifies a holder-signed credential revocation token and returns its verified claims. It does not check nonce replay or holder ownership, and it does not change any status.`

### Input Parameters

| Parameter | Type | Description | **M/O** | **Note** |
|-----------|------|-------------|---------|----------|
| compactToken | String | Compact JWS from `CredentialRevocationRequest.revocation_token` | M | |
| keyResolver | CredentialRevocationKeyResolver | Resolves the holder's public key from `iss` and `kid` | M | Called once per verification |

### Output Parameters

| Type | Description | **M/O** | **Note** |
|------|-------------|---------|----------|
| VerifiedCredentialRevocation | Verified holder DID, key ID, nonce, status reference, and token times | M | See [3.11](#311-verifiedcredentialrevocation) |

### Function Declaration

```java
public VerifiedCredentialRevocation verify(
    String compactToken,
    CredentialRevocationKeyResolver keyResolver
) throws OID4VCIException
```

### Errors

| Error code | Condition |
|------------|-----------|
| `SSDKOVC08000` | `compactToken` is blank or not a three-part compact JWS, or `keyResolver` is `null` |
| `SSDKOVC08001` | A header or claim rule in [1.4.2](#142-revocation-token-rules) is violated, or the token cannot be parsed |
| `SSDKOVC08002` | `exp` is more than 60 seconds in the past |
| `SSDKOVC08003` | The resolved key is not an EC P-256 public key |
| `SSDKOVC04001` | The signature is invalid |

Exceptions thrown by `keyResolver` are propagated unchanged.

### Function Usage

```java
VerifiedCredentialRevocation verified = tokenVerifier.verify(
        request.getRevocationToken(),
        (holderDid, keyId) -> holderKeyService.findAuthenticationKey(holderDid, keyId));
```

<br>

### 1.4.2 Revocation Token Rules

| Part | Field | Rule |
|------|-------|------|
| Header | `typ` | `opendid-credential-revocation+jwt` |
| Header | `alg` | `ES256` (P-256 key) |
| Header | `kid` | DID URL (`did:...` followed by `#fragment` or `?query`) whose DID equals `iss` |
| Claims | `iss` | Holder DID; required |
| Claims | `iat` | Required; must not be more than 60 seconds in the future |
| Claims | `exp` | Required; later than `iat` and at most 5 minutes after it; expired when more than 60 seconds in the past |
| Claims | `nonce` | Required; the SDK returns it but does not check it |
| Claims | `credential_status.status_list.uri` | Required; Status List URI of the credential |
| Claims | `credential_status.status_list.idx` | Required; non-negative integer |

`aud` is not checked, and other claims are ignored.

```json
// Header
{ "typ": "opendid-credential-revocation+jwt", "alg": "ES256", "kid": "did:omn:holder?versionId=1#auth" }
// Payload
{
  "iss": "did:omn:holder",
  "iat": 1792540800,
  "exp": 1792541100,
  "nonce": "wKX1a3cR8mQh0n2VYb5tFg",
  "credential_status": {
    "status_list": { "uri": "https://issuer.example.com/status-lists/1", "idx": 42 }
  }
}
```

<br>

### 1.4.3 Integrator Responsibilities

The SDK does not register a revocation endpoint. To offer holder-initiated revocation, the integrator must:

1. Expose an endpoint (path of its choice) that accepts `CredentialRevocationRequest`, and advertise its URL as `credential_revocation_endpoint` in the Issuer Metadata file.
2. Call `CredentialRevocationTokenVerifier.verify` with a `CredentialRevocationKeyResolver` that returns only keys the holder DID authorizes (for example, `authentication` keys in the DID Document).
3. Find the issuance by `statusListUri` and `statusListIndex`, and reject it unless it is `ISSUED`.
4. Reject the request unless `holderDid` equals the holder DID stored at issuance. Persist that DID by overriding the 4-argument `CredentialStatusLifecycle.allocate` ([2.6](#26-credential-status-spi)).
5. Consume `nonce` with `CNonceStore.consume` to block replay. The holder obtains the nonce from the nonce endpoint, and a `false` result must reject the request.
6. Change the status to `INVALID` through the persistence layer (which applies the transition rules and history), and return `CredentialRevocationResponse`.

The example server's `JpaCredentialStatusLifecycle` implements only the 3-argument `allocate`, so it does not store the holder DID, and `CredentialIssuanceView` has no holder DID field.

```java
@PostMapping("/credential-revocation") // path chosen by the integrator
public CredentialRevocationResponse revoke(@RequestBody CredentialRevocationRequest request)
        throws OID4VCIException {
    VerifiedCredentialRevocation verified =
            tokenVerifier.verify(request.getRevocationToken(), holderKeyResolver);

    // Integrator lookup: issuance with this status reference in ISSUED state
    Issuance issuance = issuances.findIssued(verified.statusListUri(), verified.statusListIndex());
    if (!verified.holderDid().equals(issuance.subjectDid())) {
        throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_REVOCATION_INVALID_REQUEST, "holder mismatch");
    }
    if (!cNonceStore.consume(verified.nonce())) {
        throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_PROOF_INVALID_NONCE);
    }
    Instant revokedAt = issuances.changeStatus(issuance, CredentialStatus.INVALID, verified.holderDid());

    return new CredentialRevocationResponse(
            new CredentialRevocationResponse.CredentialStatusResult(
                    new CredentialRevocationResponse.StatusListReference(
                            verified.statusListUri(), verified.statusListIndex()),
                    CredentialStatus.INVALID.name()),
            revokedAt);
}
```

<br>

# 2. Interfaces (SPI)

## 2.1 UserDataProvider
`Interface for providing user claim data to be included in the credential.`

```java
public interface UserDataProvider {
    Map<String, Object> getUserClaims(String userId, String credentialType);
}
```

## 2.2 KeyDataProvider
`Interface for providing key information (Private Key, Public Key, etc.) required for VC signing.`

```java
public interface KeyDataProvider {
    IssuerKeyInfo getKeyInfo(String userId, String credentialType);
}
```

`IssuerKeyInfo` is `org.omnione.did.oid4vc.formatter.oid4vci.generator.dto.IssuerKeyInfo` from the formatter jar; `ProtocolIssuer` uses the same type.
`CompactStatusListJwtSigner` calls `getKeyInfo("status-list", "StatusList")` to obtain the Status List signing key ([2.8](#28-status-list-spi)).

## 2.3 ProtocolIssuer
`Interface responsible for actually generating the VC according to specific protocol flows.`

```java
public interface ProtocolIssuer {
    boolean supports(String format);
    Object issueCredential(Map<String, Object> claims, IssuerKeyInfo keyInfo) throws OID4VCIException;
}
```

## 2.4 CredentialConfigurationSource
`Resolves credential configurations by configuration ID or credential identifier. YAML, DB, and composite implementations can be supplied.`

```java
public interface CredentialConfigurationSource {
    Optional<CredentialConfigurationDefinition> findByConfigId(String configId);
    Optional<CredentialConfigurationDefinition> findByIdentifier(String identifier);
    List<CredentialConfigurationDefinition> findAll();
}
```

## 2.5 Store Interfaces
- `CredentialOfferStore`: Saves and consumes `PreAuthorizeResponse` values by request ID.
- `SessionStore`: Saves and consumes issuer state, pre-authorized codes, and deferred requests.
- `CNonceStore`: Saves, checks, removes, and consumes c_nonce values.

The SDK registers in-memory implementations only when no bean of the same type exists.

```java
public interface CNonceStore {
    void save(String cNonce);
    boolean contains(String cNonce);
    void remove(String cNonce);

    default boolean consume(String cNonce) {
        if (!contains(cNonce)) {
            return false;
        }
        remove(cNonce);
        return true;
    }
}
```

`consume` returns `true` only when the c_nonce existed and was removed. `issueCredential` calls it once per request ([1.1.3](#113-issuecredential)).
The default method runs `contains` and then `remove`, which is not atomic: two concurrent requests can both succeed with the same c_nonce.
Neither `InMemoryCNonceStore` nor the example server's `JpaCNonceStore` overrides it.
For multi-instance deployments, override `consume` with one atomic operation, such as a conditional delete or a row lock.

```java
// Atomic consume with a single conditional DELETE
@Modifying
@Query("delete from Oid4vcCnonceEntity c where c.cnonce = :cnonce")
int deleteByCnonceAtomically(@Param("cnonce") String cnonce);

@Override
@Transactional
public boolean consume(String cNonce) {
    return repository.deleteByCnonceAtomically(cNonce) == 1;
}
```

## 2.6 Credential Status SPI

```java
public interface CredentialStatusLifecycle {
    Optional<CredentialStatusAllocation> allocate(
        String userId, String configId, String format) throws OID4VCIException;

    default Optional<CredentialStatusAllocation> allocate(
        String userId, String subjectDid, String configId, String format)
        throws OID4VCIException {
        return allocate(userId, configId, format);
    }

    void markIssued(String issuanceId, Object credential) throws OID4VCIException;
    void markFailed(String issuanceId, String failureCode, String failureMessage)
        throws OID4VCIException;
}
```

The SDK calls the 4-argument `allocate` for `dc+sd-jwt*` and `mso_mdoc*` configurations, passing the holder DID proven by the `kid` proof as `subjectDid`.
The default delegates to the 3-argument method and drops `subjectDid`, so existing implementations still compile.
Override the 4-argument method to persist `subjectDid` when holder-initiated revocation is supported ([1.4.3](#143-integrator-responsibilities)).
Returning `Optional.empty()` issues the credential without a status reference.
`markIssued` is called after generation (and, for SD-JWT, after the status claim check). `markFailed` is called when generation, the status claim check, or `markIssued` fails, and a failed allocation must not be reused.

`CredentialStatusAllocation` contains the issuance ID, absolute Status List URI,
and non-negative list index ([3.8](#38-status-list-models)). Persistence implementations must allocate indexes
and perform state transitions atomically. When no list is available, the example implementation fails with `SSDKOVC07001` (HTTP 409).

## 2.7 ProofKeyResolver

### Class Name
`ProofKeyResolver` (`org.omnione.did.oid4vc.oid4vci.spi`)

### Function Name
`resolve`

### Function Introduction
`Resolves the public key and holder DID for the kid of a JWT proof. It is an optional bean; no implementation ships in the SDK or the example server.`

### Input Parameters

| Parameter | Type | Description | **M/O** | **Note** |
|-----------|------|-------------|---------|----------|
| keyId | String | `kid` header of the JWT proof, as received | M | Usually a DID URL such as `did:omn:holder#key-1` |

### Output Parameters

| Type | Description | **M/O** | **Note** |
|------|-------------|---------|----------|
| ResolvedProofKey | `subjectDid`: holder DID that controls the key; `publicJwk`: public JWK (EC or RSA) as a `Map` | M | |

### Function Declaration

```java
public interface ProofKeyResolver {

    ResolvedProofKey resolve(String keyId) throws OID4VCIException;

    record ResolvedProofKey(String subjectDid, Map<String, Object> publicJwk) {
    }
}
```

`CredentialService` receives the bean through optional setter injection (`@Autowired(required = false)`).
`publicJwk` verifies the proof signature and is bound into the credential as `IssuerKeyInfo.proofJwk`.
`subjectDid` is used for the same-holder check, the DID requirement of status-enabled formats, and `CredentialStatusLifecycle.allocate`.
The implementation must return only keys that the DID authorizes (for example, keys referenced from the DID Document `authentication`).
Throw `OID4VCIException` (for example `SSDKOVC03000`) when the key cannot be resolved; it is propagated to the caller.
Without this bean, every `kid` proof is rejected and `dc+sd-jwt*` / `mso_mdoc*` credentials cannot be issued.

### Function Usage

```java
@Component
public class DidProofKeyResolver implements ProofKeyResolver {

    @Override
    public ResolvedProofKey resolve(String keyId) throws OID4VCIException {
        int fragment = keyId.indexOf('#');
        if (!keyId.startsWith("did:") || fragment < 0) {
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_PROOF_INVALID,
                    "The proof 'kid' must be a DID URL with a key fragment.");
        }
        String holderDid = keyId.substring(0, fragment);
        // Integrator lookup: P-256 key listed in the DID Document 'authentication'
        ECPublicKey key = didDocumentService.findAuthenticationKey(holderDid, keyId);
        Map<String, Object> jwk = new ECKey.Builder(Curve.P_256, key).keyID(keyId).build().toJSONObject();
        return new ResolvedProofKey(holderDid, jwk);
    }
}
```

## 2.8 Status List SPI

`DefaultStatusListTokenService` combines the following interfaces ([1.3.2](#132-statuslisttokenservicegenerate)).

```java
@FunctionalInterface
public interface StatusListSnapshotSource {
    Optional<StatusListSnapshot> findById(String listId);
}

public interface StatusListJwtSigner {
    String sign(String signingKeyId, Map<String, Object> claims) throws OID4VCIException;
}

public interface StatusListEncoder {
    EncodedStatusList encode(int bits, long capacity, Map<Long, Integer> statuses);
}

public interface StatusListTokenService {
    StatusListToken generate(String statusListId) throws OID4VCIException;
}
```

| Interface | SDK default | Description |
|-----------|-------------|-------------|
| `StatusListSnapshotSource` | None | Returns the descriptor and the index-to-status map of a list. A bean is required outside the `local` profile. An empty result returns `SSDKOVC07000` (HTTP 404). The example `JpaStatusListSnapshotSource` treats `listId` as the numeric database ID and also returns disabled lists. |
| `StatusListJwtSigner` | `CompactStatusListJwtSigner` | Signs the claims as an ES256 JWS. |
| `StatusListEncoder` | `TokenStatusListEncoder` | Packs `bits` per index, least significant bit first, into `ceil(capacity × bits / 8)` bytes, compresses them with ZLIB/DEFLATE, and base64url-encodes them without padding. |
| `StatusListTokenService` | `DefaultStatusListTokenService` (`@Profile("!local")`) | Builds and signs the Status List Token. |

`CompactStatusListJwtSigner` works as follows:

- It obtains the key with `KeyDataProvider.getKeyInfo("status-list", "StatusList")`.
- `IssuerKeyInfo.issuerKeyAlgorithm` must be `Secp256r1` (`SSDKOVC04003` otherwise), and `compactSigner` and a non-blank `issuerKid` are required.
- The header is `{"alg":"ES256","kid":<issuerKid>,"typ":"statuslist+jwt"}`.
- It passes the SHA-256 digest of the signing input to `CompactSigner.sign(signingKeyId, digest)`, which must return a 64-byte `R || S` signature. `signingKeyId` is the list's `StatusListDescriptor.signingKeyId`.
- Signing failures return `SSDKOVC04000`.

`CompactStatusListJwtSigner` and `TokenStatusListEncoder` are plain `@Component` beans without a missing-bean condition. To replace one, register your implementation as `@Primary`.

## 2.9 CredentialRevocationKeyResolver

```java
@FunctionalInterface
public interface CredentialRevocationKeyResolver {
    PublicKey resolve(String holderDid, String keyId) throws OID4VCIException;
}
```

`CredentialRevocationTokenVerifier.verify` receives the resolver as an argument; it is not looked up as a bean.
`holderDid` is the token `iss`, and `keyId` is the token `kid`.
Return an EC P-256 public key that `holderDid` authorizes for authentication. Other key types fail with `SSDKOVC08003`.
Throw `OID4VCIException` (for example `SSDKOVC08003`) when the key cannot be resolved.

<br>

# 3. Data Classes

## 3.1 CredentialRequest
`Data for a credential issuance request received from a client.`

| Property | Type | Description |
|----------|------|-------------|
| credential_configuration_id | String | The ID of the requested credential configuration. Exactly one of this and `credential_identifier` is required |
| credential_identifier | String | Credential identifier |
| proofs | Proofs | Proof of possession data |
| credential_response_encryption | CredentialResponseEncryption | Wallet key and algorithms for encrypting the response. Used only when the Issuer Metadata requires encryption |

**CredentialResponseEncryption**

| Property | Type | Description |
|----------|------|-------------|
| jwk | Map\<String, Object\> | Wallet EC public JWK; required when encryption is required |
| alg | String | `ECDH-ES` or `ECDH-ES+A256KW`; falls back to the JWK `alg` or to the metadata |
| enc | String | `A256GCM` (default) |

## 3.2 Proofs
`Container for various types of proofs.`

| Property | Type | Description |
|----------|------|-------------|
| jwt | List\<String\> | JWT-based proofs |
| di_vp | List\<String\> | DI-VP based proofs |
| attestation | List\<String\> | Attestation-based proofs |

## 3.3 CredentialResponse
`Response data returned to the client upon successful credential issuance.`

| Property | Type | Description |
|----------|------|-------------|
| credentials | List\<Credential\> | List of issued credentials |
| notification_id | String | Identifier used for a subsequent notification |

## 3.4 IssuerMetadataResponse
`Metadata response data defining the Issuer's information.`

The SDK reads this object from the JSON file at `issuer.data-dir` / `issuer.metadata-file-path`. `null` fields are omitted from the response.

| Property | Type | Description |
|----------|------|-------------|
| credential_issuer | String | Issuer identifier URL |
| authorization_servers | List\<String\> | Authorization Server identifiers |
| credential_offer_endpoint | String | Credential Offer endpoint |
| credential_endpoint | String | Credential issuance endpoint |
| nonce_endpoint | String | c_nonce endpoint |
| credential_revocation_endpoint | String | Holder-initiated revocation endpoint exposed by the integrator ([1.4](#14-credential-revocation)) |
| deferred_credential_endpoint | String | Deferred credential endpoint |
| notification_endpoint | String | Notification endpoint |
| credential_request_encryption | CredentialRequestEncryption | Request encryption metadata (advertised only; the SDK does not decrypt credential requests) |
| credential_response_encryption | CredentialResponseEncryption | Response encryption metadata ([1.1.3](#113-issuecredential)) |
| display | List\<IssuerDisplay\> | Issuer display information |
| grants_supported | Map\<String, Object\> | Supported grants |
| batch_credential_issuance | BatchCredentialIssuance | Batch issuance metadata |
| credential_configurations_supported | Map\<String, Object\> | List of supported credential configurations |

**CredentialRequestEncryption**

| Property | Type | Description |
|----------|------|-------------|
| enc_values_supported | List\<String\> | Supported content encryption algorithms |
| encryption_required | boolean | Whether request encryption is required |
| jwks | Map\<String, Object\> | Issuer keys for request encryption |

**CredentialResponseEncryption**

| Property | Type | Description |
|----------|------|-------------|
| encryption_required | boolean | `true` makes `issueCredential` return a compact JWE |
| alg_values_supported | List\<String\> | Allowed key management algorithms; empty means no restriction |
| enc_values_supported | List\<String\> | Allowed content encryption algorithms; empty means no restriction |

**IssuerDisplay** / **Logo** / **BatchCredentialIssuance**

| Class | Property | Type | Description |
|-------|----------|------|-------------|
| IssuerDisplay | locale | String | Display locale |
| IssuerDisplay | name | String | Display name |
| IssuerDisplay | logo | Logo | Logo |
| Logo | uri | String | Logo URI |
| Logo | alt_text | String | Alternative text |
| BatchCredentialIssuance | batch_size | Integer | Maximum batch size |

## 3.5 PreAuthorizeResponse
`Pre-Authorized Code information received from the Authorization Server.`

| Property | Type | Description |
|----------|------|-------------|
| preAuthorizedCode | String | Pre-authorized code returned by the Authorization Server |
| expiresIn | int | Expiration time in seconds |
| userPin | String | Transaction code supplied to the user, when required |
| configurationId | String | Credential configuration associated with the offer |

## 3.6 DeferredIssuanceResponse
`Response returned when credential issuance is deferred.`

| Property | Type | Description |
|----------|------|-------------|
| transaction_id | String | Transaction identifier for deferred issuance |
| interval | long | Polling interval in seconds |

## 3.7 NotificationRequest
`Request data for notification events.`

| Property | Type | Description |
|----------|------|-------------|
| notification_id | String | Notification identifier |
| event | String | Event type |
| event_description | String | Description of the event |

## 3.8 Status List Models
`Records and enums used by the Status List SPI. Constructors reject invalid values with IllegalArgumentException.`

**CredentialStatus** (enum)

| Value | Status value | Description |
|-------|--------------|-------------|
| VALID | 0 | Valid |
| INVALID | 1 | Revoked; terminal |
| SUSPENDED | 2 | Suspended; can return to `VALID` |
| RESERVED | 3 | Reserved; terminal; needs `bits` of 2 or more |

**CredentialStatusAllocation** (record)

| Property | Type | Description |
|----------|------|-------------|
| issuanceId | String | Issuance identifier; not blank |
| uri | String | Absolute Status List URI |
| index | long | Index in the list; 0 or greater |

**StatusListDescriptor** (record)

| Property | Type | Description |
|----------|------|-------------|
| id | String | List identifier; not blank |
| uri | String | Absolute Status List URI (token `sub`) |
| format | String | Credential format; not blank |
| signingKeyId | String | Key ID passed to `StatusListJwtSigner`; not blank |
| bits | int | 1, 2, 4, or 8 |
| capacity | long | Number of indexes; greater than 0 |
| ttlSeconds | long | Token TTL; greater than 0 |
| version | long | List version; 0 or greater |

**StatusListSnapshot** (record)

| Property | Type | Description |
|----------|------|-------------|
| descriptor | StatusListDescriptor | List descriptor |
| statuses | Map\<Long, Integer\> | Index-to-status map; each index is below `capacity` and each value fits in `bits`. Missing indexes encode as 0 (`VALID`) |

**StatusListToken** (record)

| Property | Type | Description |
|----------|------|-------------|
| value | String | Compact Status List Token; not blank |
| ttlSeconds | long | TTL used for `Cache-Control`; greater than 0 |

**EncodedStatusList** (record)

| Property | Type | Description |
|----------|------|-------------|
| bits | int | Bits per status |
| encodedList | String | Compressed and base64url-encoded status array (token `status_list.lst`) |

## 3.9 CredentialRevocationRequest
`Request body for an integrator-provided revocation endpoint.`

| Property | Type | Description |
|----------|------|-------------|
| revocation_token | String | Holder-signed revocation token ([1.4.2](#142-revocation-token-rules)) |

## 3.10 CredentialRevocationResponse
`Response body for an integrator-provided revocation endpoint (record).`

| Property | Type | Description |
|----------|------|-------------|
| credential_status.status_list.uri | String | Status List URI of the revoked credential |
| credential_status.status_list.idx | long | Index of the revoked credential |
| credential_status.status | String | New status name, e.g. `INVALID` |
| revoked_at | Instant | Revocation time |

```json
{
  "credential_status": {
    "status_list": { "uri": "https://issuer.example.com/status-lists/1", "idx": 42 },
    "status": "INVALID"
  },
  "revoked_at": "2026-10-21T01:00:00Z"
}
```

## 3.11 VerifiedCredentialRevocation
`Result of CredentialRevocationTokenVerifier.verify (record).`

| Property | Type | Description |
|----------|------|-------------|
| holderDid | String | Token `iss` |
| keyId | String | Token `kid` |
| nonce | String | Token `nonce`; the caller must consume it |
| statusListUri | String | `credential_status.status_list.uri` |
| statusListIndex | long | `credential_status.status_list.idx` |
| issuedAt | Instant | Token `iat` |
| expiresAt | Instant | Token `exp` |
