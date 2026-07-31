# OID4VCI SDK Integration Guide

This document explains how to integrate `issuer-sdk` and `authorization-sdk` into an application server (Issuer Server) to build an OID4VC-based Verifiable Credential (VC) issuance system.

In addition, for the latest SDK version, it is recommended to validate the integration in the following order.

1. Add the SDK JARs and required dependencies to the project.
2. Include the SDK packages in the Spring Boot scan scope.
3. Configure the issuer, authorization, database, and wallet property files.
4. Prepare the Issuer metadata.
5. Implement the application server components and DB mode components.
6. Set `issuer.sdk.config-source.type` and verify the issuance flow.

---

## 0. Add SDK Dependencies (Build Configuration)

### 0.1 Development Environment
*   **Java**: 21
*   **Spring Boot**: 3.2.4
*   **Build Tool**: Gradle

### 0.2 Place the JAR Files
Place the prepared SDK and related library JAR files in the project's `libs` directory.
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


### 0.3 Dependency Configuration (`build.gradle`)
Include all JAR files in the `libs` directory as dependencies.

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


    // Utilities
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

## 1. Apply Property Files (Configuration)

Use Spring Boot's configuration file separation mechanism to manage SDK and infrastructure settings.

### 1.1 `application.yml` (Main Configuration)
Import each module-specific property file from the main configuration file.

```yaml
spring:
  config:
    import:
      - "classpath:application-issuer-sdk.yml"       # Issuer SDK configuration
      - "classpath:application-authorization-server.yml" # Authorization Server SDK configuration
      - "classpath:application-database.yml"         # DB configuration
      - "classpath:application-wallet.yml"           # Wallet configuration
```

### 1.2 `application-issuer-sdk.yml`
Define the metadata path, external service URLs, and security settings required for the Issuer SDK.

```yaml
issuer:
  server-ip: 10.48.17.124 # Server IP
  server-port: 8082 # Server port
  base-url: http://${issuer.server-ip}:${issuer.server-port}
  data-dir: /path/to/data # Directory containing metadata and certificates
  metadata-file-path: metadata/issuer_meta_univ.json # Metadata file path (relative to data-dir)
  # Certificate files and paths for x5c proof verification
  root-ca-file-name: rootCA.crt 
  root-ca-file-name: cert/rootCA.crt
  issuer-cert-file-name: cert/issuer.crt
  intermediate-cert-file-name: cert/intermediate.crt
  holder-cert-file-name: cert/holder.crt
  wallet-file-name: forten.wallet
  # Supported credential formats and identifiers for issuance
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

# Authorization server and resource server security settings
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

Additional configuration items are as follows.

- `issuer.sdk.config-source.type`: Selects the credential configuration source
- `issuer.sdk.config-source.priority`: Priority when `type=composite` is used

Possible values for `issuer.sdk.config-source.type`:

- `yaml`
- `db`
- `composite`

Possible values for `issuer.sdk.config-source.priority`:

- `db-first`
- `yaml-first`

The `format` value must exactly match one of the values supported by the SDK. For example:

- `open-did-vc`
- `dc+sd-jwt`
- `dc+sd-jwt-did`
- `mso-mdoc`

### 1.3 `application-authorization-server.yml`
Define settings related to the Authorization Server. (OAuth2 client and integration settings)

```yaml
issuer:
  server-ip: 10.48.17.124 # Server IP
  server-port: 8082 # Server port
  base-url: https://${issuer.server-ip}

# Settings when Google login is enabled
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
    # Configuration values used during client registration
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
Configure database connection information.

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
Configure wallet information.

```yaml
wallet:
  file-path: forten.wallet
  password: 123456
```

---

## 2. Apply Issuer Metadata

Define and apply the Issuer Metadata, which is an important part of the OID4VC protocol.

### 2.1 Create the Metadata File (`issuer_meta_univ.json`)
Place it under the `metadata/` directory and define each **endpoint URL** and **supported credential configuration**.

```json
{
  "credential_issuer": "http://10.48.17.124:8080",
  "credential_offer_endpoint": "http://10.48.17.124:8080/credential-offer",
  "credential_endpoint": "http://10.48.17.124:8080/credential",
  "nonce_endpoint": "http://10.48.17.124:8080/nonce",
  ...
}
```
*   **Important:** The endpoint URLs defined here are used by the SDK when dynamically mapping controllers.

For the latest SDK, the following items must be provided.

- `credential_issuer`
- `credential_offer_endpoint`
- `credential_endpoint`
- `nonce_endpoint`
- `deferred_credential_endpoint`
- `notification_endpoint`
- `credential_configurations_supported`

Example:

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

## 3. Config Development

### 3.1 Security Filter Chain (`IssuerSecurityConfig`)
Configure access token validation logic through OAuth2 Resource Server settings.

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

### 3.2 Request Mapping (Dynamic Mapping)
Read the URLs defined in the metadata and dynamically connect them to controller methods.

