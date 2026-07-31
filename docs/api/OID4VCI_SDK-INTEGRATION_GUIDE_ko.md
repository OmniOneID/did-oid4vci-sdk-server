# OID4VCI SDK 적용 가이드

본 문서는 응용 서버(Issuer Server)에 `issuer-sdk` 및 `authorization-sdk`를 통합하여 OID4VC 기반의 자격증명(VC) 발급 시스템을 구축하는 방법을 설명합니다.

추가로, 최신 SDK 기준으로는 다음 순서로 적용 여부를 점검하는 것을 권장합니다.

1. SDK JAR 및 필수 의존성을 프로젝트에 추가
2. Spring Boot 스캔 범위에 SDK 패키지를 포함
3. issuer, authorization, database, wallet 프로퍼티 파일 구성
4. Issuer metadata 준비
5. 응용 서버 구현체 및 DB 모드 구현체 작성
6. `issuer.sdk.config-source.type` 설정 후 발급 경로 검증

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
  root-ca-file-name: rootCA.crt 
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
      VerifiableIdSDCert:
        format: dc+sd-jwt-cert
        identifiers:
          - NationalIDCert
      mDoc:
        format: mso-mdoc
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

`format` 값은 SDK가 지원하는 값과 정확히 일치해야 합니다. 예:

- `open-did-vc`
- `dc+sd-jwt`
- `dc+sd-jwt-did`
- `mso-mdoc`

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

---

## 3. Config 개발

### 3.1 Security Filter Chain (`IssuerSecurityConfig`)
OAuth2 Resource Server 설정을 통해 Access Token 검증 로직을 구성합니다.

```java
@Configuration
@EnableWebSecurity
public class IssuerSecurityConfig {
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .securityMatcher("/credential/**", "/credential-offer/**", "/deferred_credential", "/nonce", "/notification", "/.well-known/**", "/qr-data/**", "/oid4vci/**", "/get-credential-identifier", "/metadata-page", "/api/metadata/**", "/claims-page", "/api/claims/**")
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/credential/**").authenticated()
                        .anyRequest().permitAll())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()))
                .csrf(csrf -> csrf.disable());
        return http.build();
    }
}
```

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

            registerEndpoint(metadata.getCredentialOfferEndpoint(), RequestMethod.GET, "getCredentialOffer", String.class);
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
                path = path.endsWith("/") ? path + "{request_id}" : path + "/{request_id}";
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
@RequiredArgsConstructor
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
        Object response = credentialService.issueCredential(request, accessToken);
        if (response instanceof DeferredIssuanceResponse) {
            return ResponseEntity.accepted().body(response);
        } else {
            return ResponseEntity.ok(response);
        }
    }

    public CredentialResponse getDeferredCredential(@RequestBody DeferredCredentialRequest request,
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

</databaseChangeLog>
```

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

**참고 : DB 설정 없이 테스트 환경을 구성하고자 하는 경우, 응용 서버 내에 별도의 DB 로직을 구현할 필요 없이 다음 설정만 주석 처리하면 DB 연동 없이 서버를 구동할 수 있습니다.*

```java
// IssuerApplication.java

@SpringBootApplication(scanBasePackages = {
		"com.example.did.oid4vc.issuer",
		"org.omnione.did.oid4vc.oid4vci",
		"org.omnione.did.oid4vc.formatter"
})
@EnableFeignClients(basePackages = {
		"com.example.did.oid4vc.issuer",
		"org.omnione.did.oid4vc.oid4vci"
})
///////////////// 주석 처리 //////////////////////
// @EnableJpaAuditing
// @EnableJpaRepositories(basePackages = {
// 		"com.example.did.oid4vc.issuer.db.repository",
// 		"org.omnione.did.oid4vc.oid4vci"
// })
// @EntityScan(basePackages = {
// 		"com.example.did.oid4vc.issuer.db.entity",
// 		"org.omnione.did.oid4vc.oid4vci"
// })
///////////////// 주석 처리 //////////////////////
@EnableConfigurationProperties({IssuerProperties.class, WalletProperty.class})
public class IssuerApplication {

	public static void main(String[] args) {
		SpringApplication.run(IssuerApplication.class, args);
	}

}


// applicaiton.yml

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
  ('VerifiableIdSDCert', 'dc+sd-jwt-did', 'NationalIDWithDID', true),
  ('mDoc', 'mso-mdoc', 'mDL', true),
  ('mDoc', 'mso-mdoc', 'mDocPID', true);
```

---

## 6. Provider 개발

발급에 필요한 사용자 정보와 암호화 키를 제공하는 Provider를 구현합니다.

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
                return finalWalletManager.generateCompactSignatureFromHash(keyId, hash);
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

예제 서버는 Credential Lifecycle과 Token Status List 데이터를 JPA로
저장합니다. Liquibase Master Changelog에서
`set.1/credential-status-list.xml`을 Include하고 SDK에
`CredentialStatusLifecycle` Bean을 제공해야 합니다. Bean이 없으면
SD-JWT와 mdoc은 상태 참조 없이 기존 방식으로 발급됩니다.

공개 프로토콜 Endpoint는 다음과 같습니다.

```http
GET /status-lists/{listId}
Accept: application/statuslist+jwt
```

다음 설정으로 비활성화할 수 있습니다.

```properties
issuer.status-list.endpoint-enabled=false
```

`/admin/credentials/**`, `/admin/status-lists/**`, Health 이외의 Actuator
Endpoint는 `credential_admin` Scope로 보호합니다. 만료 작업을 사용할
경우 Scheduling을 활성화합니다.

```java
@EnableScheduling
@SpringBootApplication
public class IssuerApplication {
}
```

Issuer는 `dc+sd-jwt*`, `mso-mdoc*` Format의 상태 참조를 자동 할당하고
서명합니다. 상태 전이 규칙과 감사 이력을 일관되게 유지하려면 List Bit를
직접 수정하지 말고 관리 Endpoint를 통해 상태를 변경해야 합니다.
