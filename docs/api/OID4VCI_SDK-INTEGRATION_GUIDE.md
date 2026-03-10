# OID4VCI SDK Integration Guide

This document describes how to build an OID4VC-based Verifiable Credential (VC) issuance system by integrating the `issuer-sdk` and `authorization-sdk` into an application server (Issuer Server).

---

## 0. Adding SDK Dependencies (Build Configuration)

### 0.1 Development Environment
*   **Java**: 21
*   **Spring Boot**: 3.2.4
*   **Build Tool**: Gradle

### 0.2 JAR File Placement
Place the prepared SDK and related library JAR files in the `libs` directory at the project root.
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
Include all JAR files in the `libs` directory in the dependencies.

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
    // ...
}
```

---

## 1. Property File Configuration (Configuration)

Manage SDK and infrastructure settings using Spring Boot's configuration file separation feature.

### 1.1 `application.yml` (Main Configuration)
Import property files for each module in the main configuration file.

```yaml
spring:
  config:
    import:
      - "classpath:application-issuer-sdk.yml"       # Issuer SDK Configuration
      - "classpath:application-authorization-server.yml" # Authorization Server SDK Configuration
      - "classpath:application-database.yml"         # DB Configuration
      - "classpath:application-wallet.yml"           # Wallet Configuration
```

### 1.2 `application-issuer-sdk.yml`
Define metadata paths, external service URLs, and security settings required for Issuer SDK operation.

```yaml
issuer:
  server-ip: 10.48.17.124 # Server IP
  server-port: 8082 # Server Port
  base-url: http://${issuer.server-ip}:${issuer.server-port}
  data-dir: /path/to/data # Directory containing metadata and certificates
  metadata-file-path: metadata/issuer_meta_univ.json # Metadata file path (relative to data-dir)
  # Certificate files and paths for x5c proof verification
  root-ca-file-name: cert/rootCA.crt
  issuer-cert-file-name: cert/issuer.crt
  intermediate-cert-file-name: cert/intermediate.crt
  holder-cert-file-name: cert/holder.crt
  wallet-file-name: forten.wallet
  # Supported Credential formats and identifiers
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

# Authorization Server and Resource Server Security Settings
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

### 1.3 `application-authorization-server.yml`
Define Authorization Server-related settings (OAuth2 Client and integration settings).

```yaml
issuer:
  server-ip: 10.48.17.124 # Server IP
  server-port: 8082 # Server Port
  base-url: https://${issuer.server-ip}

# Configuration for Google Login (if applicable)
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
    # Settings for Client Registration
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

## 2. Applying Issuer Metadata

Define and apply Issuer Metadata, which is crucial in the OID4VC protocol.

### 2.1 Writing Metadata File (`issuer_meta_univ.json`)
Located in the `metadata/` directory, it defines each **Endpoint URL** and **supported Credential configurations**.

```json
{
  "credential_issuer": "http://10.48.17.124:8080",
  "credential_offer_endpoint": "http://10.48.17.124:8080/credential-offer",
  "credential_endpoint": "http://10.48.17.124:8080/credential",
  "nonce_endpoint": "http://10.48.17.124:8080/nonce",
  ...
}
```
*   **Important:** The Endpoint URLs defined here are used by the SDK to dynamically map to controller methods.

---

## 3. Config Development

### 3.1 Security Filter Chain (`IssuerSecurityConfig`)
Configure Access Token verification logic through OAuth2 Resource Server settings.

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

    // ... Inject Controllers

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

            // ... Register other endpoints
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

Implement controllers that process actual business logic by calling the SDK's `CredentialService`. For dynamic mapping, remove `@PostMapping` and other annotations from the method level, or write them to be compatible with dynamic configuration.

```java
@RestController
@RequiredArgsConstructor
public class CredentialIssuanceController {

    private final CredentialService credentialService;

    public CredentialIssuanceController(CredentialService credentialService) {
        this.credentialService = credentialService;
    }

