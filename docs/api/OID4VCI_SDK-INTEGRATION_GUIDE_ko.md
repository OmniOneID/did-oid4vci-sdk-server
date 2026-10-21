# OID4VCI SDK 적용 가이드

본 문서는 응용 서버(Issuer Server)에 `issuer-sdk` 및 `authorization-sdk`를 통합하여 OID4VC 기반의 자격증명(VC) 발급 시스템을 구축하는 방법을 설명합니다.

추가로, 최신 SDK 기준으로는 다음 순서로 적용 여부를 점검하는 것을 권장합니다.

1. SDK JAR 및 필수 의존성을 프로젝트에 추가
2. Spring Boot 스캔 범위에 SDK 패키지를 포함
3. issuer, authorization, database, wallet 프로퍼티 파일 구성
4. Issuer metadata 준비
5. 응용 서버 구현체 및 DB 모드 구현체 작성
6. Holder DID Proof 키를 조회하는 `ProofKeyResolver` 구현 (`dc+sd-jwt*`, `mso_mdoc*` Format에 필수, 10장 참고)
7. `local` 프로파일 이외 환경에서 Token Status List Bean 및 프로퍼티 구성 (9장 참고)
8. `issuer.sdk.config-source.type` 설정 후 발급 경로 검증
9. 필요 시 c_nonce 원자적 소비 구현(11장 참고) 및 자격증명 폐기 Endpoint 제공(12장 참고)

---

## 0. SDK 의존성 추가 (Build Configuration)

### 0.1 개발 환경
*   **Java**: 21
*   **Spring Boot**: 3.2.4
*   **Build Tool**: Gradle

### 0.2 JAR 파일 배치
준비된 SDK 및 관련 라이브러리 JAR 파일들을 프로젝트 루트의 `libs` 디렉토리에 배치합니다.
*   `libs/did-oid4vci-sdk-server-x.x.x.jar`
*   `libs/did-oid4vc-authorization-sdk-server-x.x.x.jar`
*   `libs/did-oid4vc-formatter-sdk-server-x.x.x.jar`
*   `libs/did-sd-jwt-vc-sdk-server-x.x.x.jar`
*   `libs/did-mso-mdoc-sdk-server-x.x.x.jar`
*   `libs/did-wallet-sdk-x.x.x.jar` 
*   `libs/did-crypto-sdk-server-x.x.x.jar`
*   `libs/did-datamodel-sdk-server-x.x.x.jar`
*   `libs/did-sdk-common-x.x.x.jar`
*   `libs/opendid-vc-sdk-x.x.x.jar`

*   formatter, SD-JWT, mdoc JAR는 상태(Status) 지원 빌드여야 합니다. SDK는 할당된 상태 참조를 `org.omnione.did.oid4vc.formatter.oid4vci.generator.dto.CredentialStatusInfo`와 `VcGenerator.generate(claims, keyInfo, CredentialStatusInfo)`를 통해 Generator에 전달하므로, 이 API가 없는 빌드는 현재 SDK 버전과 함께 사용할 수 없습니다.
*   formatter JAR는 `open-did-vc`, `dc+sd-jwt`, `dc+sd-jwt-did`, `mso_mdoc`, `mso_mdoc-did` Format ID를 등록합니다(1.2 참고).


### 0.3 의존성 설정 (`build.gradle`)
`libs` 디렉토리에 있는 모든 JAR 파일들을 의존성에 포함시킵니다.

```groovy
dependencies {
    // Local JARs (SDKs and other libraries)
    implementation fileTree(dir: 'libs', include: ['*.jar'])

    // Spring Boot Starters
    implementation 'org.springframework.boot:spring-boot-starter-web'
    implementation 'org.springframework.boot:spring-boot-starter-thymeleaf'
    implementation 'org.springframework.boot:spring-boot-starter-data-jpa'
    implementation 'org.springframework.boot:spring-boot-starter-oauth2-resource-server'
    implementation 'org.springframework.boot:spring-boot-starter-oauth2-client'
    implementation 'org.springframework.boot:spring-boot-starter-oauth2-authorization-server'
    // Actuator / Micrometer (Status List 메트릭, /actuator Endpoint)
    implementation 'org.springframework.boot:spring-boot-starter-actuator'
    
    // DB & Migration
    runtimeOnly 'org.postgresql:postgresql'
    implementation 'org.liquibase:liquibase-core'


    // 유틸리티
    implementation 'com.google.code.gson:gson'
    implementation 'com.google.zxing:core:3.5.1'
    implementation 'com.google.zxing:javase:3.5.1'

    // mDoc
    implementation 'com.upokecenter:cbor:4.5.2'
    implementation 'com.github.cose-wg:COSE-JAVA:1.1.0'
    implementation 'org.bouncycastle:bcprov-jdk18on:1.76'
    .
    .

}
```

---

## 1. 프로퍼티 파일 적용 (Configuration)

Spring Boot의 설정 파일 분리 기능을 사용하여 SDK 및 인프라 설정을 관리합니다.

### 1.1 `application.yml` (메인 설정)
메인 설정 파일에서 각 모듈별 프로퍼티 파일을 import 합니다.

```yaml
spring:
  config:
    import:
      - "classpath:application-issuer-sdk.yml"       # Issuer SDK 설정
      - "classpath:application-authorization-server.yml" # Authorization Server SDK 설정
      - "classpath:application-database.yml"         # DB 설정
      - "classpath:application-wallet.yml"           # Wallet 설정
```

### 1.2 `application-issuer-sdk.yml`
Issuer SDK 동작에 필요한 메타데이터 경로, 외부 서비스 URL, 보안 설정을 정의합니다.

```yaml
issuer:
  server-ip: 10.48.17.124 # 서버IP
  server-port: 8082 # 서버포트
  base-url: http://${issuer.server-ip}:${issuer.server-port}
  data-dir: /path/to/data # 메타데이터 및 인증서가 포함된 디렉토리
  metadata-file-path: metadata/issuer_meta_univ.json # 메타데이터 파일 경로 (data-dir 상대 경로)
  # x5c proof 검증을 위한 인증서 파일 및 경로
  root-ca-file-name: cert/rootCA.crt
  issuer-cert-file-name: cert/issuer.crt
  intermediate-cert-file-name: cert/intermediate.crt
  holder-cert-file-name: cert/holder.crt
  wallet-file-name: forten.wallet
  # 발급 지원 Credential foramt 및 identifiers
  sdk:
    credential-configurations:
      StudentID:
        format: open-did-vc
        identifiers:
          - TEC
          - UCR
      VerifiableIdSD:
        format: dc+sd-jwt
        identifiers:
          - NationalID
          - PID
      VerifiableIdSDDid:
        format: dc+sd-jwt-did
        identifiers:
          - NationalIDWithDID
      mDoc:
        format: mso_mdoc
        identifiers:
          - mDL
          - mDocPID

# 인가 서버 및 리소스 서버 보안 설정
clients:
  auth-server:
    url: ${issuer.base-url}

spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          jwk-set-uri: ${clients.auth-server.url}/oauth2/jwks
```

추가 설정 항목은 다음과 같습니다.

- `issuer.sdk.config-source.type`: credential configuration 소스 선택
- `issuer.sdk.config-source.priority`: `type=composite` 사용 시 우선순위

`issuer.sdk.config-source.type`의 가능한 값:

- `yaml`
- `db`
- `composite`

`issuer.sdk.config-source.priority`의 가능한 값:

- `db-first`
- `yaml-first`

`format` 값은 formatter JAR가 등록한 Format ID와 정확히 일치해야 합니다.

- `open-did-vc`: OpenDID VC
- `dc+sd-jwt`: Issuer 인증서 체인(`x5c`)으로 서명한 SD-JWT VC
- `dc+sd-jwt-did`: Issuer DID(`kid`)로 Issuer 키를 식별하는 SD-JWT VC
- `mso_mdoc`: Issuer 인증서 체인으로 서명한 ISO mdoc
- `mso_mdoc-did`: Issuer DID 키로 서명한 ISO mdoc (`CompactSigner` 필요)

그 외의 값(예: 이전의 `mso-mdoc`, `dc+sd-jwt-cert`)은 등록된 Generator가 없으므로 `SSDKOVC02001` 오류로 발급에 실패합니다.

`dc+sd-jwt*`, `mso_mdoc*` Format은 상태 지원 Format입니다. `kid`가 Holder DID URL인 Proof JWT가 필요하며 이 `kid`는 `ProofKeyResolver` Bean으로 조회합니다(10장 참고). `CredentialStatusLifecycle` Bean이 등록되어 있으면 Token Status List 참조가 추가됩니다(9장 참고).

### 1.3 `application-authorization-server.yml`
Authorization Server 관련 설정을 정의합니다. (OAuth2 Client 및 연동 설정)