```java
@Configuration
@RequiredArgsConstructor
public class IssuerEndpointConfig {

    private final RequestMappingHandlerMapping requestMappingHandlerMapping;
    private final CredentialService credentialService;
    private final CredentialIssuanceController credentialIssuanceController;

    // ... Inject controllers

    @EventListener(ApplicationReadyEvent.class)
    public void registerIssuerEndpoints() {
        try {
             // Read metadata URLs and map them to controller methods
            IssuerMetadataResponse metadata = credentialService.getIssuerMetadata();

            registerEndpoint(metadata.getCredentialOfferEndpoint(), RequestMethod.GET, "getCredentialOffer", String.class);
            registerEndpoint(metadata.getCredentialEndpoint(), RequestMethod.POST, "issueCredential", CredentialRequest.class, Jwt.class);
            registerEndpoint(metadata.getNonceEndpoint(), RequestMethod.POST, "handleNonce");
            registerEndpoint(metadata.getDeferredCredentialEndpoint(), RequestMethod.POST, "getDeferredCredential", DeferredCredentialRequest.class, Jwt.class);
            registerEndpoint(metadata.getNotificationEndpoint(), RequestMethod.POST, "handleNotification", NotificationRequest.class);

            // ... Register additional endpoints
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

## 4. Controller Development

Implement a controller that calls the SDK's `CredentialService` to handle the actual business logic. For dynamic mapping, remove method-level annotations such as `@PostMapping`, or write the controller in a way that is compatible with dynamic configuration.

```java
@RestController
@RequiredArgsConstructor
public class CredentialIssuanceController {

    private final CredentialService credentialService;

    public CredentialIssuanceController(CredentialService credentialService) {
        this.credentialService = credentialService;
    }

    // Dynamic mapping target (no URL annotation)
    // When using PathVariable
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

*  The `IssuanceGatewayController`, `MetadataController`, and `UserClaimsController` implemented in the sample are controllers configured for testing purposes. Adjust the implementation as needed for your actual environment.

---

## 5. DB Environment Setup and Implementation Development

Develop the database schema management and JPA-based implementations.

### 5.1 Apply Liquibase
Use Liquibase to manage the database schema change history.
Use `src/main/resources/db/changelog/master.xml` as the entry point for managing change sets.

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

**set.0/project-init_oid4vc.xml:** (table creation example)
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
            <!-- ... other columns omitted -->
        </createTable>
    </changeSet>
</databaseChangeLog>
```

### 5.2 Develop DB Implementations (Entity, Repository, Adapter)
The SDK defines only interfaces (`Store`), and the actual data persistence must be implemented by the application server. Below is an example implementation related to `CredentialOffer`.

**1. Entity Class (`Oid4vcOfferEntity.java`):**
Map the DB table using JPA annotations.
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

**2. Repository Interface (`Oid4vcOfferRepository.java`):**
Extend Spring Data JPA to provide CRUD functionality.
```java
@Repository
public interface Oid4vcOfferRepository extends JpaRepository<Oid4vcOfferEntity, String> {
    Optional<Oid4vcOfferEntity> findByOfferId(String offerId);
    Optional<Oid4vcOfferEntity> findByPreAuthCode(String preAuthCode);
}
```

**3. JPA Component / Adapter (`JpaCredentialOfferStore.java`):**
Implement the SDK's `CredentialOfferStore` interface so that the SDK can handle data persistence and retrieval through the repository.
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
        // ... DTO -> Entity conversion logic
        repository.save(entity);
    }
    
    // ... implement other methods
}
```

**Note: If you want to build a test environment without DB configuration, you can run the server without DB integration by simply commenting out the following settings, without implementing separate DB logic in the application server.*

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
///////////////// comment out //////////////////////
// @EnableJpaAuditing
// @EnableJpaRepositories(basePackages = {
// 		"com.example.did.oid4vc.issuer.db.repository",
// 		"org.omnione.did.oid4vc.oid4vci"
// })
// @EntityScan(basePackages = {
// 		"com.example.did.oid4vc.issuer.db.entity",
// 		"org.omnione.did.oid4vc.oid4vci"
// })
///////////////// comment out //////////////////////
@EnableConfigurationProperties({IssuerProperties.class, WalletProperty.class})
public class IssuerApplication {

	public static void main(String[] args) {
		SpringApplication.run(IssuerApplication.class, args);
	}

}


// applicaiton.yml

spring:
///////////////// add DB exclusions //////////////////////
  autoconfigure:
    exclude:
      - org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration
      - org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration
      - org.springframework.boot.autoconfigure.jdbc.DataSourceTransactionManagerAutoConfiguration
      - org.springframework.boot.autoconfigure.liquibase.LiquibaseAutoConfiguration

