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
- Date: 2026-06-19
- Version: v1.1.0

| Version | Date       | Changes                   |
| ------- | ---------- | ------------------------- |
| v1.0.0  | 2026-02-02 | Initial release           |
| v1.1.0  | 2026-06-19 | Synchronized public APIs, SPI types, and data models with the SDK source |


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
- [2. Interfaces (SPI)](#2-interfaces-spi)
    - [2.1 UserDataProvider](#21-userdataprovider)
    - [2.2 KeyDataProvider](#22-keydataprovider)
    - [2.3 ProtocolIssuer](#23-protocolissuer)
    - [2.4 CredentialConfigurationSource](#24-credentialconfigurationsource)
    - [2.5 Store Interfaces](#25-store-interfaces)
    - [2.6 Credential Status SPI](#26-credential-status-spi)
- [3. Data Classes](#3-data-classes)
    - [3.1 CredentialRequest](#31-credentialrequest)
    - [3.2 Proofs](#32-proofs)
    - [3.3 CredentialResponse](#33-credentialresponse)
    - [3.4 IssuerMetadataResponse](#34-issuermetadataresponse)
    - [3.5 PreAuthorizeResponse](#35-preauthorizeresponse)
    - [3.6 DeferredIssuanceResponse](#36-deferredissuanceresponse)
    - [3.7 NotificationRequest](#37-notificationrequest)

<div style="page-break-after: always;"></div>

## Overview

This document defines the Server SDK API for implementing the **OpenID for Verifiable Credential Issuance (OID4VCI)** protocol. It is designed to help Issuer server developers efficiently implement VC (Verifiable Credential) issuance functionality.

### Key Features
- Credential Offer generation and management (Pre-Authorized & Authorization Code Flow)
- Processing of credential issuance requests and Proof validation
- Deferred issuance DTO and store contracts (the current service issues immediately)
- Provision of Issuer Metadata and dynamic endpoint management
- Support for various VC formats (SD-JWT, OpenDID VC, etc.)
- Token Status List issuance for SD-JWT and mdoc, including lifecycle persistence and administration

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
`Processes a credential issuance request. Validates the Access Token and Proof, then generates and returns the actual VC.`

### Input Parameters

| Parameter | Type | Description | **M/O** | **Note** |
|-----------|------|-------------|---------|----------|
| request | CredentialRequest | Issuance request details (Format, Proof, etc.) | M | |
| accessToken | Jwt | Access Token issued by the Authorization Server | M | |

### Output Parameters

| Type | Description | **M/O** | **Note** |
|------|-------------|---------|----------|
| Object | Issued VC or DeferredIssuanceResponse | M | Immediate or deferred issuance result |

### Function Declaration

```java
public Object issueCredential(CredentialRequest request, Jwt accessToken) throws OID4VCIException
```

<br>

### 1.1.4 getDeferredCredential

### Class Name
`CredentialService`

### Function Name
`getDeferredCredential`

### Function Introduction
`Returns the actual VC for a previously deferred credential issuance request.`

### Input Parameters

| Parameter | Type | Description | **M/O** | **Note** |
|-----------|------|-------------|---------|----------|
| transactionId | String | Deferred issuance transaction ID | M | |
| accessToken | Jwt | Valid Access Token | M | |

### Output Parameters

| Type | Description | **M/O** | **Note** |
|------|-------------|---------|----------|
| CredentialResponse | Issued VC information | M | |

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
`Generates and returns a new c_nonce to be used for Proof validation.`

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

Token Status List support is enabled for `dc+sd-jwt*` and `mso-mdoc*`
configurations when a `CredentialStatusLifecycle` implementation is registered.
The SDK allocates an index before generation, embeds the status reference in the
signed credential, and records either `ISSUED` or `FAILED`.

| Method and path | Access | Description |
|-----------------|--------|-------------|
| `GET /status-lists/{listId}` | Public | Returns `application/statuslist+jwt` with public cache headers |
| `GET /admin/credentials/{issuanceId}` | `SCOPE_credential_admin` | Gets one issuance |
| `GET /admin/credentials?userId=...` | `SCOPE_credential_admin` | Lists a user's issuances |
| `GET /admin/credentials/{issuanceId}/status-history` | `SCOPE_credential_admin` | Gets audit history |
| `PUT /admin/credentials/{issuanceId}/status` | `SCOPE_credential_admin` | Changes status with a reason |
| `POST /admin/status-lists/rotate` | `SCOPE_credential_admin` | Rotates a list signing key |
| `POST /admin/status-lists/deactivate-expired` | `SCOPE_credential_admin` | Deactivates expired lists |

The public endpoint can be disabled with
`issuer.status-list.endpoint-enabled=false`. Status values are `VALID`,
`INVALID`, `SUSPENDED`, and `RESERVED`.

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
- `CNonceStore`: Saves, checks, and removes valid c_nonce values.

## 2.6 Credential Status SPI

```java
public interface CredentialStatusLifecycle {
    Optional<CredentialStatusAllocation> allocate(
        String userId, String configId, String format) throws OID4VCIException;
    void markIssued(String issuanceId, Object credential) throws OID4VCIException;
    void markFailed(String issuanceId, String failureCode, String failureMessage)
        throws OID4VCIException;
}
```

`CredentialStatusAllocation` contains the issuance ID, absolute Status List URI,
and non-negative list index. Persistence implementations must allocate indexes
and perform state transitions atomically.

<br>

# 3. Data Classes

## 3.1 CredentialRequest
`Data for a credential issuance request received from a client.`

| Property | Type | Description |
|----------|------|-------------|
| credential_configuration_id | String | The ID of the requested credential configuration |
| credential_identifier | String | Credential identifier |
| proofs | Proofs | Proof of possession data |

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

| Property | Type | Description |
|----------|------|-------------|
| credential_issuer | String | Issuer identifier URL |
| credential_endpoint | String | Credential issuance endpoint |
| credential_configurations_supported | Map | List of supported credential configurations |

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