```yaml
issuer:
  server-ip: 10.48.17.124 # 서버IP
  server-port: 8082 # 서버포트
  base-url: https://${issuer.server-ip}

# google login 적용 시 설정
spring:
  security:
    oauth2:
      client:
        registration:
          google:
            client-id: "YOUR-ACTUAL-CLIENT-ID"
            client-secret: "YOUR-ACTUAL-SECRET"
            scope:
              - openid
              - profile
              - email

oid4vc:
  auth:
    issuer-url: ${issuer.base-url}
    # 클라이언트 등록 시 설정값
    clients:
      client-id: "oid4vci-client"
      client-secret: "secret"
      redirect-url: ${issuer.base-url}/auth/callback
      redirect-uris:
        - https://oauth.pstmn.io/v1/callback
        - http://localhost:8081/auth/callback
      scopes:
        - openid
      android:
        client-id: "oid4vci-android"
        redirect-uris:
          - "org.omnione.did.sdk.oid4vc://callback"
        scopes:
          - "openid"
          - "eu.europa.ec.eudi.pid_vc_sd_jwt"
          - "eu.europa.ec.eudi.pid_mdoc"
          - "eu.europa.ec.eudi.mdl_mdoc"
      ios:
        client-id: "oid4vci-ios"
        redirect-uris:
          - "oid4vc-app://callback"
        scopes:
          - "openid"
          - "eu.europa.ec.eudi.pid_mdoc"
          - "eu.europa.ec.eudi.mdl_mdoc"
      issuer-server:
        url: ${issuer.base-url}
```

*   `pre-authorized_code` Token 요청(`POST /oauth2/token`)은 `client_id`와 `Authorization` 헤더를 모두 생략할 수 있습니다. 이 경우 Authorization SDK는 `android`, `ios`, `android-openid`, `ios-openid` 클라이언트 중 클라이언트 인증 방식 `none`과 Pre-Authorized Code Grant로 등록된 첫 번째 클라이언트로 요청을 인증합니다.

### 1.4 `application-database.yml`
데이터베이스 연결 정보를 설정합니다.

```yaml
spring:
  liquibase:
    change-log: classpath:/db/changelog/master.xml
    enabled: true
  datasource:
    driver-class-name: org.postgresql.Driver
    url: jdbc:postgresql://127.0.0.1:5430/issuer
    username: omn
    password: omn
  jpa:
    open-in-view: true
    show-sql: true
    hibernate:
      ddl-auto: none
      naming:
        physical-strategy: org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy
    properties:
      hibernate:
        format_sql: false
```

### 1.5 `application-wallet.yml`
walelt 정보를 설정합니다.

```yaml
wallet:
  file-path: forten.wallet
  password: 123456
```

---

## 2. Issuer Metadata 적용

OID4VC 프로토콜에서 중요한 Issuer Metadata를 정의하고 적용합니다.

### 2.1 메타데이터 파일 작성 (`issuer_meta_univ.json`)
`metadata/` 디렉토리에 위치하며, 각 **Endpoint URL**과 **지원하는 Credential 설정**을 정의합니다.

```json
{
  "credential_issuer": "http://10.48.17.124:8080",
  "credential_offer_endpoint": "http://10.48.17.124:8080/credential-offer",
  "credential_endpoint": "http://10.48.17.124:8080/credential",
  "nonce_endpoint": "http://10.48.17.124:8080/nonce",
  ...
}
```
*   **중요:** 여기에 정의된 Endpoint URL은 SDK가 동적으로 컨트롤러에 매핑할 때 사용됩니다.

최신 SDK 기준으로 아래 항목은 반드시 제공되어야 합니다.

- `credential_issuer`
- `credential_offer_endpoint`
- `credential_endpoint`
- `nonce_endpoint`
- `deferred_credential_endpoint`
- `notification_endpoint`
- `credential_configurations_supported`

예시:

```json
{
  "credential_issuer": "http://10.48.17.124:8082",
  "credential_offer_endpoint": "http://10.48.17.124:8082/credential-offer",
  "credential_endpoint": "http://10.48.17.124:8082/credential",
  "nonce_endpoint": "http://10.48.17.124:8082/nonce",
  "deferred_credential_endpoint": "http://10.48.17.124:8082/deferred_credential",
  "notification_endpoint": "http://10.48.17.124:8082/notification"
}
```