  config:
    import:
    ///////////////// comment out //////////////////////
    # - "classpath:application-database-local.yml"
    ///////////////// comment out //////////////////////
      - "classpath:application-authorization-server-local.yml"
      - "classpath:application-issuer-sdk-local.yml"
      - "classpath:application-wallet.yml"
```

### 5.3 Additional Implementation for Credential Configuration DB Mode
In the latest SDK, when using `issuer.sdk.config-source.type=db` or `composite`, an additional implementation is required to load credential configurations.

**1. Table creation example**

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

**2. Entity example**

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

**3. Repository example**

```java
public interface Oid4vcCredentialConfigRepository extends JpaRepository<Oid4vcCredentialConfigEntity, Long> {
    List<Oid4vcCredentialConfigEntity> findAllByEnabledTrue();
    List<Oid4vcCredentialConfigEntity> findAllByConfigIdAndEnabledTrue(String configId);
    List<Oid4vcCredentialConfigEntity> findAllByCredentialIdentifierAndEnabledTrue(String credentialIdentifier);
}
```

**4. `dbCredentialConfigurationSource` implementation example**

The bean name must be `dbCredentialConfigurationSource`.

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
        // Return by grouping rows with the same config_id into a single configuration
    }
}
```

**5. Initial data example**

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

## 6. Provider Development

Implement providers that supply user information and cryptographic keys required for issuance.

### 6.1 UserDataProvider
Return claim information to be included in the VC based on the user ID (Subject). You can configure it to prioritize dynamic data by integrating with `UserClaimsStore`.

```java
@Service
@RequiredArgsConstructor
public class MockUserDataProvider implements UserDataProvider {
    private final UserClaimsStore userClaimsStore;

    @Override
    public Map<String, Object> getUserClaims(String userId, String credentialType) {
        // 1. Check dynamic claim storage first (higher priority)
        Map<String, Object> dynamicClaims = userClaimsStore.getClaims(userId, credentialType);
        if (dynamicClaims != null && !dynamicClaims.isEmpty()) {
            return dynamicClaims;
        }

        // 2. Return default values (fallback)
        return Map.of("given_name", "Gildong", "family_name", "Hong");
    }
}
```

### 6.2 KeyDataProvider
Return the key information to be used for issuer signing.
```java
@Service
public class MockKeyDataProvider implements KeyDataProvider {
    @Override
    public IssuerKeyInfo getKeyInfo(String userId, String credentialType) {
        // Integrate with KMS or load from keystore



        // Define signer when using a wallet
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

## 7. Apply Sample Page (Overriding)

The issuance page (for example, providing QR codes) can either use the default page provided by the SDK as-is, or be customized and overridden as needed.

### 7.1 Implement View Controller (`IssuanceGatewayController`)
Use the SDK's `IssuanceGatewayService` to generate QR code data and return the view.

```java
@Slf4j
@Controller
@RequiredArgsConstructor
public class IssuanceGatewayController {

    private final IssuanceGatewayService issuanceGatewayService;

    // 1. Enter issuance page (return View)
    @GetMapping("/oid4vci/test")
    public String issue(Model model) {
        // src/main/resources/templates/issue_credential.html
        return "issue_credential";
    }

    // 2. QR data generation API
    @PostMapping("/qr-data/generate-qr")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> generateQrData(@RequestBody Map<String, String> data) {
        String userId = data.get("userId");
        String grantType = data.get("grantType");
        String offerType = data.get("offerType");
        String scheme = data.get("scheme");
        String configurationId = data.get("credentialConfigurationId");

        try {
            // Generate Credential Offer URI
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

### 7.2 View Template (`issue_credential.html`)
Create `issue_credential.html` under `src/main/resources/templates/`. The example server already includes this template and returns the matching `issue_credential` view name.

```html
<!DOCTYPE html>
<html>
<head>
    <title>Custom Issuance Page</title>
</head>
<body>
    <h1>Credential Issuance</h1>
    <!-- Generate QR by calling /qr-data/generate-qr via JavaScript -->
</body>
</html>
```

---

## 8. Credential Configuration Operation Modes

### 8.1 YAML Mode
If you want to use fixed configuration values, set it as follows.

```yaml
issuer:
  sdk:
    config-source:
      type: yaml
```

### 8.2 DB Mode
If you want to load credential configurations from the DB, set it as follows.

```yaml
issuer:
  sdk:
    config-source:
      type: db
```

Required preparation items:

- `t_oid4vc_credential_config` table
- Entity
- Repository
- `dbCredentialConfigurationSource`
- Initial data

### 8.3 Composite Mode
If you want to use both YAML and DB together, set it as follows.

```yaml
issuer:
  sdk:
    config-source:
      type: composite
      priority: db-first
```

---

## 9. Token Status List Integration

The example server persists credential lifecycle and Token Status List data with
JPA. Include `set.1/credential-status-list.xml` from the Liquibase master
changelog and provide the SDK with a `CredentialStatusLifecycle` bean. When the
bean is absent, SD-JWT and mdoc issuance continues without a status reference.

The public protocol endpoint is:

```http
GET /status-lists/{listId}
Accept: application/statuslist+jwt
```

It can be disabled with:

```properties
issuer.status-list.endpoint-enabled=false
```

Protect `/admin/credentials/**`, `/admin/status-lists/**`, and non-health
Actuator endpoints with the `credential_admin` scope. Enable scheduling when
using the expiration job:

```java
@EnableScheduling
@SpringBootApplication
public class IssuerApplication {
}
```

The issuer automatically allocates and signs status references for
`dc+sd-jwt*` and `mso-mdoc*` formats. State-changing administration should use
the management endpoints rather than modifying list bits directly so that
transition rules and audit history remain consistent.
