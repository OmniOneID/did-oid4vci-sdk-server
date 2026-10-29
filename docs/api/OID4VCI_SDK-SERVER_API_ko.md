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

- 주제: OID4VCI SDK Server API
- 작성: 김상준
- 일자: 2026-10-21
- 버전: v3.0.0

| 버전   | 일자       | 변경 내용                 |
| ------ | ---------- | -------------------------|
| v1.0.0 | 2026-02-02 | 초기 작성                 |
| v1.1.0 | 2026-06-19 | SDK 소스 기준 공개 API, SPI 타입 및 데이터 모델 동기화 |
| v3.0.0 | 2026-10-21 | Token Status List API 및 SPI, JWE 자격증명 응답, Holder DID Proof 규칙(`ProofKeyResolver`), 1회용 c_nonce, 자격증명 폐기 구성 요소 추가 및 mdoc Format 명칭을 `mso_mdoc` / `mso_mdoc-did`로 변경 |


<div style="page-break-after: always;"></div>

# 목차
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
    - [1.3 Status List 및 관리 API](#13-status-list-및-관리-api)
        - [1.3.1 GET /status-lists/{listId}](#131-get-status-listslistid)
        - [1.3.2 StatusListTokenService.generate](#132-statuslisttokenservicegenerate)
        - [1.3.3 자격증명 관리 Endpoint](#133-자격증명-관리-endpoint)
        - [1.3.4 Status List 관리 Endpoint](#134-status-list-관리-endpoint)
        - [1.3.5 자격증명 상태 전이 규칙](#135-자격증명-상태-전이-규칙)
    - [1.4 자격증명 폐기](#14-자격증명-폐기)
        - [1.4.1 CredentialRevocationTokenVerifier.verify](#141-credentialrevocationtokenverifierverify)
        - [1.4.2 폐기 토큰 규칙](#142-폐기-토큰-규칙)
        - [1.4.3 연동 서버 구현 사항](#143-연동-서버-구현-사항)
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
    - [3.8 Status List 모델](#38-status-list-모델)
    - [3.9 CredentialRevocationRequest](#39-credentialrevocationrequest)
    - [3.10 CredentialRevocationResponse](#310-credentialrevocationresponse)
    - [3.11 VerifiedCredentialRevocation](#311-verifiedcredentialrevocation)

<div style="page-break-after: always;"></div>

## 개요

본 문서는 **OpenID for Verifiable Credential Issuance (OID4VCI)** 프로토콜을 구현하기 위한 Server SDK API를 정의합니다.
발급자(Issuer) 서버 개발자가 VC(Verifiable Credential) 발급 기능을 효율적으로 구현할 수 있도록 지원합니다.

### 주요 기능
- Credential Offer 생성 및 관리 (Pre-Authorized & Authorization Code Flow)
- 자격증명 발급 요청 처리 및 Proof 검증(`ProofKeyResolver`로 확인하는 Holder DID Proof 및 1회용 c_nonce 포함)
- 지연 발급 DTO 및 Store 계약 제공(현재 서비스 구현은 즉시 발급)
- Issuer Metadata 제공 및 동적 엔드포인트 관리
- 다양한 VC 포맷 발급 지원: OpenDID VC(`open-did-vc`), SD-JWT VC(`dc+sd-jwt`, `dc+sd-jwt-did`), mdoc(`mso_mdoc`, `mso_mdoc-did`)
- 자격증명 응답의 선택적 JWE 암호화(`credential_response_encryption`)
- SD-JWT 및 mdoc용 Token Status List 발급, 상태 Lifecycle 저장 및 관리 기능
- Holder 요청 기반 자격증명 폐기를 위한 구성 요소 제공(토큰 검증기, Key Resolver SPI, DTO, `credential_revocation_endpoint` 메타데이터 필드)

본 문서에서 참조하는 오류 코드(`SSDKOVCxxyyy`)는 [OID4VCISDKError.md](OID4VCISDKError.md)에 정리되어 있습니다.
`GlobalExceptionHandler`는 `OID4VCIException`을 `{timestamp, status, error, message, path}` 형식으로 반환합니다. `error`는 오류 코드이며, HTTP Status는 오류 코드에 지정된 값(별도 표기가 없으면 400)입니다.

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
`클라이언트의 Credential Offer 요청을 처리합니다. 요청 ID에 따라 적절한 Grant 타입을 판별하여 Offer 정보를 반환합니다.`

### Input Parameters

| Parameter | Type | Description | **M/O** | **비고** |
|-----------|------|-------------|---------|---------|
| requestId | String | 요청 식별자 ('p' 시작: Pre-Auth, 'a' 시작: Auth Code) | M | |
| request | CredentialOfferRequest | Offer 요청 정보 | M | |
| configurationId | String | Offer에 포함할 Credential Configuration ID | M | |

### Output Parameters

| Type | Description | **M/O** | **비고** |
|------|-------------|---------|---------|
| CredentialOfferResponse | 생성된 Credential Offer 정보 | M | |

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
`테스트용 Credential Offer를 생성합니다. 인가 서버로부터 Pre-Authorized Code를 즉시 발급받아 테스트 환경을 구성합니다.`

### Input Parameters

| Parameter | Type | Description | **M/O** | **비고** |
|-----------|------|-------------|---------|---------|
| userId | String | 사용자 식별자 | M | |
| configurationId | String | Offer에 포함할 Credential Configuration ID | M | |

### Output Parameters

| Type | Description | **M/O** | **비고** |
|------|-------------|---------|---------|
| TestCredentialOfferResponse | 테스트용 Offer 정보 및 PIN 코드 | M | |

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
`자격증명 발급 요청을 처리합니다. Proof와 Access Token의 subject를 검증하고 VC를 생성한 뒤 CredentialResponse를 반환합니다. Issuer Metadata가 자격증명 응답 암호화를 요구하면 Compact JWE를 반환합니다.`

### Input Parameters

| Parameter | Type | Description | **M/O** | **비고** |
|-----------|------|-------------|---------|---------|
| request | CredentialRequest | 발급 요청 정보 (Configuration, Proof, 응답 암호화) | M | [3.1](#31-credentialrequest) 참조 |
| accessToken | Jwt | 인가 서버에서 발급한 Access Token | M | `sub`를 사용자 ID로 사용 |

### Output Parameters

| Type | Description | **M/O** | **비고** |
|------|-------------|---------|---------|
| Object | `CredentialResponse`. Issuer Metadata의 `credential_response_encryption.encryption_required`가 `true`이면 Compact JWE `String` | M | 지연 발급 분기(`DeferredIssuanceResponse`)는 현재 비활성화 |

### Function Declaration

```java
public Object issueCredential(CredentialRequest request, Jwt accessToken) throws OID4VCIException
```

### Proof Validation Rules

`credential_configuration_id`와 `credential_identifier` 중 정확히 하나만 있어야 합니다(`SSDKOVC99000`).
`proofs`가 없으면 Proof 검증을 건너뛰지만, 상태 관리 대상 Format에서는 허용되지 않습니다(규칙 8).
`proofs`에는 비어 있지 않은 Proof 유형이 정확히 하나만 있어야 합니다. 빈 객체는 `SSDKOVC03001`, 둘 이상의 유형은 `SSDKOVC03000`으로 실패합니다.
서명 검증은 `proofs.jwt`에만 적용되며, `di_vp` 및 `attestation`의 서명 검증은 아직 구현되지 않았습니다.

각 JWT Proof는 다음 순서로 처리됩니다.

| # | 규칙 | 오류 |
|---|------|------|
| 1 | JWT Header에는 `kid`, `jwk`, `x5c` 중 정확히 하나가 있어야 합니다. | `SSDKOVC03000` |
| 2 | `kid`: `ProofKeyResolver` Bean([2.7](#27-proofkeyresolver))으로 키를 확인합니다. 반환된 `publicJwk`로 서명을 검증하고, 반환된 `subjectDid`를 Holder DID로 사용합니다. `ProofKeyResolver` Bean이 없으면 `kid` Proof는 거부됩니다. | `SSDKOVC03000`(Resolver 없음), 서명 오류는 규칙 3과 동일 |
| 3 | `jwk`: Header에 포함된 EC 또는 RSA 공개키로 서명을 검증합니다. `jwk` Proof로는 Holder DID가 확정되지 않습니다. | `SSDKOVC04003`(키 유형), `SSDKOVC04001`(서명) |
| 4 | `x5c`: `issuer.data-dir` / `issuer.root-ca-file-name`(기본값 `rootCA.crt`)의 Root CA까지 인증서 체인을 검증하고, Leaf 인증서의 EC 키로 서명을 검증합니다. | `SSDKOVC03000` |
| 5 | 한 요청의 모든 `kid` Proof는 같은 Holder DID로 확인되어야 합니다. | `SSDKOVC03000` |
| 6 | `nonce` Claim이 있으면 `CNonceStore`에 있는 c_nonce와 일치해야 합니다. | `SSDKOVC03003` |
| 7 | Access Token에 `sub`가 있어야 합니다. | `SSDKOVC02004` |
| 8 | 상태 관리 대상 Format(`dc+sd-jwt*`, `mso_mdoc*`)은 확인된 `subjectDid`가 비어 있지 않은 `kid` Proof가 필요합니다. 이 검사는 `CredentialStatusLifecycle` Bean 등록 여부와 관계없이 적용되므로, 이 Format을 발급하려면 `ProofKeyResolver`가 필요합니다. | `SSDKOVC03000` |
| 9 | 모든 Proof와 검사를 통과하면 검증된 c_nonce를 `CNonceStore.consume`으로 한 번 소비합니다. 이미 소비되었거나 만료된 c_nonce는 거부되므로 c_nonce는 1회용입니다. | `SSDKOVC03003` |

`kid` 또는 `jwk` Proof의 키는 각각 `IssuerKeyInfo.proofJwk`로 설정되며, 키마다 자격증명이 하나씩 생성됩니다.
해당 키가 없으면 키 바인딩 없이 자격증명 하나를 생성합니다.
상태 관리 대상 Format에서는 Holder DID가 `CredentialStatusLifecycle.allocate(userId, subjectDid, configId, format)`([2.6](#26-credential-status-spi))에 전달됩니다.

### Credential Response Encryption

암호화 여부는 Issuer Metadata([3.4](#34-issuermetadataresponse))의 `credential_response_encryption`으로 결정됩니다.
해당 객체가 없거나 `encryption_required`가 `false`이면, 요청에 `credential_response_encryption`이 있어도 SDK는 `CredentialResponse`를 반환합니다.
`encryption_required`가 `true`인 경우:

- 요청의 `credential_response_encryption.jwk`는 필수이며 EC 공개키여야 합니다(`SSDKOVC02000`).
- `alg`는 요청의 `alg`, JWK의 `alg` 순으로 사용합니다. 둘 다 없으면 `alg_values_supported`에서 `ECDH-ES+A256KW` 또는 `ECDH-ES`를 선택합니다(목록이 비어 있으면 `ECDH-ES+A256KW`). `ECDH-ES`와 `ECDH-ES+A256KW`만 허용됩니다.
- `enc`는 요청 값을 사용하며 기본값은 `A256GCM`입니다. `A256GCM`만 허용됩니다.
- 비어 있지 않은 `alg_values_supported` / `enc_values_supported` 목록에 없는 값은 거부됩니다(`SSDKOVC02000`).
- JWE Payload는 JSON으로 직렬화한 `CredentialResponse`입니다. JWK에 `kid`가 있으면 JWE Header에 복사합니다. 암호화 실패 시 `SSDKOVC02003`을 반환합니다.

SDK는 Compact Serialization 문자열만 반환합니다. HTTP Content Type(OID4VCI는 `application/jwt` 사용) 설정은 Controller에서 처리해야 합니다.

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
    // 암호화된 응답: Compact JWE를 Content-Type application/jwt로 반환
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
`지연 발급 트랜잭션에 저장된 자격증명 요청을 소비하고 issueCredential과 같은 규칙으로 발급합니다.`

### Input Parameters

| Parameter | Type | Description | **M/O** | **비고** |
|-----------|------|-------------|---------|---------|
| transactionId | String | 지연 발급 트랜잭션 ID | M | 없으면 `SSDKOVC02005` |
| accessToken | Jwt | 유효한 Access Token | M | |

### Output Parameters

| Type | Description | **M/O** | **비고** |
|------|-------------|---------|---------|
| Object | `CredentialResponse`. 응답 암호화가 필요하면 Compact JWE `String` | M | [1.1.3](#113-issuecredential)과 동일 |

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
`발급자 메타데이터 정보를 반환합니다.`

### Output Parameters

| Type | Description | **M/O** | **비고** |
|------|-------------|---------|---------|
| IssuerMetadataResponse | 발급자 메타데이터 객체 | M | |

<br>

### 1.1.6 handleNonce

### Class Name
`CredentialService`

### Function Name
`handleNonce`

### Function Introduction
`새로운 c_nonce를 생성하여 CNonceStore.save로 저장한 뒤 반환합니다. 해당 c_nonce를 포함한 Proof가 승인되면 한 번 소비됩니다.`

### Output Parameters

| Type | Description | **M/O** | **비고** |
|------|-------------|---------|---------|
| NonceResponse | 생성된 Nonce 정보 | M | |

<br>

### 1.1.7 handleNotification

### Class Name
`CredentialService`

### Function Name
`handleNotification`

### Function Introduction
`월렛으로부터의 알림(예: VC 저장 성공 등)을 처리합니다.`

### Input Parameters

| Parameter | Type | Description | **M/O** | **비고** |
|-----------|------|-------------|---------|---------|
| request | NotificationRequest | 알림 상세 정보 | M | |

### Function Declaration

```java
public void handleNotification(NotificationRequest request)
```

<br>

### 1.1.8 createCredentialOffer

Pre-Authorized 또는 Authorization Code Flow의 Offer를 생성합니다. Authorization Code 전용 Overload는 다른 Grant Type을 거부합니다.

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
`사용자 식별자와 Grant 타입을 기반으로 Credential Offer URI와 QR 코드 데이터를 생성합니다.`

### Input Parameters

| Parameter | Type | Description | **M/O** | **비고** |
|-----------|------|-------------|---------|---------|
| userId | String | 사용자 식별자 | M | |
| grantType | String | 권한 부여 방식 (pre-authorized_code 등) | M | |
| offerType | String | `value`이면 Offer를 내장하고, 그 외에는 `credential_offer_uri` 사용 | M | |
| scheme | String | URI Scheme. 비어 있으면 `openid-credential-offer://` 사용 | O | |
| configurationId | String | Offer에 포함할 Credential Configuration ID | M | |

### Output Parameters

| Type | Description | **M/O** | **비고** |
|------|-------------|---------|---------|
| Map\<String, Object\> | 생성된 QR 이미지 및 URL 데이터 | M | |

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

`boolean txCodeRequired`를 추가로 받는 오버로드가 제공됩니다. Pre-Authorized
Flow에서 `true`이면 Authorization Server에 Transaction Code를 요청하고
`false`이면 Code 없이 Offer를 생성합니다. 기존 오버로드의 기본값은
`true`입니다.

<br>

### 1.2.2 getCredentialIdentifier

Credential Configuration ID에 설정된 Credential Identifier 목록을 반환합니다.

```java
public List<String> getCredentialIdentifier(String credentialConfigurationId)
```

### 1.2.3 generateQrFromUri

기존 URI로 QR 이미지 데이터를 생성합니다.

```java
public Map<String, Object> generateQrFromUri(String uri)
    throws IOException, WriterException
```

<br>

## 1.3 Status List 및 관리 API

`CredentialStatusLifecycle` 구현체가 등록된 경우 `dc+sd-jwt*` 및
`mso_mdoc*` Configuration에 Token Status List가 적용됩니다. SDK는 발급 전
인덱스를 할당하고(Holder DID 전달) 서명된 Credential에 상태 참조를 포함한 다음 `ISSUED`
또는 `FAILED` 상태를 기록합니다. SD-JWT는 `ISSUED`를 기록하기 전에
발급자 서명 Payload의 `status.status_list` Claim이 할당 정보와 일치하는지도 확인합니다.

공개 Endpoint([1.3.1](#131-get-status-listslistid))와 `StatusListTokenService`는 SDK에 포함됩니다.
관리 Endpoint([1.3.3](#133-자격증명-관리-endpoint), [1.3.4](#134-status-list-관리-endpoint))는 SDK가 아니라 예제 서버
(`CredentialManagementController`, `AdminStatusListController`)에 구현되어 있습니다.

| Method 및 경로 | 제공 위치 | 접근 권한 | 설명 |
|----------------|-----------|-----------|------|
| `GET /status-lists/{listId}` | SDK | Public | Public Cache Header와 함께 `application/statuslist+jwt` 반환 |
| `GET /admin/credentials/{issuanceId}` | 예제 서버 | `SCOPE_credential_admin` | 발급 정보 단건 조회 |
| `GET /admin/credentials?userId=...` | 예제 서버 | `SCOPE_credential_admin` | 사용자별 발급 목록 조회 |
| `GET /admin/credentials/{issuanceId}/status-history` | 예제 서버 | `SCOPE_credential_admin` | 상태 변경 이력 조회 |
| `PUT /admin/credentials/{issuanceId}/status` | 예제 서버 | `SCOPE_credential_admin` | 사유와 함께 상태 변경 |
| `POST /admin/status-lists/rotate` | 예제 서버 | `SCOPE_credential_admin` | Format의 활성 List를 새 List로 교체 |
| `POST /admin/status-lists/deactivate-expired` | 예제 서버 | `SCOPE_credential_admin` | 만료 List 비활성화 |

모든 Status List 구성 요소에는 `@Profile("!local")`이 지정되어 있어 `local` Profile에서는 생성되지 않습니다.
대상은 SDK의 `StatusListController`, `DefaultStatusListTokenService`와 예제 서버의
`JpaCredentialStatusLifecycle`, `JpaStatusListSnapshotSource`, 관리 Controller 및 Service,
`StatusListBootstrap`, `StatusListExpirationJob`입니다.
`CompactStatusListJwtSigner`와 `TokenStatusListEncoder`에는 Profile 제한이 없습니다.

### 1.3.1 GET /status-lists/{listId}

SDK의 `StatusListController`가 제공합니다. 이 Endpoint에는 CORS가 허용되어 있습니다.

| 항목 | 값 |
|------|----|
| 접근 권한 | Public |
| Path 변수 | `listId`: `StatusListSnapshotSource.findById`에 전달되는 식별자(예제 서버에서는 DB ID) |
| 응답 Body | Status List Token (Compact JWS) |
| Content-Type | `application/statuslist+jwt` |
| Cache-Control | `max-age=<ttlSeconds>, public` |
| 오류 | List가 없으면 `SSDKOVC07000` (HTTP 404) |
| 설정 | `issuer.status-list.endpoint-enabled=false`로 비활성화 (기본값 `true`) |

`DefaultStatusListTokenService`와 `CompactStatusListJwtSigner`가 생성하는 토큰 구조는 다음과 같습니다.

| 구분 | 필드 | 설명 |
|------|------|------|
| Header | `alg` | `ES256` |
| Header | `kid` | Status List 키의 `IssuerKeyInfo.issuerKid` |
| Header | `typ` | `statuslist+jwt` |
| Claims | `sub` | Status List URI (`StatusListDescriptor.uri`) |
| Claims | `iat` | 생성 시각 (Epoch 초, `Clock` Bean 기준) |
| Claims | `exp` | `iat + ttlSeconds` |
| Claims | `ttl` | `ttlSeconds` |
| Claims | `status_list.bits` | 상태당 Bit 수: 1, 2, 4, 8 |
| Claims | `status_list.lst` | ZLIB/DEFLATE로 압축하고 Padding 없이 base64url로 인코딩한 상태 배열 |

상태 값은 `VALID`(0), `INVALID`(1), `SUSPENDED`(2), `RESERVED`(3)입니다.
토큰을 생성할 때마다 Micrometer Counter `oid4vc.status.token.generated`(Tag `format`)가 증가합니다.

<br>

### 1.3.2 StatusListTokenService.generate

### Class Name
`StatusListTokenService` (기본 구현체: `DefaultStatusListTokenService`)

### Function Name
`generate`

### Function Introduction
`Status List Snapshot을 조회하여 인코딩하고 Status List Token으로 서명한 뒤 TTL과 함께 반환합니다.`

### Input Parameters

| Parameter | Type | Description | **M/O** | **비고** |
|-----------|------|-------------|---------|---------|
| statusListId | String | Status List 식별자 | M | 비어 있으면 `SSDKOVC99000` |

### Output Parameters

| Type | Description | **M/O** | **비고** |
|------|-------------|---------|---------|
| StatusListToken | 서명된 토큰과 TTL(초) | M | List가 없으면 `SSDKOVC07000` (HTTP 404) |

### Function Declaration

```java
StatusListToken generate(String statusListId) throws OID4VCIException
```

`DefaultStatusListTokenService`는 `StatusListSnapshotSource`, `StatusListEncoder`,
`StatusListJwtSigner`, `java.time.Clock`([2.8](#28-status-list-spi))을 사용합니다.
SDK는 다른 `Clock` Bean이 없을 때만 `Clock.systemUTC()`를 등록합니다.

<br>

### 1.3.3 자격증명 관리 Endpoint

예제 서버(`CredentialManagementController`, `JpaCredentialManagementService`)에 구현되어 있습니다.

| Method 및 경로 | 요청 | 응답 | 오류 |
|----------------|------|------|------|
| `GET /admin/credentials/{issuanceId}` | - | `CredentialIssuanceView` | `SSDKOVC07002` (404) |
| `GET /admin/credentials?userId={userId}` | - | `List<CredentialIssuanceView>`, 최신순 | `userId`가 비어 있으면 `SSDKOVC99000` |
| `GET /admin/credentials/{issuanceId}/status-history` | - | `List<CredentialStatusHistoryView>`, 오래된 순 | `SSDKOVC07002` (404) |
| `PUT /admin/credentials/{issuanceId}/status` | `CredentialStatusChangeRequest` | `CredentialIssuanceView` | `SSDKOVC07002` (404), `SSDKOVC07003` (400), `SSDKOVC07004` (400), `SSDKOVC99000`, `SSDKOVC99001` |

`PUT /admin/credentials/{issuanceId}/status`는 [1.3.5](#135-자격증명-상태-전이-규칙)의 전이 규칙을 따릅니다.
현재 상태와 같은 값을 요청하면 변경 없이 발급 정보를 반환합니다.
새 상태 값은 List의 `bits`에 들어가야 합니다(`SSDKOVC07004`). 예를 들어 `RESERVED`(3)는 `bits`가 2 이상이어야 합니다.
변경에 성공하면 List 버전이 증가하고, 인증된 Principal 이름을 `changedBy`로 하는 이력이 기록됩니다.

**CredentialStatusChangeRequest**

| Property | Type | Description | **M/O** |
|----------|------|-------------|---------|
| status | CredentialStatus | 새 상태: `VALID`, `INVALID`, `SUSPENDED`, `RESERVED` | M |
| reason | String | 변경 사유. 이력에 저장 | M |

```json
{ "status": "SUSPENDED", "reason": "Device reported lost" }
```

**CredentialIssuanceView**

| Property | Type | Description |
|----------|------|-------------|
| issuanceId | String | `allocate`가 반환한 발급 식별자 |
| userId | String | 사용자 ID (Access Token `sub`) |
| configId | String | Credential Configuration ID |
| format | String | Credential Format |
| statusListUri | String | Credential에 포함된 Status List URI |
| statusListIndex | long | Status List 내 Index |
| credentialStatus | CredentialStatus | 현재 상태 |
| issuanceState | IssuanceState | `ALLOCATED`, `ISSUED`, `FAILED` |
| issuedAt | LocalDateTime | `ISSUED`로 기록된 시각 |
| expiresAt | LocalDateTime | List 비활성화 판단에 사용하는 Credential 만료 시각. `null`이면 만료 없음 |
| statusChangedAt | LocalDateTime | 마지막 상태 변경 시각 |
| failedAt | LocalDateTime | `FAILED`로 기록된 시각 |
| failureCode | String | 실패 오류 코드 |
| failureMessage | String | 실패 메시지 |
| createdAt | LocalDateTime | 생성 시각 |
| updatedAt | LocalDateTime | 마지막 수정 시각 |

**CredentialStatusHistoryView**

| Property | Type | Description |
|----------|------|-------------|
| previousStatus | CredentialStatus | 변경 전 상태 |
| newStatus | CredentialStatus | 변경 후 상태 |
| reason | String | 요청에 포함된 사유 |
| changedBy | String | 변경한 Principal |
| changedAt | LocalDateTime | 변경 시각 |

<br>

### 1.3.4 Status List 관리 Endpoint

예제 서버(`AdminStatusListController`, `JpaStatusListOperationsService`)에 구현되어 있습니다.

**POST /admin/status-lists/rotate**

`format`의 활성 Status List를 모두 비활성화하고, 요청한 설정으로 새 활성 List 하나를 생성합니다.
이후 해당 Format의 신규 할당은 새 List를 사용합니다. 이미 발급된 Credential은 기존 참조를 유지하며,
비활성화된 List도 `GET /status-lists/{listId}`로 계속 조회할 수 있습니다.
`listUri`는 입력값 그대로 저장되어 새 List에서 할당된 Credential에 포함되므로,
새 List가 제공되는 URL이어야 합니다(예제 서버에서 `{listId}`는 `listId`로 반환되는 DB ID입니다).

| 요청 Property | Type | Description | **M/O** |
|---------------|------|-------------|---------|
| format | String | Credential Format. 예: `dc+sd-jwt`, `mso_mdoc` | M |
| listUri | String | 새 Status List의 절대 URI. 기존에 없는 값이어야 함 | M |
| signingKeyId | String | `StatusListJwtSigner.sign`에 전달할 키 ID | M |
| bits | int | 1, 2, 4, 8 중 하나 | M |
| capacity | long | Index 개수. 0보다 커야 함 | M |
| ttlSeconds | long | 토큰 TTL(초). 0보다 커야 함 | M |

| 응답 Property | Type | Description |
|---------------|------|-------------|
| listId | Long | 새 List의 DB ID |
| listUri | String | 새 List의 URI |
| signingKeyId | String | 새 List의 서명 키 ID |

오류: 잘못된 값은 `SSDKOVC07004` (400), 이미 존재하는 `listUri`는 `SSDKOVC07005` (409)입니다.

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

요청 Body 없이 호출하며, 비활성화한 List ID 목록(`List<Long>`)을 반환합니다.
활성 상태이고, Index를 하나 이상 할당했으며, `expiresAt`이 `null`이거나 미래인 `ISSUED`
Credential이 없는 List가 비활성화됩니다.
예제 서버는 같은 작업을 `issuer.status-list.deactivation-cron`
(기본값 `0 0 * * * *`, 매시 정각) 일정으로도 실행합니다.

예제 서버는 기동 시 활성 List가 없는 상태 관리 대상 Format마다 List를 하나씩 생성합니다(`issuer.status-list.bootstrap.*`).
관련 속성은 Integration Guide를 참고하십시오.

<br>

### 1.3.5 자격증명 상태 전이 규칙

SDK의 `CredentialStatusTransitionPolicy.isAllowed(current, requested)`가 허용되는 변경을 정의합니다.
현재 상태와 같은 상태 요청은 항상 허용되며 변경이 발생하지 않습니다.

| 현재 상태 | 변경 가능한 상태 |
|-----------|------------------|
| `VALID` | `SUSPENDED`, `INVALID` |
| `SUSPENDED` | `VALID`, `INVALID` |
| `INVALID` | 없음 (최종 상태) |
| `RESERVED` | 없음 (최종 상태) |

<br>

## 1.4 자격증명 폐기

SDK는 Holder 요청 기반 폐기를 위한 구성 요소를 제공합니다: `CredentialRevocationTokenVerifier`,
`CredentialRevocationKeyResolver` SPI([2.9](#29-credentialrevocationkeyresolver)), DTO
`CredentialRevocationRequest` / `CredentialRevocationResponse`([3.9](#39-credentialrevocationrequest), [3.10](#310-credentialrevocationresponse)),
`credential_revocation_endpoint` 메타데이터 필드([3.4](#34-issuermetadataresponse)), 오류 코드 `SSDKOVC08000`–`SSDKOVC08003`(HTTP 400).

**SDK와 예제 서버 모두 폐기 Endpoint를 제공하지 않습니다.** 연동 서버가 Endpoint를 노출하고 [1.4.3](#143-연동-서버-구현-사항)의 단계를 수행해야 합니다.

### 1.4.1 CredentialRevocationTokenVerifier.verify

### Class Name
`CredentialRevocationTokenVerifier` (Spring `@Service`, `Clock` Bean 사용)

### Function Name
`verify`

### Function Introduction
`Holder가 서명한 자격증명 폐기 토큰을 파싱하고 검증한 뒤 검증된 Claim을 반환합니다. Nonce 재사용 여부나 Holder 소유 여부는 확인하지 않으며 상태도 변경하지 않습니다.`

### Input Parameters

| Parameter | Type | Description | **M/O** | **비고** |
|-----------|------|-------------|---------|---------|
| compactToken | String | `CredentialRevocationRequest.revocation_token`의 Compact JWS | M | |
| keyResolver | CredentialRevocationKeyResolver | `iss`와 `kid`로 Holder 공개키를 확인 | M | 검증마다 한 번 호출 |

### Output Parameters

| Type | Description | **M/O** | **비고** |
|------|-------------|---------|---------|
| VerifiedCredentialRevocation | 검증된 Holder DID, 키 ID, Nonce, 상태 참조, 토큰 시각 | M | [3.11](#311-verifiedcredentialrevocation) 참조 |

### Function Declaration

```java
public VerifiedCredentialRevocation verify(
    String compactToken,
    CredentialRevocationKeyResolver keyResolver
) throws OID4VCIException
```

### Errors

| 오류 코드 | 조건 |
|-----------|------|
| `SSDKOVC08000` | `compactToken`이 비어 있거나 세 부분으로 된 Compact JWS가 아님, 또는 `keyResolver`가 `null` |
| `SSDKOVC08001` | [1.4.2](#142-폐기-토큰-규칙)의 Header 또는 Claim 규칙 위반, 또는 토큰 파싱 실패 |
| `SSDKOVC08002` | `exp`가 현재보다 60초를 넘게 지남 |
| `SSDKOVC08003` | 확인된 키가 EC P-256 공개키가 아님 |
| `SSDKOVC04001` | 서명이 유효하지 않음 |

`keyResolver`가 던진 예외는 그대로 전파됩니다.

### Function Usage

```java
VerifiedCredentialRevocation verified = tokenVerifier.verify(
        request.getRevocationToken(),
        (holderDid, keyId) -> holderKeyService.findAuthenticationKey(holderDid, keyId));
```

<br>

### 1.4.2 폐기 토큰 규칙

| 구분 | 필드 | 규칙 |
|------|------|------|
| Header | `typ` | `opendid-credential-revocation+jwt` |
| Header | `alg` | `ES256` (P-256 키) |
| Header | `kid` | DID 부분이 `iss`와 같은 DID URL (`did:...` 뒤에 `#fragment` 또는 `?query`) |
| Claims | `iss` | Holder DID. 필수 |
| Claims | `iat` | 필수. 현재보다 60초를 넘는 미래 시각은 불가 |
| Claims | `exp` | 필수. `iat` 이후이며 `iat`으로부터 최대 5분. 현재보다 60초를 넘게 지나면 만료 |
| Claims | `nonce` | 필수. SDK는 값을 반환만 하고 확인하지 않음 |
| Claims | `credential_status.status_list.uri` | 필수. Credential의 Status List URI |
| Claims | `credential_status.status_list.idx` | 필수. 0 이상의 정수 |

`aud`는 확인하지 않으며, 그 밖의 Claim은 무시합니다.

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

### 1.4.3 연동 서버 구현 사항

SDK는 폐기 Endpoint를 등록하지 않습니다. Holder 요청 기반 폐기를 제공하려면 연동 서버가 다음을 구현해야 합니다.

1. `CredentialRevocationRequest`를 받는 Endpoint(경로는 자유)를 노출하고, 해당 URL을 Issuer Metadata 파일의 `credential_revocation_endpoint`로 공개합니다.
2. Holder DID가 허용한 키만 반환하는 `CredentialRevocationKeyResolver`(예: DID Document의 `authentication` 키)로 `CredentialRevocationTokenVerifier.verify`를 호출합니다.
3. `statusListUri`와 `statusListIndex`로 발급 정보를 조회하고, `ISSUED` 상태가 아니면 거부합니다.
4. `holderDid`가 발급 시 저장한 Holder DID와 다르면 거부합니다. 이 DID는 4개 인자 `CredentialStatusLifecycle.allocate`([2.6](#26-credential-status-spi))를 Override하여 저장합니다.
5. 재사용을 막기 위해 `nonce`를 `CNonceStore.consume`으로 소비합니다. Holder는 Nonce Endpoint에서 Nonce를 받으며, 결과가 `false`이면 요청을 거부해야 합니다.
6. 전이 규칙과 이력을 처리하는 저장 계층을 통해 상태를 `INVALID`로 변경하고 `CredentialRevocationResponse`를 반환합니다.

예제 서버의 `JpaCredentialStatusLifecycle`은 3개 인자 `allocate`만 구현하므로 Holder DID를 저장하지 않으며, `CredentialIssuanceView`에도 Holder DID 필드가 없습니다.

```java
@PostMapping("/credential-revocation") // 연동 서버가 정하는 경로
public CredentialRevocationResponse revoke(@RequestBody CredentialRevocationRequest request)
        throws OID4VCIException {
    VerifiedCredentialRevocation verified =
            tokenVerifier.verify(request.getRevocationToken(), holderKeyResolver);

    // 연동 서버 조회: 해당 상태 참조를 가진 ISSUED 발급 정보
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
`자격증명에 포함될 사용자의 클레임 데이터를 제공하는 인터페이스입니다.`

```java
public interface UserDataProvider {
    Map<String, Object> getUserClaims(String userId, String credentialType);
}
```

## 2.2 KeyDataProvider
`VC 서명에 필요한 키 정보(개인키, 공개키 등)를 제공하는 인터페이스입니다.`

```java
public interface KeyDataProvider {
    IssuerKeyInfo getKeyInfo(String userId, String credentialType);
}
```

`IssuerKeyInfo`는 Formatter jar의 `org.omnione.did.oid4vc.formatter.oid4vci.generator.dto.IssuerKeyInfo`이며, `ProtocolIssuer`도 같은 타입을 사용합니다.
`CompactStatusListJwtSigner`는 Status List 서명 키를 얻기 위해 `getKeyInfo("status-list", "StatusList")`를 호출합니다([2.8](#28-status-list-spi)).

## 2.3 ProtocolIssuer
`특정 프로토콜 흐름에 따라 VC를 실제로 생성하는 역할을 하는 인터페이스입니다.`

```java
public interface ProtocolIssuer {
    boolean supports(String format);
    Object issueCredential(Map<String, Object> claims, IssuerKeyInfo keyInfo) throws OID4VCIException;
}
```

## 2.4 CredentialConfigurationSource
`Configuration ID 또는 Credential Identifier로 Credential Configuration을 조회합니다. YAML, DB 및 Composite 구현체를 제공할 수 있습니다.`

```java
public interface CredentialConfigurationSource {
    Optional<CredentialConfigurationDefinition> findByConfigId(String configId);
    Optional<CredentialConfigurationDefinition> findByIdentifier(String identifier);
    List<CredentialConfigurationDefinition> findAll();
}
```

## 2.5 Store Interfaces
- `CredentialOfferStore`: Request ID별 `PreAuthorizeResponse`를 저장하고 소비합니다.
- `SessionStore`: Issuer State, Pre-Authorized Code 및 지연 발급 요청을 저장하고 소비합니다.
- `CNonceStore`: c_nonce를 저장, 확인, 제거 및 소비합니다.

SDK는 같은 타입의 Bean이 없을 때만 In-Memory 구현체를 등록합니다.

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

`consume`은 c_nonce가 존재했고 제거된 경우에만 `true`를 반환합니다. `issueCredential`은 요청마다 한 번 호출합니다([1.1.3](#113-issuecredential)).
기본 메서드는 `contains` 후 `remove`를 실행하므로 원자적이지 않으며, 동시에 들어온 두 요청이 같은 c_nonce로 모두 성공할 수 있습니다.
`InMemoryCNonceStore`와 예제 서버의 `JpaCNonceStore`는 이 메서드를 Override하지 않습니다.
다중 인스턴스 환경에서는 조건부 삭제나 Row Lock 같은 단일 원자적 연산으로 `consume`을 Override하십시오.

```java
// 단일 조건부 DELETE를 사용한 원자적 consume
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

SDK는 `dc+sd-jwt*` 및 `mso_mdoc*` Configuration에 대해 4개 인자 `allocate`를 호출하며, `kid` Proof로 증명된 Holder DID를 `subjectDid`로 전달합니다.
기본 구현은 `subjectDid`를 버리고 3개 인자 메서드에 위임하므로 기존 구현체도 그대로 컴파일됩니다.
Holder 요청 기반 폐기를 지원하려면 4개 인자 메서드를 Override하여 `subjectDid`를 저장하십시오([1.4.3](#143-연동-서버-구현-사항)).
`Optional.empty()`를 반환하면 상태 참조 없이 자격증명을 발급합니다.
`markIssued`는 생성 후(SD-JWT는 상태 Claim 확인 후) 호출됩니다. `markFailed`는 생성, 상태 Claim 확인 또는 `markIssued`가 실패하면 호출되며, 실패한 할당은 재사용하면 안 됩니다.

`CredentialStatusAllocation`은 Issuance ID, 절대 Status List URI, 0 이상의
List Index를 포함합니다([3.8](#38-status-list-모델)). Persistence 구현체는 인덱스 할당과 상태 전이를
원자적으로 처리해야 합니다. 사용 가능한 List가 없으면 예제 구현체는 `SSDKOVC07001` (HTTP 409)로 실패합니다.

## 2.7 ProofKeyResolver

### Class Name
`ProofKeyResolver` (`org.omnione.did.oid4vc.oid4vci.spi`)

### Function Name
`resolve`

### Function Introduction
`JWT Proof의 kid에 해당하는 공개키와 Holder DID를 확인합니다. 선택적 Bean이며, SDK와 예제 서버에는 구현체가 포함되어 있지 않습니다.`

### Input Parameters

| Parameter | Type | Description | **M/O** | **비고** |
|-----------|------|-------------|---------|---------|
| keyId | String | 수신한 JWT Proof의 `kid` Header 값 | M | 보통 `did:omn:holder#key-1` 같은 DID URL |

### Output Parameters

| Type | Description | **M/O** | **비고** |
|------|-------------|---------|---------|
| ResolvedProofKey | `subjectDid`: 키를 제어하는 Holder DID, `publicJwk`: `Map` 형식의 공개 JWK(EC 또는 RSA) | M | |

### Function Declaration

```java
public interface ProofKeyResolver {

    ResolvedProofKey resolve(String keyId) throws OID4VCIException;

    record ResolvedProofKey(String subjectDid, Map<String, Object> publicJwk) {
    }
}
```

`CredentialService`는 선택적 Setter 주입(`@Autowired(required = false)`)으로 이 Bean을 받습니다.
`publicJwk`는 Proof 서명 검증에 사용되며 `IssuerKeyInfo.proofJwk`로 자격증명에 바인딩됩니다.
`subjectDid`는 동일 Holder 검사, 상태 관리 대상 Format의 DID 요구 사항, `CredentialStatusLifecycle.allocate`에 사용됩니다.
구현체는 DID가 허용한 키(예: DID Document의 `authentication`이 참조하는 키)만 반환해야 합니다.
키를 확인할 수 없으면 `OID4VCIException`(예: `SSDKOVC03000`)을 던지며, 예외는 호출자에게 그대로 전파됩니다.
이 Bean이 없으면 모든 `kid` Proof가 거부되고 `dc+sd-jwt*` / `mso_mdoc*` 자격증명을 발급할 수 없습니다.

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
        // 연동 서버 조회: DID Document 'authentication'에 등록된 P-256 키
        ECPublicKey key = didDocumentService.findAuthenticationKey(holderDid, keyId);
        Map<String, Object> jwk = new ECKey.Builder(Curve.P_256, key).keyID(keyId).build().toJSONObject();
        return new ResolvedProofKey(holderDid, jwk);
    }
}
```

## 2.8 Status List SPI

`DefaultStatusListTokenService`는 다음 인터페이스를 조합합니다([1.3.2](#132-statuslisttokenservicegenerate)).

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

| 인터페이스 | SDK 기본 구현 | 설명 |
|------------|---------------|------|
| `StatusListSnapshotSource` | 없음 | List의 Descriptor와 Index별 상태 Map을 반환합니다. `local` 이외 Profile에서는 Bean이 필수입니다. 결과가 비어 있으면 `SSDKOVC07000` (HTTP 404)을 반환합니다. 예제 `JpaStatusListSnapshotSource`는 `listId`를 숫자 DB ID로 해석하며 비활성 List도 반환합니다. |
| `StatusListJwtSigner` | `CompactStatusListJwtSigner` | Claim을 ES256 JWS로 서명합니다. |
| `StatusListEncoder` | `TokenStatusListEncoder` | Index마다 `bits`만큼 최하위 Bit부터 `ceil(capacity × bits / 8)` Byte에 채운 뒤 ZLIB/DEFLATE로 압축하고 Padding 없이 base64url로 인코딩합니다. |
| `StatusListTokenService` | `DefaultStatusListTokenService` (`@Profile("!local")`) | Status List Token을 생성하고 서명합니다. |

`CompactStatusListJwtSigner`의 동작은 다음과 같습니다.

- `KeyDataProvider.getKeyInfo("status-list", "StatusList")`로 키를 얻습니다.
- `IssuerKeyInfo.issuerKeyAlgorithm`은 `Secp256r1`이어야 하며(아니면 `SSDKOVC04003`), `compactSigner`와 비어 있지 않은 `issuerKid`가 필요합니다.
- Header는 `{"alg":"ES256","kid":<issuerKid>,"typ":"statuslist+jwt"}`입니다.
- 서명 입력의 SHA-256 Digest를 `CompactSigner.sign(signingKeyId, digest)`에 전달하며, 결과는 64 Byte `R || S` 서명이어야 합니다. `signingKeyId`는 List의 `StatusListDescriptor.signingKeyId`입니다.
- 서명 실패 시 `SSDKOVC04000`을 반환합니다.

`CompactStatusListJwtSigner`와 `TokenStatusListEncoder`는 Missing Bean 조건이 없는 일반 `@Component` Bean입니다. 교체하려면 구현체를 `@Primary`로 등록하십시오.

## 2.9 CredentialRevocationKeyResolver

```java
@FunctionalInterface
public interface CredentialRevocationKeyResolver {
    PublicKey resolve(String holderDid, String keyId) throws OID4VCIException;
}
```

`CredentialRevocationTokenVerifier.verify`는 Resolver를 인자로 받으며 Bean으로 조회하지 않습니다.
`holderDid`는 토큰의 `iss`, `keyId`는 토큰의 `kid`입니다.
`holderDid`가 인증용으로 허용한 EC P-256 공개키를 반환하십시오. 다른 키 유형은 `SSDKOVC08003`으로 실패합니다.
키를 확인할 수 없으면 `OID4VCIException`(예: `SSDKOVC08003`)을 던지십시오.

<br>

# 3. Data Classes

## 3.1 CredentialRequest
`클라이언트로부터 수신된 자격증명 발급 요청 데이터입니다.`

| Property | Type | Description |
|----------|------|-------------|
| credential_configuration_id | String | 요청하는 자격증명 설정 ID. 이 값과 `credential_identifier` 중 정확히 하나가 필요 |
| credential_identifier | String | 자격증명 식별자 |
| proofs | Proofs | 소유 증명 데이터 |
| credential_response_encryption | CredentialResponseEncryption | 응답 암호화용 월렛 키와 알고리즘. Issuer Metadata가 암호화를 요구할 때만 사용 |

**CredentialResponseEncryption**

| Property | Type | Description |
|----------|------|-------------|
| jwk | Map\<String, Object\> | 월렛 EC 공개 JWK. 암호화가 필요하면 필수 |
| alg | String | `ECDH-ES` 또는 `ECDH-ES+A256KW`. 없으면 JWK의 `alg` 또는 메타데이터 기준 |
| enc | String | `A256GCM` (기본값) |

## 3.2 Proofs
`다양한 유형의 소유 증명 데이터를 담는 컨테이너입니다.`

| Property | Type | Description |
|----------|------|-------------|
| jwt | List\<String\> | JWT 기반 소유 증명 목록 |
| di_vp | List\<String\> | DI-VP 기반 소유 증명 목록 |
| attestation | List\<String\> | Attestation 기반 소유 증명 목록 |

## 3.3 CredentialResponse
`자격증명 발급 성공 시 클라이언트에 반환되는 응답 데이터입니다.`

| Property | Type | Description |
|----------|------|-------------|
| credentials | List\<Credential\> | 발급된 자격증명 목록 |
| notification_id | String | 후속 Notification에서 사용할 식별자 |

## 3.4 IssuerMetadataResponse
`발급자의 정보를 정의하는 메타데이터 응답 데이터입니다.`

SDK는 `issuer.data-dir` / `issuer.metadata-file-path`의 JSON 파일에서 이 객체를 읽습니다. 값이 `null`인 필드는 응답에서 제외됩니다.

| Property | Type | Description |
|----------|------|-------------|
| credential_issuer | String | 발급자 식별자 URL |
| authorization_servers | List\<String\> | Authorization Server 식별자 목록 |
| credential_offer_endpoint | String | Credential Offer 엔드포인트 |
| credential_endpoint | String | 자격증명 발급 엔드포인트 |
| nonce_endpoint | String | c_nonce 엔드포인트 |
| credential_revocation_endpoint | String | 연동 서버가 노출하는 Holder 요청 기반 폐기 엔드포인트([1.4](#14-자격증명-폐기)) |
| deferred_credential_endpoint | String | 지연 발급 엔드포인트 |
| notification_endpoint | String | Notification 엔드포인트 |
| credential_request_encryption | CredentialRequestEncryption | 요청 암호화 메타데이터(공개용이며 SDK는 자격증명 요청을 복호화하지 않음) |
| credential_response_encryption | CredentialResponseEncryption | 응답 암호화 메타데이터([1.1.3](#113-issuecredential)) |
| display | List\<IssuerDisplay\> | 발급자 표시 정보 |
| grants_supported | Map\<String, Object\> | 지원하는 Grant |
| batch_credential_issuance | BatchCredentialIssuance | 일괄 발급 메타데이터 |
| credential_configurations_supported | Map\<String, Object\> | 지원하는 자격증명 설정 목록 |

**CredentialRequestEncryption**

| Property | Type | Description |
|----------|------|-------------|
| enc_values_supported | List\<String\> | 지원하는 콘텐츠 암호화 알고리즘 |
| encryption_required | boolean | 요청 암호화 필수 여부 |
| jwks | Map\<String, Object\> | 요청 암호화용 발급자 키 |

**CredentialResponseEncryption**

| Property | Type | Description |
|----------|------|-------------|
| encryption_required | boolean | `true`이면 `issueCredential`이 Compact JWE를 반환 |
| alg_values_supported | List\<String\> | 허용하는 키 관리 알고리즘. 비어 있으면 제한 없음 |
| enc_values_supported | List\<String\> | 허용하는 콘텐츠 암호화 알고리즘. 비어 있으면 제한 없음 |

**IssuerDisplay** / **Logo** / **BatchCredentialIssuance**

| Class | Property | Type | Description |
|-------|----------|------|-------------|
| IssuerDisplay | locale | String | 표시 Locale |
| IssuerDisplay | name | String | 표시 이름 |
| IssuerDisplay | logo | Logo | 로고 |
| Logo | uri | String | 로고 URI |
| Logo | alt_text | String | 대체 텍스트 |
| BatchCredentialIssuance | batch_size | Integer | 최대 일괄 발급 수 |

## 3.5 PreAuthorizeResponse
`인가 서버로부터 수신된 Pre-Authorized Code 정보입니다.`

| Property | Type | Description |
|----------|------|-------------|
| preAuthorizedCode | String | Authorization Server가 반환한 사전 인가 코드 |
| expiresIn | int | 만료 시간(초) |
| userPin | String | 필요한 경우 사용자에게 제공되는 Transaction Code |
| configurationId | String | Offer와 연결된 Credential Configuration ID |

## 3.6 DeferredIssuanceResponse
`자격증명 발급이 지연될 때 반환되는 응답 데이터입니다.`

| Property | Type | Description |
|----------|------|-------------|
| transaction_id | String | 지연 발급 트랜잭션 식별자 |
| interval | long | 폴링 간격 (초 단위) |

## 3.7 NotificationRequest
`알림 이벤트에 대한 요청 데이터입니다.`

| Property | Type | Description |
|----------|------|-------------|
| notification_id | String | 알림 식별자 |
| event | String | 이벤트 유형 |
| event_description | String | 이벤트 상세 설명 |

## 3.8 Status List 모델
`Status List SPI에서 사용하는 Record와 Enum입니다. 생성자는 잘못된 값을 IllegalArgumentException으로 거부합니다.`

**CredentialStatus** (enum)

| 값 | 상태 값 | 설명 |
|----|---------|------|
| VALID | 0 | 유효 |
| INVALID | 1 | 폐기. 최종 상태 |
| SUSPENDED | 2 | 일시 정지. `VALID`로 복귀 가능 |
| RESERVED | 3 | 예약. 최종 상태. `bits`가 2 이상 필요 |

**CredentialStatusAllocation** (record)

| Property | Type | Description |
|----------|------|-------------|
| issuanceId | String | 발급 식별자. 비어 있으면 안 됨 |
| uri | String | 절대 Status List URI |
| index | long | List 내 Index. 0 이상 |

**StatusListDescriptor** (record)

| Property | Type | Description |
|----------|------|-------------|
| id | String | List 식별자. 비어 있으면 안 됨 |
| uri | String | 절대 Status List URI (토큰 `sub`) |
| format | String | Credential Format. 비어 있으면 안 됨 |
| signingKeyId | String | `StatusListJwtSigner`에 전달할 키 ID. 비어 있으면 안 됨 |
| bits | int | 1, 2, 4, 8 중 하나 |
| capacity | long | Index 개수. 0보다 커야 함 |
| ttlSeconds | long | 토큰 TTL. 0보다 커야 함 |
| version | long | List 버전. 0 이상 |

**StatusListSnapshot** (record)

| Property | Type | Description |
|----------|------|-------------|
| descriptor | StatusListDescriptor | List Descriptor |
| statuses | Map\<Long, Integer\> | Index별 상태 Map. Index는 `capacity` 미만, 값은 `bits` 범위 이내여야 함. 없는 Index는 0(`VALID`)으로 인코딩 |

**StatusListToken** (record)

| Property | Type | Description |
|----------|------|-------------|
| value | String | Compact Status List Token. 비어 있으면 안 됨 |
| ttlSeconds | long | `Cache-Control`에 사용하는 TTL. 0보다 커야 함 |

**EncodedStatusList** (record)

| Property | Type | Description |
|----------|------|-------------|
| bits | int | 상태당 Bit 수 |
| encodedList | String | 압축 후 base64url로 인코딩한 상태 배열 (토큰 `status_list.lst`) |

## 3.9 CredentialRevocationRequest
`연동 서버가 제공하는 폐기 Endpoint의 요청 Body입니다.`

| Property | Type | Description |
|----------|------|-------------|
| revocation_token | String | Holder가 서명한 폐기 토큰([1.4.2](#142-폐기-토큰-규칙)) |

## 3.10 CredentialRevocationResponse
`연동 서버가 제공하는 폐기 Endpoint의 응답 Body입니다(record).`

| Property | Type | Description |
|----------|------|-------------|
| credential_status.status_list.uri | String | 폐기된 Credential의 Status List URI |
| credential_status.status_list.idx | long | 폐기된 Credential의 Index |
| credential_status.status | String | 새 상태 이름. 예: `INVALID` |
| revoked_at | Instant | 폐기 시각 |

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
`CredentialRevocationTokenVerifier.verify의 결과입니다(record).`

| Property | Type | Description |
|----------|------|-------------|
| holderDid | String | 토큰 `iss` |
| keyId | String | 토큰 `kid` |
| nonce | String | 토큰 `nonce`. 호출자가 소비해야 함 |
| statusListUri | String | `credential_status.status_list.uri` |
| statusListIndex | long | `credential_status.status_list.idx` |
| issuedAt | Instant | 토큰 `iat` |
| expiresAt | Instant | 토큰 `exp` |