### 2.2 선택 메타데이터 항목
SDK는 메타데이터 파일을 `IssuerMetadataResponse`로 읽어 `/.well-known/openid-credential-issuer`에서 그대로 제공합니다(값이 없는 항목은 생략). 위 필수 항목 외에 다음 선택 항목은 SDK 동작을 변경합니다. `IssuerMetadataResponse`의 전체 항목은 [OID4VCI_SDK-SERVER_API_ko.md 3.4](OID4VCI_SDK-SERVER_API_ko.md#34-issuermetadataresponse)를 참고합니다.

```json
{
  "credential_issuer": "http://10.48.17.124:8082",
  "authorization_servers": ["http://10.48.17.124:8082"],
  "credential_endpoint": "http://10.48.17.124:8082/credential",
  "nonce_endpoint": "http://10.48.17.124:8082/nonce",
  "credential_revocation_endpoint": "http://10.48.17.124:8082/credential-lifecycle/revoke",
  "credential_response_encryption": {
    "encryption_required": true,
    "alg_values_supported": ["ECDH-ES", "ECDH-ES+A256KW"],
    "enc_values_supported": ["A256GCM"]
  },
  ...
}
```

**1. `credential_response_encryption` (JWE 자격증명 응답)**

| 항목 | 설명 |
|------|------|
| `encryption_required` | `true`이면 모든 자격증명 응답을 암호화합니다. `false`이거나 객체가 없으면 Wallet이 암호화를 요청해도 일반 JSON으로 응답합니다 |
| `alg_values_supported` | 허용하는 키 관리 알고리즘. SDK는 `ECDH-ES`, `ECDH-ES+A256KW`를 지원합니다 |
| `enc_values_supported` | 허용하는 콘텐츠 암호화 알고리즘. SDK는 `A256GCM`을 지원합니다 |

암호화가 필수이면 Wallet은 자격증명 요청에 `credential_response_encryption`을 포함해야 합니다.

```json
{
  "credential_configuration_id": "VerifiableIdSD",
  "proofs": { "jwt": ["eyJ..."] },
  "credential_response_encryption": {
    "jwk": { "kty": "EC", "crv": "P-256", "x": "...", "y": "...", "kid": "wallet-enc-1" },
    "alg": "ECDH-ES",
    "enc": "A256GCM"
  }
}
```

- `jwk`는 필수이며 EC 공개키여야 합니다. JWK에 `kid`가 있으면 JWE 헤더에 복사됩니다.
- `alg`를 생략하면 JWK의 `alg`를 사용하고, 그것도 없으면 `alg_values_supported` 중 `ECDH-ES+A256KW`, `ECDH-ES` 순으로 선택합니다. `enc`를 생략하면 `A256GCM`을 사용합니다.
- `jwk`가 없거나 EC 키가 아닌 경우, `alg_values_supported`/`enc_values_supported`에 없는 값이나 지원하지 않는 알고리즘을 요청한 경우 `SSDKOVC02000` 오류가 발생합니다.
- 이때 `CredentialService.issueCredential`은 `CredentialResponse` 객체 대신 Compact JWE `String`을 반환합니다(4장 참고).
- 이전 샘플 메타데이터 파일에서 사용하던 최상위 키(`credential_response_encryption_alg_values_supported`, `credential_response_encryption_enc_values_supported`, `require_credential_response_encryption`)는 SDK가 읽지 않습니다.

**2. `credential_revocation_endpoint`**

Holder가 요청하는 자격증명 폐기 요청을 보낼 위치를 Wallet에 알려주는 OpenDID 확장 항목입니다. SDK는 이 항목을 `IssuerMetadataResponse`에 담아 다른 메타데이터와 함께 공개할 뿐, 해당 컨트롤러를 등록하지 않습니다. Endpoint는 응용 서버가 구현합니다(12장 참고).

**3. `credential_request_encryption`**

이 객체는 메타데이터로 공개만 됩니다. SDK는 암호화된 자격증명 요청을 복호화하지 않으므로 `encryption_required`는 `false`로 유지합니다.

---

## 3. Config 개발

### 3.1 Security Filter Chain (`IssuerSecurityConfig`)
OAuth2 Resource Server 설정을 통해 Access Token 검증 로직을 구성합니다.

```java
@Configuration
@EnableWebSecurity
public class IssuerSecurityConfig {
    @Bean
    @Order(2)
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .securityMatcher("/credential/**", "/credential-offer/**", "/deferred_credential", "/nonce", "/notification", "/.well-known/**", "/qr-data/**", "/oid4vci/**", "/get-credential-identifier", "/metadata-page", "/api/metadata/**", "/claims-page", "/api/claims/**", "/status-lists/**", "/admin/credentials", "/admin/credentials/**", "/admin/status-lists/**", "/actuator/**")
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/admin/credentials", "/admin/credentials/**").hasAuthority("SCOPE_credential_admin")
                        .requestMatchers("/admin/status-lists/**").hasAuthority("SCOPE_credential_admin")
                        .requestMatchers("/actuator/health").permitAll()
                        .requestMatchers("/actuator/**").hasAuthority("SCOPE_credential_admin")
                        .requestMatchers("/credential/**").authenticated()
                        .anyRequest().permitAll())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()))
                .csrf(csrf -> csrf.disable());
        return http.build();
    }
}
```

*   `@Order(2)`는 이 Filter Chain을 Authorization SDK의 Authorization Server Chain(`@Order(1)`)과 기본 로그인 Chain(`@Order(3)`) 사이에 배치합니다.
*   `/status-lists/**`는 공개 Endpoint입니다. 관리 Endpoint와 `/actuator/health` 이외의 Actuator Endpoint는 `credential_admin` Scope를 가진 Access Token이 필요합니다(9.3 참고).
*   자격증명 폐기 Endpoint를 제공하는 경우 해당 경로를 `securityMatcher`에 추가하고 Access Token 없이 허용합니다(12.2 참고).

### 3.2 Request Mapping (동적 매핑)
메타데이터에 정의된 URL을 읽어 컨트롤러 메서드와 동적으로 연결합니다.

```java
@Configuration
@RequiredArgsConstructor
public class IssuerEndpointConfig {

    private final RequestMappingHandlerMapping requestMappingHandlerMapping;
    private final CredentialService credentialService;
    private final CredentialIssuanceController credentialIssuanceController;

    // ... Controller 주입

    @EventListener(ApplicationReadyEvent.class)
    public void registerIssuerEndpoints() {
        try {
             // 메타데이터 URL을 읽어 컨트롤러 메서드에 매핑
            IssuerMetadataResponse metadata = credentialService.getIssuerMetadata();

            registerEndpoint(metadata.getCredentialOfferEndpoint(), RequestMethod.GET, "getCredentialOffer", String.class, String.class);
            registerEndpoint(metadata.getCredentialEndpoint(), RequestMethod.POST, "issueCredential", CredentialRequest.class, Jwt.class);
            registerEndpoint(metadata.getNonceEndpoint(), RequestMethod.POST, "handleNonce");
            registerEndpoint(metadata.getDeferredCredentialEndpoint(), RequestMethod.POST, "getDeferredCredential", DeferredCredentialRequest.class, Jwt.class);
            registerEndpoint(metadata.getNotificationEndpoint(), RequestMethod.POST, "handleNotification", NotificationRequest.class);

            // ... 기타 Endpoint 등록
        } catch (NullPointerException | OID4VCIException e) {
            log.error("Failed to register issuer endpoints", e);
        }
    }

    private void registerEndpoint(String fullUrl, RequestMethod httpMethod, String methodName, Class<?>... parameterTypes) {
        if (fullUrl == null || fullUrl.isBlank()) {
            log.warn("Endpoint URL for method {} is missing in metadata. Skipping registration.", methodName);
            return;
        }

        try {
            String path = URI.create(fullUrl).getPath();
            if (path == null || path.isBlank()) {
                path = "/";
            }

            if ("getCredentialOffer".equals(methodName) && !path.contains("{")) {
                path = path.endsWith("/") ? path + "{request_id}/{configuration_id}" : path + "/{request_id}/{configuration_id}";
            }

            Method method = CredentialIssuanceController.class.getMethod(methodName, parameterTypes);
            
            RequestMappingInfo mappingInfo = RequestMappingInfo
                    .paths(path)
                    .methods(httpMethod)
                    .build();

            requestMappingHandlerMapping.registerMapping(mappingInfo, credentialIssuanceController, method);
        } catch (NoSuchMethodException e) {
            log.error("Method {} not found in CredentialIssuanceController", methodName, e);
        }
    }
}
```

---

## 4. Controller 개발

SDK의 `CredentialService`를 호출하여 실제 비즈니스 로직을 처리하는 컨트롤러를 구현합니다. 동적 매핑을 위해 `@PostMapping` 등의 어노테이션은 메서드 레벨에서 제거하거나, 동적 설정과 호환되도록 작성합니다.

```java
@RestController
public class CredentialIssuanceController {

    private final CredentialService credentialService;

    public CredentialIssuanceController(CredentialService credentialService) {
        this.credentialService = credentialService;
    }

    // 동적 매핑 대상 (URL 어노테이션 없음)
    // PathVariable을 사용하는 경우
    public CredentialOfferResponse getCredentialOffer(
            @PathVariable("request_id") String requestId,
            @PathVariable("configuration_id") String configurationId) throws OID4VCIException {
        CredentialOfferRequest request = new CredentialOfferRequest();
        request.setUserId("test");
        CredentialOfferResponse response = credentialService.processCredentialOffer(
                requestId, request, configurationId);
        return response;
    }

    public ResponseEntity<Object> issueCredential(@RequestBody CredentialRequest request,
            @AuthenticationPrincipal Jwt accessToken) throws OID4VCIException {
        // CredentialResponse, DeferredIssuanceResponse 또는 Compact JWE String (2.2 참고)
        Object response = credentialService.issueCredential(request, accessToken);
        if (response instanceof DeferredIssuanceResponse) {
            return ResponseEntity.accepted().body(response);
        } else {
            return ResponseEntity.ok(response);
        }
    }

    public Object getDeferredCredential(@RequestBody DeferredCredentialRequest request,
            @AuthenticationPrincipal Jwt accessToken) throws OID4VCIException {
        return credentialService.getDeferredCredential(request.getTransactionId(), accessToken);
    }

    public NonceResponse handleNonce() {
        return credentialService.handleNonce();
    }

    public void handleNotification(@RequestBody NotificationRequest request) {
        credentialService.handleNotification(request);
    }
}
```

*  샘플에 구현되어 있는 IssuanceGatewayController, MetadataController, UserClaimsController 는 테스트를 위해 구성한 컨트롤러이며 실제 적용 시 상황에 맞춰서 구현한다.
*  메타데이터가 응답 암호화를 요구하면 `issueCredential`과 `getDeferredCredential`은 Compact JWE `String`을 반환합니다. 예제 컨트롤러는 이 값을 그대로 반환합니다. OID4VCI는 암호화된 자격증명 응답의 Media Type으로 `application/jwt`를 정의하므로, Wallet이 이를 확인한다면 해당 Content-Type을 지정합니다.
*  컨트롤러에서 발생한 `OID4VCIException`은 SDK의 `GlobalExceptionHandler`가 `{timestamp, status, error, message, path}` 형식으로 변환합니다. `error`는 SDK 오류 코드이며, HTTP 상태는 오류 코드에 정의된 값을 사용합니다(기본 400, `OID4VCISDKError.md` 참고).

---

## 5. DB 환경 구성 및 구현체 개발

데이터베이스 스키마 관리와 JPA 구현체를 개발합니다.

### 5.1 Liquibase 적용
DB 스키마 변경 이력을 관리하기 위해 Liquibase를 사용합니다.
`src/main/resources/db/changelog/master.xml` 파일을 진입점으로 하여 changeSet을 관리합니다.

**master.xml:**
```xml
<?xml version="1.0" encoding="utf-8"?>
<databaseChangeLog
        xmlns="http://www.liquibase.org/xml/ns/dbchangelog"
        xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
        xsi:schemaLocation="http://www.liquibase.org/xml/ns/dbchangelog http://www.liquibase.org/xml/ns/dbchangelog/dbchangelog-3.6.xsd">

    <include file="changeset/set_master.xml" relativeToChangelogFile="true"/>
</databaseChangeLog>
```

**changeset/set_master.xml:**
```xml
<?xml version="1.0" encoding="utf-8"?>
<databaseChangeLog
  xmlns="http://www.liquibase.org/xml/ns/dbchangelog"
  xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
  xsi:schemaLocation="http://www.liquibase.org/xml/ns/dbchangelog http://www.liquibase.org/xml/ns/dbchangelog/dbchangelog-3.6.xsd">

  <include file="./set.0/project-init_oid4vc.xml" relativeToChangelogFile="true" />
  <include file="./set.1/credential-status-list.xml" relativeToChangelogFile="true" />

</databaseChangeLog>
```

`set.1/credential-status-list.xml`은 예제 서버의 상태 구성 요소가 사용하는 Token Status List 테이블(`t_oid4vc_status_list`, `t_oid4vc_credential_issuance`, `t_oid4vc_credential_status_history`, `t_oid4vc_status_list_bootstrap_lock`)을 생성합니다(9장 참고).

**set.0/project-init_oid4vc.xml:** (테이블 생성 예시)
```xml
<databaseChangeLog ...>
    <changeSet id="create-t_oid4vc_offer" author="oid4vc-team">
        <createTable tableName="t_oid4vc_offer">
            <column name="id" type="BIGINT" autoIncrement="true">
                <constraints primaryKey="true" nullable="false"/>
            </column>
            <column name="offer_id" type="VARCHAR(64)">
                <constraints nullable="false" unique="true"/>
            </column>
            <column name="pre_auth_code" type="VARCHAR(128)"/>
            <column name="status" type="VARCHAR(20)">
                <constraints nullable="false"/>
            </column>
            <column name="expires_at" type="TIMESTAMP"/>
            <!-- ... 기타 컬럼 생략 -->
        </createTable>
    </changeSet>
</databaseChangeLog>
```

### 5.2 DB 구현체 개발 (Entity, Repository, Adapter)
SDK는 인터페이스(`Store`)만 정의하고, 실제 데이터 저장은 응용 서버가 구현해야 합니다. 여기서는 `CredentialOffer` 관련 구현 예시를 보여줍니다.

**1. Entity Class (Oid4vcOfferEntity.java):**
JPA Annotation을 사용하여 DB 테이블과 매핑합니다.
```java
@Getter
@Setter
@Entity
@Table(name = "t_oid4vc_offer") 
public class Oid4vcOfferEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "offer_id", unique = true, nullable = false, length = 64)
    private String offerId;

    @Column(name = "pre_auth_code", length = 128)
    private String preAuthCode;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;
}
```

**2. Repository Interface (Oid4vcOfferRepository.java):**
Spring Data JPA를 상속받아 CRUD 기능을 제공합니다.
```java
@Repository
public interface Oid4vcOfferRepository extends JpaRepository<Oid4vcOfferEntity, String> {
    Optional<Oid4vcOfferEntity> findByOfferId(String offerId);
    Optional<Oid4vcOfferEntity> findByPreAuthCode(String preAuthCode);
}
```

**3. JPA Component / Adapter (JpaCredentialOfferStore.java):**
SDK의 `CredentialOfferStore` 인터페이스를 구현하여, SDK가 요청하는 데이터 저장/조회 로직을 Repository를 통해 처리합니다.
```java
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "spring.datasource.url")
public class JpaCredentialOfferStore implements CredentialOfferStore {
    
    private final Oid4vcOfferRepository repository;

    @Override
    public void save(String requestId, PreAuthorizeResponse response) {
        Oid4vcOfferEntity entity = new Oid4vcOfferEntity();
        entity.setOfferId(id);
        // ... DTO -> Entity 변환 로직
        repository.save(entity);
    }
    
    // ... 기타 메서드 구현
}
```

**참고 : DB 설정 없이 테스트 환경을 구성하고자 하는 경우, 응용 서버 내에 별도의 DB 로직을 구현할 필요 없이 `local` 프로파일을 활성화하면 DB 연동 없이 서버를 구동할 수 있습니다.*

- JPA Store는 `spring.datasource.url`이 설정된 경우에만 생성됩니다(`@ConditionalOnProperty`). JPA Store가 없으면 SDK가 In-Memory Store(`InMemoryCredentialOfferStore`, `InMemorySessionStore`, `InMemoryCNonceStore`)를 등록합니다.
- Token Status List 서비스와 Endpoint에는 `@Profile("!local")`이 지정되어 있습니다. 대상은 SDK의 `StatusListController`, `DefaultStatusListTokenService`와 예제 서버의 JPA 상태 Adapter(`JpaCredentialStatusLifecycle` 포함), `StatusListBootstrap`, `StatusListExpirationJob`, 관리 컨트롤러, `JpaAuditingConfig`입니다. `local` 프로파일에서는 `/status-lists/**`, `/admin/**`를 사용할 수 없으며 SD-JWT와 mdoc은 상태 참조 없이 발급됩니다.
- `dc+sd-jwt*`, `mso_mdoc*`의 Holder DID `kid` 요구사항은 `local` 프로파일에서도 적용되므로, 해당 Format에는 여전히 `ProofKeyResolver` Bean이 필요합니다(10장 참고).

```java
// IssuerApplication.java (JPA 어노테이션 없음)

@SpringBootApplication(scanBasePackages = {
		"com.example.did.oid4vc.issuer",
		"org.omnione.did.oid4vc.oid4vci",
		"org.omnione.did.oid4vc.formatter"
})
@EnableFeignClients(basePackages = {
		"com.example.did.oid4vc.issuer",
		"org.omnione.did.oid4vc.oid4vci"
})
@EnableScheduling
@EnableConfigurationProperties({IssuerProperties.class, WalletProperty.class})
public class IssuerApplication {

	public static void main(String[] args) {
		SpringApplication.run(IssuerApplication.class, args);
	}

}


// JpaAuditingConfig.java (local 프로파일 이외에서만 JPA Auditing 활성화)

@Configuration
@EnableJpaAuditing
@Profile("!local")
public class JpaAuditingConfig {
}


// application-local.yml

spring:
///////////////// DB 예외 추가 //////////////////////
  autoconfigure:
    exclude:
      - org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration
      - org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration
      - org.springframework.boot.autoconfigure.jdbc.DataSourceTransactionManagerAutoConfiguration
      - org.springframework.boot.autoconfigure.liquibase.LiquibaseAutoConfiguration

  config:
    import:
    ///////////////// 주석 처리 //////////////////////
    # - "classpath:application-database-local.yml"
    ///////////////// 주석 처리 //////////////////////
      - "classpath:application-authorization-server-local.yml"
      - "classpath:application-issuer-sdk-local.yml"
      - "classpath:application-wallet.yml"
```

### 5.3 Credential Configuration DB 모드 추가 구현
최신 SDK에서 `issuer.sdk.config-source.type=db` 또는 `composite`를 사용하는 경우, credential configuration 조회용 구현이 추가로 필요합니다.

**1. 테이블 생성 예시**

```sql
create table t_oid4vc_credential_config (
    id bigserial primary key,
    config_id varchar(128) not null,
    format varchar(128) not null,
    credential_identifier varchar(128) not null,
    enabled boolean not null default true,
    created_at timestamp not null default current_timestamp,
    updated_at timestamp null,
    constraint uk_oid4vc_credential_config unique (config_id, credential_identifier)
);
```

**2. Entity 예시**

```java
@Entity
@Table(name = "t_oid4vc_credential_config", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"config_id", "credential_identifier"})
})
public class Oid4vcCredentialConfigEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "config_id", nullable = false)
    private String configId;

    @Column(name = "format", nullable = false)
    private String format;

    @Column(name = "credential_identifier", nullable = false)
    private String credentialIdentifier;

    @Column(name = "enabled", nullable = false)
    private boolean enabled = true;
}
```

**3. Repository 예시**

```java
public interface Oid4vcCredentialConfigRepository extends JpaRepository<Oid4vcCredentialConfigEntity, Long> {
    List<Oid4vcCredentialConfigEntity> findAllByEnabledTrue();
    List<Oid4vcCredentialConfigEntity> findAllByConfigIdAndEnabledTrue(String configId);
    List<Oid4vcCredentialConfigEntity> findAllByCredentialIdentifierAndEnabledTrue(String credentialIdentifier);
}
```

**4. `dbCredentialConfigurationSource` 구현 예시**

bean 이름은 반드시 `dbCredentialConfigurationSource`를 사용합니다.

```java
@Component("dbCredentialConfigurationSource")
public class DbCredentialConfigurationSource implements CredentialConfigurationSource {

    private final Oid4vcCredentialConfigRepository repository;

    public DbCredentialConfigurationSource(Oid4vcCredentialConfigRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<CredentialConfigurationDefinition> findByConfigId(String configId) {
        return toDefinition(repository.findAllByConfigIdAndEnabledTrue(configId));
    }

    @Override
    public Optional<CredentialConfigurationDefinition> findByIdentifier(String identifier) {
        return toDefinition(repository.findAllByCredentialIdentifierAndEnabledTrue(identifier));
    }

    @Override
    public List<CredentialConfigurationDefinition> findAll() {
        // 동일 config_id를 하나의 설정으로 묶어서 반환
    }
}
```

**5. 초기 데이터 예시**

```sql
insert into t_oid4vc_credential_config (config_id, format, credential_identifier, enabled)
values
  ('StudentID', 'open-did-vc', 'TEC', true),
  ('StudentID', 'open-did-vc', 'UCR', true),
  ('VerifiableIdSD', 'dc+sd-jwt', 'NationalID', true),
  ('VerifiableIdSD', 'dc+sd-jwt', 'PID', true),
  ('VerifiableIdSDDid', 'dc+sd-jwt-did', 'NationalIDWithDID', true),
  ('mDoc', 'mso_mdoc', 'mDL', true),
  ('mDoc', 'mso_mdoc', 'mDocPID', true);
```

---

## 6. Provider 개발

발급에 필요한 사용자 정보와 암호화 키를 제공하는 Provider를 구현합니다. `dc+sd-jwt*`, `mso_mdoc*` 자격증명을 발급하려면 Proof의 Holder DID 키를 조회하는 `ProofKeyResolver`도 구현해야 합니다(10장 참고).

### 6.1 UserDataProvider
사용자 ID(Subject)를 기반으로 VC에 들어갈 클레임 정보를 반환합니다. `UserClaimsStore`를 연동하여 동적 데이터를 우선 반환하도록 구성할 수 있습니다.

```java
@Service
@RequiredArgsConstructor
public class MockUserDataProvider implements UserDataProvider {
    private final UserClaimsStore userClaimsStore;

    @Override
    public Map<String, Object> getUserClaims(String userId, String credentialType) {
        // 1. 동적 Claim 저장소 확인 (우선순위 높음)
        Map<String, Object> dynamicClaims = userClaimsStore.getClaims(userId, credentialType);
        if (dynamicClaims != null && !dynamicClaims.isEmpty()) {
            return dynamicClaims;
        }

        // 2. 기본값 반환 (Fallback)
        return Map.of("given_name", "Gildong", "family_name", "Hong");
    }
}
```

### 6.2 KeyDataProvider
Issuer 서명에 사용할 키 정보를 반환합니다.
```java
@Service
public class MockKeyDataProvider implements KeyDataProvider {
    @Override
    public IssuerKeyInfo getKeyInfo(String userId, String credentialType) {
        // KMS 연동 또는 Keystore 조회



        // wallet 사용 시 signer를 정의
        ...
        WalletManagerInterface finalWalletManager = walletManager;
        CompactSigner signer = (keyId, hash) -> {
            try {
                byte[] signature = finalWalletManager.generateCompactSignatureFromHash(keyId, hash);
                // 65 bytes -> 64 bytes (r||s), ES256 서명(예: Status List Token)에 필요
                return SignatureUtil.convertSignature(signature);
            } catch (WalletException e) {
                throw new RuntimeException(e);
            }
        };
        ...
        IssuerKeyInfo keyInfo = new IssuerKeyInfo();
        keyInfo.setCompactSigner(signer);
        keyInfo.setIssuerKid("did:omn:issuer?versionId=1#assert");
        keyInfo.setIssuerKeyAlgorithm("Secp256r1");
        .
        .
        return keyInfo; 

    }
}
```

*  `SignatureUtil`은 formatter JAR의 `org.omnione.did.oid4vc.formatter.util.SignatureUtil`입니다.
*  `local` 프로파일 이외 환경에서는 SDK가 Status List Token 서명을 위해 `getKeyInfo("status-list", "StatusList")`도 호출합니다. 이 호출에도 `CompactSigner`와 `issuerKid`가 포함된 `Secp256r1` 키를 반환해야 합니다(9.1 참고).

---

## 7. 샘플 페이지 적용 (Overriding)

발급 화면(QR 코드 제공 등)은 SDK에서 제공하는 기본 페이지를 그대로 사용하거나, 필요에 따라 커스터마이징하여 오버라이딩할 수 있습니다.

### 7.1 View Controller 구현 (`IssuanceGatewayController`)
SDK의 `IssuanceGatewayService`를 사용하여 QR 코드 데이터를 생성하고 뷰를 반환합니다.

```java
@Slf4j
@Controller
@RequiredArgsConstructor
public class IssuanceGatewayController {

    private final IssuanceGatewayService issuanceGatewayService;

    // 1. 발급 페이지 진입 (View 반환)
    @GetMapping("/oid4vci/test")
    public String issue(Model model) {
        // src/main/resources/templates/issue_credential.html
        return "issue_credential";
    }

    // 2. QR 데이터 생성 API
    @PostMapping("/qr-data/generate-qr")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> generateQrData(@RequestBody Map<String, String> data) {
        String userId = data.get("userId");
        String grantType = data.get("grantType");
        String offerType = data.get("offerType");
        String scheme = data.get("scheme");
        String configurationId = data.get("credentialConfigurationId");

        try {
            // Credential Offer URI 생성
            Map<String, Object> response = issuanceGatewayService.generateCredentialOfferUri(
                    userId, grantType, offerType, scheme, configurationId);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error generating QR data", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Internal Server Error", "message", e.getMessage()));
        }
    }
}
```

*  `generateCredentialOfferUri`에는 마지막 인자로 `boolean txCodeRequired`를 받는 오버로드도 있습니다. 인자 5개 버전은 `true`를 전달하며, Transaction Code 없이 Pre-Authorized Offer를 발급하려면 `false`를 전달합니다.

### 7.2 View 템플릿 (`issue_credential.html`)
`src/main/resources/templates/` 경로에 `issue_credential.html`을 생성합니다. 예제 서버에도 이 템플릿이 포함되어 있으며 컨트롤러는 동일한 `issue_credential` 뷰 이름을 반환합니다.

```html
<!DOCTYPE html>
<html>
<head>
    <title>Custom Issuance Page</title>
</head>
<body>
    <h1>Credential Issuance</h1>
    <!-- JavaScript로 /qr-data/generate-qr 호출하여 QR 생성 -->
</body>
</html>
```

---

## 8. Credential Configuration 운영 모드

### 8.1 YAML 모드
고정된 설정을 사용할 경우 다음과 같이 설정합니다.

```yaml
issuer:
  sdk:
    config-source:
      type: yaml
```

### 8.2 DB 모드
DB에서 credential configuration을 조회할 경우 다음과 같이 설정합니다.

```yaml
issuer:
  sdk:
    config-source:
      type: db
```

필수 준비 항목:

- `t_oid4vc_credential_config` 테이블
- Entity
- Repository
- `dbCredentialConfigurationSource`
- 초기 데이터

### 8.3 Composite 모드
YAML과 DB를 함께 사용할 경우 다음과 같이 설정합니다.

```yaml
issuer:
  sdk:
    config-source:
      type: composite
      priority: db-first
```

---

## 9. Token Status List 연동

SDK는 `dc+sd-jwt*`, `mso_mdoc*` 자격증명에 대해 발급 전에 Token Status List
항목을 할당하고, Issuer가 서명한 자격증명에 상태 참조를 포함하며, 서명된
Status List Token을 공개합니다. 예제 서버는 Credential Lifecycle과 Token Status
List 데이터를 JPA로 저장합니다. Liquibase Master Changelog에서
`set.1/credential-status-list.xml`을 Include합니다(5.1 참고).

### 9.1 프로파일 및 필수 Bean

SDK의 상태 서비스와 Endpoint(`StatusListController`,
`DefaultStatusListTokenService`), 그리고 예제 서버의 모든 상태 구성 요소에는
`@Profile("!local")`이 지정되어 있습니다. `local` 프로파일에서는 이들이 생성되지
않으며 SD-JWT와 mdoc은 상태 참조 없이 발급됩니다(5.2 참고).
`CompactStatusListJwtSigner`와 `TokenStatusListEncoder`는 모든 프로파일에서
등록되는 일반 `@Component`입니다.

`local` 프로파일 이외 환경에서는 다음 Bean을 제공합니다.

| Bean | 필수 | 설명 |
|------|:----:|------|
| `StatusListSnapshotSource` | Y | List ID로 Descriptor와 할당된 상태 값을 반환합니다. `DefaultStatusListTokenService`가 의존하며 SDK 기본 구현이 없으므로, `issuer.status-list.endpoint-enabled=false`인 경우에도 이 Bean이 없으면 애플리케이션이 기동되지 않습니다. 예: `JpaStatusListSnapshotSource` |
| `KeyDataProvider` | Y | Status List Token 서명을 위해 `getKeyInfo("status-list", "StatusList")` 호출에도 응답해야 합니다(아래 참고) |
| `CredentialStatusLifecycle` | N | 상태 항목을 할당하고 `ISSUED`/`FAILED`를 기록합니다. 없으면 자격증명은 상태 참조 없이 발급됩니다. 예: `JpaCredentialStatusLifecycle` |
| `StatusListJwtSigner`, `StatusListEncoder` | N | SDK가 `CompactStatusListJwtSigner`, `TokenStatusListEncoder`를 Missing-Bean 조건 없이 제공하므로, 대체 Bean에는 `@Primary`를 지정합니다 |
| `Clock` | N | `Clock` Bean이 없으면 SDK가 `Clock.systemUTC()`를 등록합니다 |

`StatusListSnapshotSource`는 Functional Interface입니다. `StatusListDescriptor`
(`id`, 절대 `uri`, `format`, `signingKeyId`, `bits`, `capacity`, `ttlSeconds`,
`version`)와 할당된 Index별 상태 값 Map으로 구성된 `StatusListSnapshot`을
반환합니다.

```java
@FunctionalInterface
public interface StatusListSnapshotSource {
    Optional<StatusListSnapshot> findById(String listId);
}
```

**Status List 서명 키**

`CompactStatusListJwtSigner`는 `KeyDataProvider.getKeyInfo("status-list", "StatusList")`를
호출하고 헤더 `typ: statuslist+jwt`인 ES256 JWT를 생성합니다. 반환하는
`IssuerKeyInfo`에는 다음 값이 필요합니다.

- `issuerKeyAlgorithm`: `Secp256r1` (그 외 값은 `SSDKOVC04003` 오류)
- `compactSigner`: List의 `signingKeyId`(예: `assert`)와 서명 입력값의 SHA-256 Digest로 호출되며, 64바이트 `r||s` 서명을 반환해야 합니다
- `issuerKid`: JWT `kid` 헤더로 사용됩니다

6.2의 `MockKeyDataProvider`는 모든 Credential Type에 대해 이러한 키를 반환합니다.
Provider가 `credentialType`에 따라 분기한다면 `StatusList`에 대한 분기를 추가합니다.

**`CredentialStatusLifecycle`**

```java
public interface CredentialStatusLifecycle {

    Optional<CredentialStatusAllocation> allocate(String userId, String configId, String format)
            throws OID4VCIException;

    // SDK가 호출합니다. subjectDid는 Proof 'kid'로 증명된 Holder DID입니다.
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

- SDK는 자격증명마다 인자 4개 `allocate`를 호출합니다. 기본 구현은 인자 3개 메서드에 위임하므로 기존 Adapter는 그대로 동작하지만 Holder DID는 버려집니다.
- Holder 요청 폐기를 지원하려면 인자 4개 메서드를 Override하여 `subjectDid`를 발급 레코드에 저장합니다(12.2 참고). 예제 서버의 `JpaCredentialStatusLifecycle`은 인자 3개 메서드만 구현하므로 Holder DID를 저장하지 않습니다.
- `CredentialStatusAllocation(issuanceId, uri, index)`는 비어 있지 않은 Issuance ID, 절대 Status List URI, `index >= 0`을 요구합니다.
- SDK는 생성 후 `markIssued`를 호출합니다(SD-JWT는 Issuer가 서명한 `status` Claim이 할당 값과 일치하는지 확인한 후). 생성, 상태 Claim 확인, `markIssued` 중 하나라도 실패하면 `markFailed`를 호출합니다. 실패한 할당은 재사용하면 안 됩니다.

### 9.2 설정 프로퍼티

| 프로퍼티 | 기본값 | 설명 |
|----------|--------|------|
| `issuer.status-list.endpoint-enabled` | `true` | `GET /status-lists/{listId}` 등록 여부 (SDK) |
| `issuer.status-list.bootstrap.enabled` | `true` | 기동 시 Credential Configuration의 상태 지원 Format 중 활성 List가 없는 Format마다 Status List를 하나씩 생성 (예제 서버) |
| `issuer.status-list.bootstrap.signing-key-id` | `assert` | 생성되는 List의 `signingKeyId`. `CompactSigner`에 전달됩니다 |
| `issuer.status-list.bootstrap.bits` | `2` | 항목당 Bit 수(`1`, `2`, `4`, `8`). `SUSPENDED`(2)에는 2Bit 이상이 필요합니다 |
| `issuer.status-list.bootstrap.capacity` | `100000` | 항목 수 |
| `issuer.status-list.bootstrap.ttl-seconds` | `300` | Token의 `ttl`, `exp` 오프셋, `Cache-Control: max-age` |
| `issuer.status-list.deactivation-cron` | `0 0 * * * *` | 만료되지 않은 발급 자격증명이 더 이상 없는 List를 비활성화하는 `StatusListExpirationJob`의 실행 주기 (예제 서버) |
| `management.endpoints.web.exposure.include` | - | 예제 서버는 `health,info,metrics`를 노출합니다 |

- Bootstrap에는 `issuer.base-url`이 필요합니다. 생성되는 List URI는 `{issuer.base-url}/status-lists/{id}`입니다.
- Status List Token에는 `sub`(List URI), `iat`, `exp`(`iat` + `ttl`), `ttl`, `status_list`(`bits`, `lst`)가 포함됩니다. Token을 생성할 때마다 Micrometer Counter `oid4vc.status.token.generated`(Tag `format`)가 증가합니다.

### 9.3 Endpoint 및 보안

공개 프로토콜 Endpoint는 다음과 같습니다.

```http
GET /status-lists/{listId}
Accept: application/statuslist+jwt
```

다음 설정으로 비활성화할 수 있습니다.

```properties
issuer.status-list.endpoint-enabled=false
```

예제 서버는 다음 관리 Endpoint를 제공합니다(SDK에 포함되지 않음).

| Method 및 경로 | 요청 Body | 설명 |
|----------------|-----------|------|
| `GET /admin/credentials/{issuanceId}` | - | 발급 건 조회 (`CredentialIssuanceView`) |
| `GET /admin/credentials?userId=...` | - | 사용자별 발급 목록 조회 |
| `GET /admin/credentials/{issuanceId}/status-history` | - | 상태 이력 조회 (`CredentialStatusHistoryView`) |
| `PUT /admin/credentials/{issuanceId}/status` | `{"status", "reason"}` | 자격증명 상태 변경 |
| `POST /admin/status-lists/rotate` | `{"format", "listUri", "signingKeyId", "bits", "capacity", "ttlSeconds"}` | 해당 Format의 활성 List를 모두 비활성화하고 새 List를 생성합니다. `{listId, listUri, signingKeyId}`를 반환합니다 |
| `POST /admin/status-lists/deactivate-expired` | - | 만료 작업을 즉시 실행합니다. 비활성화된 List ID 목록을 반환합니다 |

`/admin/credentials/**`, `/admin/status-lists/**`, Health 이외의 Actuator
Endpoint는 `credential_admin` Scope로 보호합니다(3.1 참고). 만료 작업을 사용할
경우 Scheduling을 활성화합니다.

```java
@EnableScheduling
@SpringBootApplication
public class IssuerApplication {
}
```

### 9.4 발급 동작

- 상태 지원 Format은 `dc+sd-jwt` 또는 `mso_mdoc`으로 시작하는 Format입니다. `open-did-vc`에는 상태 참조가 추가되지 않습니다.
- 이 Format은 `CredentialStatusLifecycle` Bean 등록 여부와 관계없이 `ProofKeyResolver` Bean으로 Holder DID를 조회할 수 있는 `kid` Proof가 필요합니다(10장 참고).
- 허용되는 전이(`CredentialStatusTransitionPolicy`): `VALID` -> `SUSPENDED` 또는 `INVALID`, `SUSPENDED` -> `VALID` 또는 `INVALID`. `INVALID`와 `RESERVED`는 최종 상태입니다. 상태 값은 `VALID`=0, `INVALID`=1, `SUSPENDED`=2, `RESERVED`=3으로 인코딩됩니다.

Issuer는 `dc+sd-jwt*`, `mso_mdoc*` Format의 상태 참조를 자동 할당하고
서명합니다. 상태 전이 규칙과 감사 이력을 일관되게 유지하려면 List Bit를
직접 수정하지 말고 관리 Endpoint를 통해 상태를 변경해야 합니다.

---

## 10. Holder DID Proof 키 조회 (`ProofKeyResolver`)

Proof JWT가 `kid`로 키를 식별하면 SDK는 키 조회를 `ProofKeyResolver` Bean(선택
주입)에 위임합니다. SDK와 예제 서버 모두 구현체를 제공하지 않습니다. 응용 서버가
구현체를 등록하기 전까지 `dc+sd-jwt*`, `mso_mdoc*` 자격증명은 발급할 수 없습니다.
예제 서버의 모든 SD-JWT/mdoc 설정도 마찬가지입니다. 대상은
`application-issuer-sdk.yml`(기본 `dev` 프로파일)의 `dc+sd-jwt-did`, `mso_mdoc-did`와
`application-issuer-sdk-eudi.yml`(`local` 프로파일에서 Import)의 `dc+sd-jwt-did`,
`mso_mdoc`입니다. 후자에는 formatter JAR가 등록하지 않는 `dc+sd-jwt-cert`도
포함되어 있습니다(1.2 참고).

```java
public interface ProofKeyResolver {

    ResolvedProofKey resolve(String keyId) throws OID4VCIException;

    record ResolvedProofKey(String subjectDid, Map<String, Object> publicJwk) {
    }
}
```

- `keyId`: Proof JWT의 `kid` 헤더 (예: `did:omn:holder?versionId=1#pin`)
- `subjectDid`: 키를 제어하는 Holder DID (Query와 Fragment를 제외한 DID URL)
- `publicJwk`: JWK Map 형식의 공개키. SDK는 이 키(EC 또는 RSA)로 Proof 서명을 검증하고, Holder Binding 키로 Generator에 전달합니다.
- `CredentialService`는 선택적 Setter 주입(`@Autowired(required = false)`)으로 Bean을 받습니다. `ProofKeyResolver` Bean은 하나만 등록합니다.
- DID가 허용한 키(예: `authentication`에서 참조하는 키)만 반환합니다. 키를 조회할 수 없으면 `OID4VCIException`(예: `ERR_CODE_PROOF_INVALID`)을 던지며, 이 예외는 Wallet에 그대로 전달됩니다.
- SPI 상세는 [OID4VCI_SDK-SERVER_API_ko.md 2.7](OID4VCI_SDK-SERVER_API_ko.md#27-proofkeyresolver)을 참고합니다.

### 10.1 Proof 규칙

`CredentialService.issueCredential`은 `proofs.jwt`에 다음 규칙을 적용합니다.

| 규칙 | 오류 |
|------|------|
| 각 Proof JWT 헤더에는 `kid`, `jwk`, `x5c` 중 정확히 하나만 있어야 합니다 | `SSDKOVC03000` |
| `kid` Proof에는 `ProofKeyResolver` Bean이 필요합니다 | `SSDKOVC03000` |
| `kid`, `jwk` Proof는 조회되거나 포함된 EC/RSA 키로 검증하고, `x5c` Proof는 인증서 체인과 `issuer.root-ca-file-name`으로 검증합니다 | `SSDKOVC04001`, `SSDKOVC04003`, `SSDKOVC03000` |
| Proof를 여러 개 보내는 경우 모든 `kid`는 같은 Holder DID로 조회되어야 합니다 | `SSDKOVC03000` |
| `dc+sd-jwt*`, `mso_mdoc*`에는 Holder DID로 조회되는 `kid` Proof가 필요합니다. `jwk`/`x5c` Proof만 있거나 Proof가 없는 요청은 거부됩니다 | `SSDKOVC03000` |
| `nonce` Claim은 선택입니다. 값이 있으면 `CNonceStore`에 존재하고 만료되지 않았으며 사용되지 않은 c_nonce여야 하고, 모든 Proof와 Holder DID 검증이 끝난 후 한 번 소비됩니다(11장 참고). `nonce`가 없는 Proof는 통과하며 c_nonce를 소비하지 않습니다 | `SSDKOVC03003` |

`di_vp`, `attestation` Proof는 Proof 유형으로는 허용되지만 아직 서명을 검증하지
않으며 Holder DID도 제공하지 않습니다.

Holder DID 규칙은 Format에만 의존합니다. `CredentialStatusLifecycle` Bean이 없을
때와 `local` 프로파일에서도 적용됩니다. 따라서 `ProofKeyResolver` Bean이 없으면
SD-JWT와 mdoc 발급은 항상 `SSDKOVC03000`으로 실패하며 `open-did-vc`만 발급할 수
있습니다.

### 10.2 구현 예시

다음 예시는 Holder DID Document를 조회하여 `authentication`에서 참조하는 P-256
(Secp256r1) 키를 반환합니다. `DidDocumentService`는 DID Document를 조회하는 응용
서버 구성 요소(예: TAS 또는 Ledger 연동)를 나타냅니다.

```java
@Service
@RequiredArgsConstructor
public class DidProofKeyResolver implements ProofKeyResolver {

    private final DidDocumentService didDocumentService;

    @Override
    public ResolvedProofKey resolve(String keyId) throws OID4VCIException {
        // 1. kid는 키 Fragment가 있는 DID URL이어야 합니다
        String holderDid = baseDid(keyId);
        String keyFragment = fragment(keyId);
        if (holderDid == null || !holderDid.startsWith("did:") || keyFragment == null) {
            throw invalidProof("The proof 'kid' must be a DID URL with a key fragment.");
        }

        // 2. Holder DID Document 조회
        DidDocument didDocument = didDocumentService.findDidDoc(holderDid);
        if (didDocument == null || !holderDid.equals(baseDid(didDocument.getId()))) {
            throw invalidProof("The resolved DID Document does not match the proof 'kid'.");
        }

        // 3. 키가 'authentication'에 등록되어 있어야 합니다
        List<String> authentication = didDocument.getAuthentication();
        if (authentication == null
                || authentication.stream().noneMatch(ref -> keyFragment.equals(fragment(ref)))) {
            throw invalidProof("The proof key is not registered for DID authentication.");
        }
        VerificationMethod method = didDocument.getVerificationMethod().stream()
                .filter(candidate -> keyFragment.equals(fragment(candidate.getId())))
                .findFirst()
                .orElseThrow(() -> invalidProof("The verification method is not found."));

        // 4. P-256 publicKeyMultibase를 공개 JWK로 변환
        try {
            byte[] compressed = MultiBaseUtils.decode(method.getPublicKeyMultibase());
            ECPublicKey publicKey = (ECPublicKey) KeyUtil.getPublicKeyObject(
                    KeyUtil.unCompressPublicKey(compressed));
            ECKey publicJwk = new ECKey.Builder(Curve.P_256, publicKey).keyID(keyId).build();
            return new ResolvedProofKey(holderDid, publicJwk.toJSONObject());
        } catch (Exception e) {
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_PROOF_INVALID,
                    "Failed to decode the DID authentication key.", e);
        }
    }

    // '?query'와 '#fragment'를 제외한 DID URL
    private String baseDid(String didUrl) { ... }

    // 마지막 '#' 뒤의 값. "pin"처럼 '#'이 없는 참조는 그대로 반환
    private String fragment(String value) { ... }

    private OID4VCIException invalidProof(String reason) {
        return new OID4VCIException(OID4VCIErrorCode.ERR_CODE_PROOF_INVALID, reason);
    }
}
```

*  `MultiBaseUtils`(`org.omnione.did.crypto.util`), `KeyUtil`(`org.omnione.did.oid4vc.formatter.util`), `DidDocument`/`VerificationMethod`(`org.omnione.did.data.model.did`)는 SDK 라이브러리에 포함되어 있으며, `ECKey`와 `Curve`는 Nimbus JOSE 클래스입니다.

---

## 11. 일회용 c_nonce (`CNonceStore.consume`)

Nonce Endpoint가 발급한 c_nonce는 한 번만 사용할 수 있습니다. Proof에 `nonce`
Claim이 있으면(10.1 참고) `CredentialService`는 모든 Proof와 Holder DID 검증이
끝난 후 검증된 c_nonce를 `CNonceStore.consume`으로 한 번 소비하며, `false`(이미
사용되었거나 만료됨)를 반환하면 `SSDKOVC03003` 오류로 요청이 실패합니다.
자격증명 폐기 Endpoint(12장 참고)도 폐기 토큰의 `nonce`를 같은 Store로 소비해야
하므로, c_nonce는 자격증명 Proof와 폐기 요청을 통틀어 한 번만 사용할 수 있습니다.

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

기본 `consume`은 `contains` 후 `remove`를 호출하므로 원자적이지 않습니다. 같은
c_nonce를 가진 두 요청이 동시에 들어오면 어느 한쪽이 삭제하기 전에 둘 다
`contains`를 통과할 수 있습니다. `InMemoryCNonceStore`(`CNonceStore` Bean이 없을 때
등록)와 예제 서버의 `JpaCNonceStore`는 모두 이 기본 구현을 사용합니다. 여러
인스턴스를 운영하거나 Wallet이 동시에 요청을 보낼 수 있다면, 확인과 소비가
원자적으로 수행되도록 `consume`을 Override합니다. 예를 들어 Row Lock을 사용하거나,
`update t_oid4vc_cnonce set consumed_at = now() where cnonce = ? and consumed_at is null and expires_at > now()`
처럼 정확히 한 행이 갱신될 때만 성공하는 조건부 Update를 사용합니다
([OID4VCI_SDK-SERVER_API_ko.md 2.5](OID4VCI_SDK-SERVER_API_ko.md#25-store-interfaces)도 참고).

### 11.1 JPA 구현 예시

**1. `consumed_at` 컬럼 추가**

```xml
<changeSet id="add-oid4vc-cnonce-consumed-at" author="oid4vc-team">
    <addColumn tableName="t_oid4vc_cnonce">
        <column name="consumed_at" type="TIMESTAMP"/>
    </addColumn>
</changeSet>
```

`Oid4vcCnonceEntity`에 대응하는 `consumedAt` 필드(`@Column(name = "consumed_at")`)를 추가합니다.

**2. Lock 조회를 포함한 Repository**

```java
@Repository
public interface Oid4vcCnonceRepository extends JpaRepository<Oid4vcCnonceEntity, Long> {
    Optional<Oid4vcCnonceEntity> findByCnonce(String cnonce);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from Oid4vcCnonceEntity n where n.cnonce = :cnonce")
    Optional<Oid4vcCnonceEntity> findByCnonceForUpdate(@Param("cnonce") String cnonce);
}
```

**3. 원자적 `consume`을 구현한 `CNonceStore`**

```java
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "spring.datasource.url")
public class JpaCNonceStore implements CNonceStore {

    private final Oid4vcCnonceRepository repository;

    @Override
    public void save(String cNonce) {
        Oid4vcCnonceEntity entity = new Oid4vcCnonceEntity();
        entity.setCnonce(cNonce);
        entity.setExpiresAt(LocalDateTime.now().plusMinutes(10));
        repository.save(entity);
    }

    @Override
    public boolean contains(String cNonce) {
        return repository.findByCnonce(cNonce).filter(this::isUsable).isPresent();
    }

    @Override
    public void remove(String cNonce) {
        consume(cNonce);
    }

    @Override
    @Transactional
    public boolean consume(String cNonce) {
        // Row Lock으로 같은 c_nonce를 사용하는 동시 요청을 직렬화합니다.
        return repository.findByCnonceForUpdate(cNonce)
                .filter(this::isUsable)
                .map(entity -> {
                    entity.setConsumedAt(LocalDateTime.now());
                    return true;
                })
                .orElse(false);
    }

    private boolean isUsable(Oid4vcCnonceEntity entity) {
        return entity.getConsumedAt() == null
                && (entity.getExpiresAt() == null || entity.getExpiresAt().isAfter(LocalDateTime.now()));
    }
}
```

- `contains`도 소비되었거나 만료된 값을 제외하므로, SDK는 Proof 검증 단계에서 이를 거부합니다.
- `remove`는 `consume`에 위임하므로 사용된 c_nonce는 삭제되지 않고 `consumed_at`으로 표시됩니다. 필요하면 별도 정리 작업으로 오래된 행을 삭제합니다.
- 호출자가 이미 트랜잭션 안에 있으면(예: 12.2의 폐기 서비스) `consume`은 그 트랜잭션에 참여하므로, 상태 변경이 실패하면 c_nonce 소비도 함께 Rollback됩니다.

---

## 12. 자격증명 폐기 Endpoint

SDK는 Holder 요청 자격증명 폐기(OpenDID 확장) 구성 요소를 제공하지만 Endpoint는
등록하지 않습니다. 응용 서버가 Endpoint를 제공하고, c_nonce와 Holder를 확인한 뒤
자격증명 상태를 `INVALID`로 변경합니다.

| SDK 제공 항목 | 설명 |
|---------------|------|
| `CredentialRevocationTokenVerifier` | `revocation_token`을 파싱·검증하고 `VerifiedCredentialRevocation`을 반환하는 Bean |
| `CredentialRevocationKeyResolver` | Holder 공개키를 조회하는 Functional Interface: `PublicKey resolve(String holderDid, String keyId)` |
| `CredentialRevocationRequest`, `CredentialRevocationResponse` | 요청·응답 DTO (`org.omnione.did.oid4vc.oid4vci.dto.revocation`) |
| `credential_revocation_endpoint` | Issuer Metadata 항목 (2.2 참고) |
| `SSDKOVC08000` - `SSDKOVC08003` | 오류 코드 (HTTP 400, `OID4VCISDKError.md` 참고) |

Endpoint 등록과 보안, Holder 키 조회, 상태 참조로 발급 건 조회, Holder DID 확인,
c_nonce 소비, 상태 변경은 응용 서버가 구현합니다.

### 12.1 폐기 토큰

`CredentialRevocationTokenVerifier.verify(token, keyResolver)`는 다음을 확인합니다.

| 항목 | 규칙 |
|------|------|
| 형식 | Compact JWS. 비어 있거나 형식이 잘못되면 `SSDKOVC08000` |
| 헤더 `alg` | `ES256`. 조회된 키가 P-256 EC 공개키가 아니면 `SSDKOVC08003` |
| 헤더 `typ` | `opendid-credential-revocation+jwt` |
| 헤더 `kid` | DID URL(`did:...` 뒤에 `?query` 또는 `#fragment`). DID 부분이 `iss`와 같아야 합니다 |
| `iss` | Holder DID |
| `iat`, `exp` | 필수. `exp`는 `iat`보다 이후이며 최대 5분 이내. 60초의 시간 오차를 허용하며, 만료된 토큰은 `SSDKOVC08002` |
| `nonce` | 필수. Nonce Endpoint가 발급한 c_nonce |
| `credential_status.status_list.uri`, `credential_status.status_list.idx` | 필수. `idx`는 0 이상의 정수 |
| `aud` | 확인하지 않음 |

그 외 헤더·Claim 오류는 `SSDKOVC08001`, 잘못된 서명은 `SSDKOVC04001`을 반환합니다.
Key Resolver가 던진 예외는 그대로 전달됩니다(12.2 예시는 이를 `SSDKOVC08003`으로
감쌉니다). Verifier는 nonce의 사용 여부나 서명자가 자격증명 보유자인지는 확인하지
않으므로 호출자가 두 가지를 모두 확인해야 합니다. `VerifiedCredentialRevocation`에는
`holderDid`, `keyId`, `nonce`, `statusListUri`, `statusListIndex`, `issuedAt`,
`expiresAt`이 포함됩니다. API 상세는
[OID4VCI_SDK-SERVER_API_ko.md 1.4](OID4VCI_SDK-SERVER_API_ko.md#14-자격증명-폐기)를 참고합니다.

### 12.2 구현 예시

**1. 발급 시 Holder DID 저장**

발급 테이블에 `subject_did` 같은 컬럼을 추가하고 `CredentialStatusLifecycle`의 인자
4개 `allocate`에서 값을 채웁니다(9.1 참고). 예제 서버의 `JpaCredentialStatusLifecycle`은
인자 3개 메서드만 구현하므로 다음과 같은 Override를 추가합니다.

```java
@Override
@Transactional
public Optional<CredentialStatusAllocation> allocate(
        String userId, String subjectDid, String configId, String format) throws OID4VCIException {
    Optional<CredentialStatusAllocation> allocation = allocate(userId, configId, format);
    allocation.flatMap(allocated -> issuanceRepository.findByIssuanceIdForUpdate(allocated.issuanceId()))
            .ifPresent(issuance -> issuance.setSubjectDid(subjectDid));
    return allocation;
}
```

**2. 폐기 서비스**

```java
@Service
@RequiredArgsConstructor
public class CredentialRevocationService {

    private final CredentialRevocationTokenVerifier tokenVerifier;      // SDK
    private final ProofKeyResolver proofKeyResolver;                    // 10.2 참고
    private final CNonceStore cNonceStore;                              // 11장 참고
    private final Oid4vcCredentialIssuanceRepository issuanceRepository;
    private final CredentialManagementService credentialManagementService;

    @Transactional(rollbackFor = Exception.class)
    public CredentialRevocationResponse revoke(CredentialRevocationRequest request)
            throws OID4VCIException {
        // 1. Holder의 authentication 키로 폐기 토큰 검증
        VerifiedCredentialRevocation verified = tokenVerifier.verify(
                request == null ? null : request.getRevocationToken(), this::resolveHolderKey);

        // 2. status_list.uri + idx로 발급된 자격증명 조회 (Row Lock)
        Oid4vcCredentialIssuanceEntity issuance = issuanceRepository
                .findByStatusReferenceForUpdate(verified.statusListUri(), verified.statusListIndex())
                .filter(found -> found.getIssuanceState() == IssuanceState.ISSUED)
                .orElseThrow(() -> new OID4VCIException(
                        OID4VCIErrorCode.ERR_CODE_STATUS_LIST_CREDENTIAL_NOT_FOUND));

        // 3. 발급 시 증명된 Holder DID만 자격증명을 폐기할 수 있음
        if (!verified.holderDid().equals(issuance.getSubjectDid())) {
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_REVOCATION_INVALID_TOKEN,
                    "iss does not match the credential holder");
        }

        // 4. c_nonce 1회 소비 (재전송 방지)
        if (!cNonceStore.consume(verified.nonce())) {
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_PROOF_INVALID_NONCE);
        }

        // 5. 상태를 INVALID로 변경 (전이 규칙, List 버전, 이력).
        //    이미 INVALID인 자격증명은 폐기된 것으로 응답
        LocalDateTime revokedAt = issuance.getCredentialStatus() == CredentialStatus.INVALID
                ? issuance.getStatusChangedAt()
                : credentialManagementService.changeStatus(issuance.getIssuanceId(),
                        CredentialStatus.INVALID, "USER_REQUEST", verified.holderDid())
                        .statusChangedAt();

        return new CredentialRevocationResponse(
                new CredentialRevocationResponse.CredentialStatusResult(
                        new CredentialRevocationResponse.StatusListReference(
                                verified.statusListUri(), verified.statusListIndex()),
                        CredentialStatus.INVALID.name()),
                revokedAt.atZone(ZoneId.systemDefault()).toInstant());
    }

    // CredentialRevocationKeyResolver: 10.2의 DID 키 조회를 재사용
    private PublicKey resolveHolderKey(String holderDid, String keyId) throws OID4VCIException {
        try {
            ProofKeyResolver.ResolvedProofKey key = proofKeyResolver.resolve(keyId);
            if (!holderDid.equals(key.subjectDid())) {
                throw new IllegalStateException("kid is not controlled by iss");
            }
            return ECKey.parse(key.publicJwk()).toECPublicKey();
        } catch (Exception e) {
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_REVOCATION_KEY_RESOLUTION_FAILED,
                    "Failed to resolve the Holder authentication key.", e);
        }
    }
}
```

- `findByStatusReferenceForUpdate`는 응용 서버의 Repository 메서드로, `statusList.listUri`와 `statusListIndex`에 대한 `PESSIMISTIC_WRITE` 조회입니다.
- `CredentialManagementService.changeStatus`는 예제 서버의 상태 서비스입니다. `CredentialStatusTransitionPolicy`를 적용하고 Status List 버전을 올리며 상태 이력을 기록합니다. `CredentialStatusLifecycle`에는 상태 변경 메서드가 없습니다.
- 토큰 검증, 발급 건 조회, Holder DID 확인, c_nonce 소비, 상태 변경은 하나의 트랜잭션에서 수행됩니다. 상태 변경이 실패하면 c_nonce 소비도 Rollback되며, Wallet은 새 c_nonce로 재시도합니다.

**3. 컨트롤러, Endpoint 등록, 보안**

```java
// CredentialIssuanceController
public CredentialRevocationResponse revokeCredential(@RequestBody CredentialRevocationRequest request)
        throws OID4VCIException {
    return credentialRevocationService.revoke(request);
}

// IssuerEndpointConfig.registerIssuerEndpoints()
registerEndpoint(metadata.getCredentialRevocationEndpoint(), RequestMethod.POST,
        "revokeCredential", CredentialRevocationRequest.class);

// IssuerSecurityConfig: Access Token 없음. revocation_token이 Holder를 인증
.securityMatcher(..., "/credential-lifecycle/**")   // anyRequest().permitAll()로 처리
```

**4. Issuer Metadata에 Endpoint 공개**

```json
{
  "credential_revocation_endpoint": "http://10.48.17.124:8082/credential-lifecycle/revoke"
}
```

Wallet은 메타데이터의 전체 URL을 사용합니다. 메타데이터 값과 등록한 매핑이
일치하면 어떤 경로든 사용할 수 있습니다. 위 경로는 did-issuer-server 참조 구현을
따른 것으로, did-issuer-server는 고정 경로 `/credential-lifecycle/revoke`를 등록하고
메타데이터를 제공할 때 `credential_revocation_endpoint`를
`{credential_issuer}/credential-lifecycle/revoke`로 설정합니다.

### 12.3 요청 및 응답 예시

**요청**

```http
POST /credential-lifecycle/revoke
Content-Type: application/json;charset=utf-8

{
    "revocation_token": "eyJhbGciOiJFUzI1NiIsInR5cCI6Im9wZW5kaWQtY3JlZGVudGlhbC1yZXZvY2F0aW9uK2p3dCIsImtpZCI6ImRpZDpvbW46aG9sZGVyP3ZlcnNpb25JZD0xI3BpbiJ9.payload.signature"
}
```

```json
// revocation_token 헤더 및 Payload (디코딩)
{ "alg": "ES256", "typ": "opendid-credential-revocation+jwt", "kid": "did:omn:holder?versionId=1#pin" }
{
    "iss": "did:omn:holder",
    "iat": 1792545300,
    "exp": 1792545600,
    "nonce": "8qvJQO7TjZlE5M0wL8OaGA",
    "credential_status": {
        "status_list": { "uri": "http://10.48.17.124:8082/status-lists/1", "idx": 42 }
    }
}
```

**응답**

```json
{
    "credential_status": {
        "status_list": { "uri": "http://10.48.17.124:8082/status-lists/1", "idx": 42 },
        "status": "INVALID"
    },
    "revoked_at": "2026-10-21T01:15:01.123456Z"
}
```

서비스에서 발생한 `OID4VCIException`은 SDK의 `GlobalExceptionHandler`를 통해 오류
코드의 HTTP 상태로 반환됩니다(예: `SSDKOVC08001` -> 400, `SSDKOVC07002` -> 404).