    // Target for dynamic mapping (no URL annotations)
    // When using PathVariable
    public CredentialOfferResponse getCredentialOffer(@PathVariable("request_id") String request_id) throws OID4VCIException {
        CredentialOfferRequest request = new CredentialOfferRequest();
        request.setUserId("test");
        CredentialOfferResponse response = credentialService.processCredentialOffer(request_id, request);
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

*   `IssuanceGatewayController`, `MetadataController`, and `UserClaimsController` implemented in the sample are for testing purposes and should be implemented according to the actual situation.

---

## 5. DB Environment Configuration and Implementation Development

Develop database schema management and JPA implementations.

### 5.1 Applying Liquibase
Use Liquibase to manage DB schema change history.
Manage changeSets starting from the `src/main/resources/db/changelog/master.xml` file.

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

**set.0/project-init_oid4vc.xml:** (Example table creation)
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
            <!-- ... omit other columns -->
        </createTable>
    </changeSet>
</databaseChangeLog>
```

### 5.2 DB Implementation Development (Entity, Repository, Adapter)
The SDK only defines the interface (`Store`), and the application server must implement the actual data storage. Here is an example implementation related to `CredentialOffer`.

**1. Entity Class (Oid4vcOfferEntity.java):**
Map to the DB table using JPA annotations.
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
Provides CRUD functionality by inheriting from Spring Data JPA.
```java
@Repository
public interface Oid4vcOfferRepository extends JpaRepository<Oid4vcOfferEntity, String> {
    Optional<Oid4vcOfferEntity> findByOfferId(String offerId);
    Optional<Oid4vcOfferEntity> findByPreAuthCode(String preAuthCode);
}
```

**3. JPA Component / Adapter (JpaCredentialOfferStore.java):**
Implement the SDK's `CredentialOfferStore` interface to handle data storage/retrieval logic requested by the SDK through the Repository.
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

**Note: If you want to configure a test environment without DB settings, you can run the server without DB integration by commenting out the following settings in the application server.*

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
///////////////// Comment out //////////////////////
// @EnableJpaAuditing
// @EnableJpaRepositories(basePackages = {
// 		"com.example.did.oid4vc.issuer.db.repository",
// 		"org.omnione.did.oid4vc.oid4vci"
// })
// @EntityScan(basePackages = {
// 		"com.example.did.oid4vc.issuer.db.entity",
// 		"org.omnione.did.oid4vc.oid4vci"
// })
////////////////////////////////////////////////////
@EnableConfigurationProperties({IssuerProperties.class, WalletProperty.class})
public class IssuerApplication {

	public static void main(String[] args) {
		SpringApplication.run(IssuerApplication.class, args);
	}

}

// application.yml

spring:
///////////////// Add DB exclusions //////////////////////
  autoconfigure:
    exclude:
      - org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration
      - org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration
      - org.springframework.boot.autoconfigure.jdbc.DataSourceTransactionManagerAutoConfiguration
      - org.springframework.boot.autoconfigure.liquibase.LiquibaseAutoConfiguration

  config:
    import:
    ///////////////// Comment out //////////////////////
    # - "classpath:application-database-local.yml"
    ////////////////////////////////////////////////////
      - "classpath:application-authorization-server-local.yml"
      - "classpath:application-issuer-sdk-local.yml"
      - "classpath:application-wallet.yml"
```

---

## 6. Provider Development

Implement Providers that provide user information and cryptographic keys required for issuance.

### 6.1 UserDataProvider
Returns claim information to be included in the VC based on the User ID (Subject). It can be configured to return dynamic data first by integrating `UserClaimsStore`.

```java
@Service
@RequiredArgsConstructor
public class MockUserDataProvider implements UserDataProvider {
    private final UserClaimsStore userClaimsStore;

    @Override
    public Map<String, Object> getUserClaims(String userId, String credentialType) {
        // 1. Check dynamic Claim store (high priority)
        Map<String, Object> dynamicClaims = userClaimsStore.getClaims(userId, credentialType);
        if (dynamicClaims != null && !dynamicClaims.isEmpty()) {
            return dynamicClaims;
        }

        // 2. Return default values (Fallback)
        return Map.of("given_name", "Gildong", "family_name", "Hong");
    }
}
```

### 6.2 KeyDataProvider
Returns key information to be used for Issuer signature.
```java
@Service
public class MockKeyDataProvider implements KeyDataProvider {
    @Override
    public IssuerKeyInfo getKeyInfo(String userId, String credentialType) {
        // KMS integration or Keystore lookup

        // Define signer when using wallet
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
        // ...
        return keyInfo; 
    }
}
```

---

## 7. Sample Page Application (Overriding)

The issuance screen (e.g., providing a QR code) can use the default page provided by the SDK as is, or can be customized and overridden as needed.

### 7.1 View Controller Implementation (`IssuanceGatewayController`)
Use the SDK's `IssuanceGatewayService` to generate QR code data and return the view.

```java
@Slf4j
@Controller
@RequiredArgsConstructor
public class IssuanceGatewayController {

    private final IssuanceGatewayService issuanceGatewayService;

    // 1. Enter issuance page (Return View)
    @GetMapping("/oid4vci/test")
    public String issue(Model model) {
        // Custom view name: "issue" (src/main/resources/templates/issue.html)
        // If SDK default view is desired, the file must not exist at that path or follow SDK settings
        return "issue"; 
    }

    // 2. QR data generation API
    @PostMapping("/qr-data/generate-qr")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> generateQrData(@RequestBody Map<String, String> data) {
        String userId = data.get("userId");
        String grantType = data.get("grantType");

        try {
            // Generate Credential Offer URI
            Map<String, Object> response = issuanceGatewayService.generateCredentialOfferUri(userId, grantType);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error generating QR data", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Internal Server Error", "message", e.getMessage()));
        }
    }
}
```

### 7.2 View Template (`issue.html`)
If you create an `issue.html` file in the `src/main/resources/templates/` path of the application server, this file will be rendered instead of the SDK's default page.

```html
<!DOCTYPE html>
<html>
<head>
    <title>Custom Issuance Page</title>
</head>
<body>
    <h1>Credential Issuance</h1>
    <!-- Call /qr-data/generate-qr via JavaScript to generate QR -->
</body>
</html>
