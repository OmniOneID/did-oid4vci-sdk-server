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
- 일자: 2026-06-19
- 버전: v1.1.0

| 버전   | 일자       | 변경 내용                 |
| ------ | ---------- | -------------------------|
| v1.0.0 | 2026-02-02 | 초기 작성                 |
| v1.1.0 | 2026-06-19 | SDK 소스 기준 공개 API, SPI 타입 및 데이터 모델 동기화 |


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

## 개요

본 문서는 **OpenID for Verifiable Credential Issuance (OID4VCI)** 프로토콜을 구현하기 위한 Server SDK API를 정의합니다.
발급자(Issuer) 서버 개발자가 VC(Verifiable Credential) 발급 기능을 효율적으로 구현할 수 있도록 지원합니다.

### 주요 기능
- Credential Offer 생성 및 관리 (Pre-Authorized & Authorization Code Flow)
- 자격증명 발급 요청 처리 및 Proof 검증
- 지연 발급 DTO 및 Store 계약 제공(현재 서비스 구현은 즉시 발급)
- Issuer Metadata 제공 및 동적 엔드포인트 관리
- 다양한 VC 포맷(SD-JWT, OpenDID VC 등) 발급 지원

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
`자격증명 발급 요청을 처리합니다. Access Token의 유효성 및 Proof를 검증한 후 실제 VC를 생성하여 반환합니다.`

### Input Parameters

| Parameter | Type | Description | **M/O** | **비고** |
|-----------|------|-------------|---------|---------|
| request | CredentialRequest | 발급 요청 정보 (포맷, Proof 등) | M | |
| accessToken | Jwt | 인가 서버에서 발급한 Access Token | M | |

### Output Parameters

| Type | Description | **M/O** | **비고** |
|------|-------------|---------|---------|
| Object | 발급된 VC 또는 DeferredIssuanceResponse | M | 즉시 발급 또는 지연 발급 결과 |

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
`지연된 자격증명 발급 요청에 대해 실제 VC를 반환합니다.`

### Input Parameters

| Parameter | Type | Description | **M/O** | **비고** |
|-----------|------|-------------|---------|---------|
| transactionId | String | 지연 발급 트랜잭션 ID | M | |
| accessToken | Jwt | 유효한 Access Token | M | |

### Output Parameters

| Type | Description | **M/O** | **비고** |
|------|-------------|---------|---------|
| CredentialResponse | 발급된 VC 정보 | M | |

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
`Proof 검증에 사용될 새로운 c_nonce를 생성하여 반환합니다.`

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
`mso-mdoc*` Configuration에 Token Status List가 적용됩니다. SDK는 발급 전
인덱스를 할당하고 서명된 Credential에 상태 참조를 포함한 다음 `ISSUED`
또는 `FAILED` 상태를 기록합니다.

| Method 및 경로 | 접근 권한 | 설명 |
|----------------|-----------|------|
| `GET /status-lists/{listId}` | Public | Public Cache Header와 함께 `application/statuslist+jwt` 반환 |
| `GET /admin/credentials/{issuanceId}` | `SCOPE_credential_admin` | 발급 정보 단건 조회 |
| `GET /admin/credentials?userId=...` | `SCOPE_credential_admin` | 사용자별 발급 목록 조회 |
| `GET /admin/credentials/{issuanceId}/status-history` | `SCOPE_credential_admin` | 상태 변경 이력 조회 |
| `PUT /admin/credentials/{issuanceId}/status` | `SCOPE_credential_admin` | 사유와 함께 상태 변경 |
| `POST /admin/status-lists/rotate` | `SCOPE_credential_admin` | Status List 서명 키 Rotation |
| `POST /admin/status-lists/deactivate-expired` | `SCOPE_credential_admin` | 만료 List 비활성화 |

공개 Endpoint는 `issuer.status-list.endpoint-enabled=false`로 비활성화할 수
있습니다. 상태 값은 `VALID`, `INVALID`, `SUSPENDED`, `RESERVED`입니다.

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
- `CNonceStore`: 유효한 c_nonce를 저장, 확인 및 제거합니다.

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

`CredentialStatusAllocation`은 Issuance ID, 절대 Status List URI, 0 이상의
List Index를 포함합니다. Persistence 구현체는 인덱스 할당과 상태 전이를
원자적으로 처리해야 합니다.

<br>

# 3. Data Classes

## 3.1 CredentialRequest
`클라이언트로부터 수신된 자격증명 발급 요청 데이터입니다.`

| Property | Type | Description |
|----------|------|-------------|
| credential_configuration_id | String | 요청하는 자격증명 설정 ID |
| credential_identifier | String | 자격증명 식별자 |
| proofs | Proofs | 소유 증명 데이터 |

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

| Property | Type | Description |
|----------|------|-------------|
| credential_issuer | String | 발급자 식별자 URL |
| credential_endpoint | String | 자격증명 발급 엔드포인트 |
| credential_configurations_supported | Map | 지원하는 자격증명 설정 목록 |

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
