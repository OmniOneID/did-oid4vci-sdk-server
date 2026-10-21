# OID4VCI SDK Integration Guide

This document explains how to integrate `issuer-sdk` and `authorization-sdk` into an application server (Issuer Server) to build an OID4VC-based Verifiable Credential (VC) issuance system.

In addition, for the latest SDK version, it is recommended to validate the integration in the following order.

1. Add the SDK JARs and required dependencies to the project.
2. Include the SDK packages in the Spring Boot scan scope.
3. Configure the issuer, authorization, database, and wallet property files.
4. Prepare the Issuer metadata.
5. Implement the application server components and DB mode components.
6. Implement a `ProofKeyResolver` that resolves Holder DID proof keys (required for `dc+sd-jwt*` and `mso_mdoc*` formats, see 10).
7. Outside the `local` profile, provide the Token Status List beans and properties (see 9).
8. Set `issuer.sdk.config-source.type` and verify the issuance flow.
9. If needed, make c_nonce consumption atomic (see 11) and expose a credential revocation endpoint (see 12).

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

*   The formatter, SD-JWT, and mdoc JARs must be status-aware builds. The SDK passes the allocated status reference to the generator through `org.omnione.did.oid4vc.formatter.oid4vci.generator.dto.CredentialStatusInfo` and `VcGenerator.generate(claims, keyInfo, CredentialStatusInfo)`; builds without this API cannot be used with this SDK version.
*   The formatter JAR registers the format IDs `open-did-vc`, `dc+sd-jwt`, `dc+sd-jwt-did`, `mso_mdoc`, and `mso_mdoc-did` (see 1.2).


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
    // Actuator / Micrometer (Status List metrics, /actuator endpoints)
    implementation 'org.springframework.boot:spring-boot-starter-actuator'
    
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
      VerifiableIdSDDid:
        format: dc+sd-jwt-did
        identifiers:
          - NationalIDWithDID
      mDoc:
        format: mso_mdoc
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

The `format` value must exactly match one of the format IDs registered by the formatter JAR:

- `open-did-vc`: OpenDID VC
- `dc+sd-jwt`: SD-JWT VC signed with the issuer certificate chain (`x5c`)
- `dc+sd-jwt-did`: SD-JWT VC whose issuer key is identified by the issuer DID (`kid`)
- `mso_mdoc`: ISO mdoc signed with the issuer certificate chain
- `mso_mdoc-did`: ISO mdoc signed with the issuer DID key (requires a `CompactSigner`)

Any other value (for example the former `mso-mdoc` or `dc+sd-jwt-cert`) has no registered generator, and issuance fails with `SSDKOVC02001`.

`dc+sd-jwt*` and `mso_mdoc*` formats are status-enabled: they require a proof JWT whose `kid` is a Holder DID URL, resolved by a `ProofKeyResolver` bean (see 10), and they receive a Token Status List reference when a `CredentialStatusLifecycle` bean is registered (see 9).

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

*   A `pre-authorized_code` token request (`POST /oauth2/token`) may omit both `client_id` and the `Authorization` header. The Authorization SDK then authenticates it as the first of the `android`, `ios`, `android-openid`, and `ios-openid` clients that is registered with the `none` client authentication method and the pre-authorized code grant.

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

### 2.2 Optional Metadata Fields
The SDK reads the metadata file into `IssuerMetadataResponse` and serves it as is at `/.well-known/openid-credential-issuer` (fields without a value are omitted). Besides the required items above, the following optional items change SDK behavior. For the full field list of `IssuerMetadataResponse`, see [OID4VCI_SDK-SERVER_API.md 3.4](OID4VCI_SDK-SERVER_API.md#34-issuermetadataresponse).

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

**1. `credential_response_encryption` (JWE credential response)**

| Field | Description |
|-------|-------------|
| `encryption_required` | When `true`, every credential response is encrypted. When `false` or when the object is absent, the response is plain JSON even if the Wallet requests encryption |
| `alg_values_supported` | Accepted key management algorithms. The SDK supports `ECDH-ES` and `ECDH-ES+A256KW` |
| `enc_values_supported` | Accepted content encryption algorithms. The SDK supports `A256GCM` |

When encryption is required, the Wallet must send `credential_response_encryption` in the credential request.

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

- `jwk` is required and must be an EC public key. Its `kid`, if present, is copied into the JWE header.
- When `alg` is omitted, the SDK uses the `alg` of the JWK; otherwise it prefers `ECDH-ES+A256KW`, then `ECDH-ES`, among `alg_values_supported`. When `enc` is omitted, `A256GCM` is used.
- A missing or non-EC `jwk`, a value that is not listed in `alg_values_supported`/`enc_values_supported`, or an unsupported algorithm is rejected with `SSDKOVC02000`.
- `CredentialService.issueCredential` then returns a compact JWE `String` instead of a `CredentialResponse` object (see 4).
- The top-level keys used by older sample metadata files (`credential_response_encryption_alg_values_supported`, `credential_response_encryption_enc_values_supported`, `require_credential_response_encryption`) are not read by the SDK.

**2. `credential_revocation_endpoint`**

An OpenDID extension that tells the Wallet where to send a holder-initiated credential revocation request. The SDK only carries this field in `IssuerMetadataResponse` and publishes it with the rest of the metadata; it does not register a controller for it. The application server implements the endpoint (see 12).

**3. `credential_request_encryption`**

This object is only published as metadata. The SDK does not decrypt encrypted credential requests, so keep its `encryption_required` set to `false`.

---

## 3. Config Development

### 3.1 Security Filter Chain (`IssuerSecurityConfig`)
Configure access token validation logic through OAuth2 Resource Server settings.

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

*   `@Order(2)` places this chain between the Authorization SDK's authorization server chain (`@Order(1)`) and its default login chain (`@Order(3)`).
*   `/status-lists/**` is public. The management endpoints and the Actuator endpoints other than `/actuator/health` require an access token with the `credential_admin` scope (see 9.3).
*   When you expose a credential revocation endpoint, add its path to `securityMatcher` and allow it without an access token (see 12.2).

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

            registerEndpoint(metadata.getCredentialOfferEndpoint(), RequestMethod.GET, "getCredentialOffer", String.class, String.class);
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

## 4. Controller Development

Implement a controller that calls the SDK's `CredentialService` to handle the actual business logic. For dynamic mapping, remove method-level annotations such as `@PostMapping`, or write the controller in a way that is compatible with dynamic configuration.

```java
@RestController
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
        // CredentialResponse, DeferredIssuanceResponse, or a compact JWE String (see 2.2)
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

*  The `IssuanceGatewayController`, `MetadataController`, and `UserClaimsController` implemented in the sample are controllers configured for testing purposes. Adjust the implementation as needed for your actual environment.
*  When the metadata requires response encryption, `issueCredential` and `getDeferredCredential` return the compact JWE `String`. The example controller returns it as is; OID4VCI defines the media type `application/jwt` for an encrypted credential response, so set that content type if your Wallet checks it.
*  `OID4VCIException` thrown from a controller is converted by the SDK's `GlobalExceptionHandler` into `{timestamp, status, error, message, path}`, where `error` is the SDK error code and the HTTP status comes from the error code (400 by default; see `OID4VCISDKError.md`).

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
  <include file="./set.1/credential-status-list.xml" relativeToChangelogFile="true" />

</databaseChangeLog>
```

`set.1/credential-status-list.xml` creates the Token Status List tables (`t_oid4vc_status_list`, `t_oid4vc_credential_issuance`, `t_oid4vc_credential_status_history`, `t_oid4vc_status_list_bootstrap_lock`) used by the example server's status components (see 9).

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

**Note: If you want to build a test environment without DB configuration, you can run the server without DB integration by activating the `local` profile, without implementing separate DB logic in the application server.*

- The JPA stores are created only when `spring.datasource.url` is set (`@ConditionalOnProperty`). Without them, the SDK registers the in-memory stores (`InMemoryCredentialOfferStore`, `InMemorySessionStore`, `InMemoryCNonceStore`).
- The Token Status List services and endpoints are annotated with `@Profile("!local")`: the SDK's `StatusListController` and `DefaultStatusListTokenService`, and the example server's JPA status adapters (including `JpaCredentialStatusLifecycle`), `StatusListBootstrap`, `StatusListExpirationJob`, management controllers, and `JpaAuditingConfig`. With the `local` profile, `/status-lists/**` and `/admin/**` are not available and SD-JWT/mdoc credentials are issued without a status reference.
- The Holder DID `kid` requirement for `dc+sd-jwt*` and `mso_mdoc*` still applies in the `local` profile, so a `ProofKeyResolver` bean is still required for those formats (see 10).

```java
// IssuerApplication.java (no JPA annotations)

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


// JpaAuditingConfig.java (JPA auditing only outside the local profile)

@Configuration
@EnableJpaAuditing
@Profile("!local")
public class JpaAuditingConfig {
}


// application-local.yml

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
  ('VerifiableIdSDDid', 'dc+sd-jwt-did', 'NationalIDWithDID', true),
  ('mDoc', 'mso_mdoc', 'mDL', true),
  ('mDoc', 'mso_mdoc', 'mDocPID', true);
```

---

## 6. Provider Development

Implement providers that supply user information and cryptographic keys required for issuance. To issue `dc+sd-jwt*` and `mso_mdoc*` credentials, also implement a `ProofKeyResolver` that resolves the Holder DID key of the proof (see 10).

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
                byte[] signature = finalWalletManager.generateCompactSignatureFromHash(keyId, hash);
                // 65 bytes -> 64 bytes (r||s), required for ES256 (e.g. Status List Token)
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

*  `SignatureUtil` is `org.omnione.did.oid4vc.formatter.util.SignatureUtil` from the formatter JAR.
*  Outside the `local` profile, the SDK also calls `getKeyInfo("status-list", "StatusList")` to sign Status List Tokens. Return a `Secp256r1` key with a `CompactSigner` and an `issuerKid` for that call as well (see 9.1).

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

*  `generateCredentialOfferUri` also has an overload with a trailing `boolean txCodeRequired`. The five-argument version passes `true`; pass `false` to issue a pre-authorized offer without a transaction code.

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

For `dc+sd-jwt*` and `mso_mdoc*` credentials, the SDK allocates a Token Status
List entry before generation, embeds the status reference in the issuer-signed
credential, and publishes the signed Status List Token. The example server
persists credential lifecycle and Token Status List data with JPA. Include
`set.1/credential-status-list.xml` from the Liquibase master changelog (see 5.1).

### 9.1 Profiles and Required Beans

The status services and endpoints of the SDK (`StatusListController`,
`DefaultStatusListTokenService`) and all status components of the example server
are annotated with `@Profile("!local")`. With the `local` profile they are not
created, and SD-JWT and mdoc credentials are issued without a status reference
(see 5.2). `CompactStatusListJwtSigner` and `TokenStatusListEncoder` are plain
`@Component`s that are registered in every profile.

Outside the `local` profile, provide the following beans.

| Bean | Required | Description |
|------|:--------:|-------------|
| `StatusListSnapshotSource` | Y | Returns the descriptor and allocated statuses of a list by ID. `DefaultStatusListTokenService` depends on it and the SDK has no default implementation, so the application fails to start without it, even with `issuer.status-list.endpoint-enabled=false`. Example: `JpaStatusListSnapshotSource` |
| `KeyDataProvider` | Y | Must also answer `getKeyInfo("status-list", "StatusList")` for Status List Token signing (see below) |
| `CredentialStatusLifecycle` | N | Allocates a status entry and records `ISSUED`/`FAILED`. Without it, credentials are issued without a status reference. Example: `JpaCredentialStatusLifecycle` |
| `StatusListJwtSigner`, `StatusListEncoder` | N | The SDK provides `CompactStatusListJwtSigner` and `TokenStatusListEncoder` without a missing-bean condition, so mark a replacement bean `@Primary` |
| `Clock` | N | The SDK registers `Clock.systemUTC()` when no `Clock` bean exists |

`StatusListSnapshotSource` is a functional interface. It returns a
`StatusListSnapshot` made of a `StatusListDescriptor` (`id`, absolute `uri`,
`format`, `signingKeyId`, `bits`, `capacity`, `ttlSeconds`, `version`) and a map
of allocated index to status value.

```java
@FunctionalInterface
public interface StatusListSnapshotSource {
    Optional<StatusListSnapshot> findById(String listId);
}
```

**Status List signing key**

`CompactStatusListJwtSigner` calls `KeyDataProvider.getKeyInfo("status-list", "StatusList")`
and builds an ES256 JWT with the header `typ: statuslist+jwt`. The returned
`IssuerKeyInfo` must contain:

- `issuerKeyAlgorithm`: `Secp256r1` (any other value fails with `SSDKOVC04003`)
- `compactSigner`: called with the list's `signingKeyId` (for example `assert`) and the SHA-256 digest of the signing input; it must return a 64-byte `r||s` signature
- `issuerKid`: written as the JWT `kid` header

The `MockKeyDataProvider` in 6.2 returns such a key for every credential type.
If your provider branches on `credentialType`, add a case for `StatusList`.

**`CredentialStatusLifecycle`**

```java
public interface CredentialStatusLifecycle {

    Optional<CredentialStatusAllocation> allocate(String userId, String configId, String format)
            throws OID4VCIException;

    // Called by the SDK. subjectDid is the Holder DID proven by the proof 'kid'.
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

- The SDK calls the four-argument `allocate` for each credential. Its default implementation delegates to the three-argument method, so existing adapters keep working but discard the Holder DID.
- To support holder-initiated revocation, override the four-argument method and store `subjectDid` with the issuance record (see 12.2). The example server's `JpaCredentialStatusLifecycle` implements only the three-argument method, so it does not store the Holder DID.
- `CredentialStatusAllocation(issuanceId, uri, index)` requires a non-blank issuance ID, an absolute Status List URI, and `index >= 0`.
- After generation the SDK calls `markIssued` (for SD-JWT, only after checking that the issuer-signed `status` claim matches the allocation). When generation, the status claim check, or `markIssued` fails, it calls `markFailed`. A failed allocation must not be reused.

### 9.2 Configuration Properties

| Property | Default | Description |
|----------|---------|-------------|
| `issuer.status-list.endpoint-enabled` | `true` | Registers `GET /status-lists/{listId}` (SDK) |
| `issuer.status-list.bootstrap.enabled` | `true` | At startup, creates one Status List for each status-enabled format in the credential configurations that has no enabled list (example server) |
| `issuer.status-list.bootstrap.signing-key-id` | `assert` | `signingKeyId` of the created list, passed to the `CompactSigner` |
| `issuer.status-list.bootstrap.bits` | `2` | Bits per entry (`1`, `2`, `4`, or `8`). `SUSPENDED` (2) needs at least 2 bits |
| `issuer.status-list.bootstrap.capacity` | `100000` | Number of entries |
| `issuer.status-list.bootstrap.ttl-seconds` | `300` | Token `ttl`, `exp` offset, and `Cache-Control: max-age` |
| `issuer.status-list.deactivation-cron` | `0 0 * * * *` | Schedule of `StatusListExpirationJob`, which deactivates lists that no longer contain an unexpired issued credential (example server) |
| `management.endpoints.web.exposure.include` | - | The example server exposes `health,info,metrics` |

- The bootstrap requires `issuer.base-url`. The created list URI is `{issuer.base-url}/status-lists/{id}`.
- The Status List Token contains `sub` (list URI), `iat`, `exp` (`iat` + `ttl`), `ttl`, and `status_list` (`bits`, `lst`). Each generated token increments the Micrometer counter `oid4vc.status.token.generated` (tag `format`).

### 9.3 Endpoints and Security

The public protocol endpoint is:

```http
GET /status-lists/{listId}
Accept: application/statuslist+jwt
```

It can be disabled with:

```properties
issuer.status-list.endpoint-enabled=false
```

The example server provides the following management endpoints (not part of the SDK).

| Method and path | Request body | Description |
|-----------------|--------------|-------------|
| `GET /admin/credentials/{issuanceId}` | - | Gets one issuance (`CredentialIssuanceView`) |
| `GET /admin/credentials?userId=...` | - | Lists a user's issuances |
| `GET /admin/credentials/{issuanceId}/status-history` | - | Gets the status history (`CredentialStatusHistoryView`) |
| `PUT /admin/credentials/{issuanceId}/status` | `{"status", "reason"}` | Changes the credential status |
| `POST /admin/status-lists/rotate` | `{"format", "listUri", "signingKeyId", "bits", "capacity", "ttlSeconds"}` | Disables every enabled list of the format and creates a new one. Returns `{listId, listUri, signingKeyId}` |
| `POST /admin/status-lists/deactivate-expired` | - | Runs the expiration job immediately. Returns the deactivated list IDs |

Protect `/admin/credentials/**`, `/admin/status-lists/**`, and non-health
Actuator endpoints with the `credential_admin` scope (see 3.1). Enable scheduling when
using the expiration job:

```java
@EnableScheduling
@SpringBootApplication
public class IssuerApplication {
}
```

### 9.4 Issuance Behavior

- Status-enabled formats are those starting with `dc+sd-jwt` or `mso_mdoc`. `open-did-vc` never receives a status reference.
- These formats require a proof whose `kid` is resolved to a Holder DID by a `ProofKeyResolver` bean, whether or not a `CredentialStatusLifecycle` bean is registered (see 10).
- Allowed transitions (`CredentialStatusTransitionPolicy`): `VALID` -> `SUSPENDED` or `INVALID`, `SUSPENDED` -> `VALID` or `INVALID`. `INVALID` and `RESERVED` are terminal. Status values are encoded as `VALID`=0, `INVALID`=1, `SUSPENDED`=2, `RESERVED`=3.

The issuer automatically allocates and signs status references for
`dc+sd-jwt*` and `mso_mdoc*` formats. State-changing administration should use
the management endpoints rather than modifying list bits directly so that
transition rules and audit history remain consistent.

---

## 10. Holder DID Proof Key Resolution (`ProofKeyResolver`)

When a proof JWT identifies its key with `kid`, the SDK delegates key lookup to a
`ProofKeyResolver` bean (optional injection). Neither the SDK nor the example
server ships an implementation. Until the application server registers one,
`dc+sd-jwt*` and `mso_mdoc*` credentials cannot be issued. This includes every
SD-JWT and mdoc configuration of the example server: `dc+sd-jwt-did` and
`mso_mdoc-did` in `application-issuer-sdk.yml` (default `dev` profile), and
`dc+sd-jwt-did` and `mso_mdoc` in `application-issuer-sdk-eudi.yml` (imported by the
`local` profile). The latter also lists `dc+sd-jwt-cert`, which the formatter JAR
does not register (see 1.2).

```java
public interface ProofKeyResolver {

    ResolvedProofKey resolve(String keyId) throws OID4VCIException;

    record ResolvedProofKey(String subjectDid, Map<String, Object> publicJwk) {
    }
}
```

- `keyId`: the `kid` header of the proof JWT (for example `did:omn:holder?versionId=1#pin`)
- `subjectDid`: the Holder DID that controls the key (the DID URL without query and fragment)
- `publicJwk`: the public key as a JWK map. The SDK verifies the proof signature with it (EC or RSA) and passes it to the generator as the holder binding key.
- `CredentialService` receives the bean through optional setter injection (`@Autowired(required = false)`). Register exactly one `ProofKeyResolver` bean.
- Return only keys that the DID authorizes (for example, keys referenced from `authentication`). When the key cannot be resolved, throw `OID4VCIException` (for example `ERR_CODE_PROOF_INVALID`); it is propagated to the Wallet.
- For the SPI reference, see [OID4VCI_SDK-SERVER_API.md 2.7](OID4VCI_SDK-SERVER_API.md#27-proofkeyresolver).

### 10.1 Proof Rules

`CredentialService.issueCredential` applies the following rules to `proofs.jwt`.

| Rule | Error |
|------|-------|
| Each proof JWT header contains exactly one of `kid`, `jwk`, or `x5c` | `SSDKOVC03000` |
| A `kid` proof requires a `ProofKeyResolver` bean | `SSDKOVC03000` |
| A `kid` or `jwk` proof is verified with the resolved or embedded EC/RSA key; an `x5c` proof is verified against the certificate chain and `issuer.root-ca-file-name` | `SSDKOVC04001`, `SSDKOVC04003`, `SSDKOVC03000` |
| When several proofs are sent, every `kid` must resolve to the same Holder DID | `SSDKOVC03000` |
| `dc+sd-jwt*` and `mso_mdoc*` require a `kid` proof that resolves to a Holder DID. Requests with only `jwk`/`x5c` proofs or without proofs are rejected | `SSDKOVC03000` |
| The `nonce` claim is optional. When present, it must be a c_nonce that exists in `CNonceStore` and is unexpired and unused; it is consumed once, after all proofs and the Holder DID are validated (see 11). A proof without `nonce` passes, and no c_nonce is consumed | `SSDKOVC03003` |

`di_vp` and `attestation` proofs are accepted as proof types but are not
signature-verified yet, and they do not provide a Holder DID.

The Holder DID rule depends only on the format. It also applies when no
`CredentialStatusLifecycle` bean is registered and with the `local` profile.
Without a `ProofKeyResolver` bean, SD-JWT and mdoc issuance therefore always fails
with `SSDKOVC03000`, and only `open-did-vc` can be issued.

### 10.2 Implementation Example

The following example resolves the Holder DID Document and returns the P-256
(Secp256r1) key referenced from `authentication`. `DidDocumentService` stands for
the application component that looks up DID Documents (for example through the TAS
or the ledger).

```java
@Service
@RequiredArgsConstructor
public class DidProofKeyResolver implements ProofKeyResolver {

    private final DidDocumentService didDocumentService;

    @Override
    public ResolvedProofKey resolve(String keyId) throws OID4VCIException {
        // 1. The kid must be a DID URL with a key fragment
        String holderDid = baseDid(keyId);
        String keyFragment = fragment(keyId);
        if (holderDid == null || !holderDid.startsWith("did:") || keyFragment == null) {
            throw invalidProof("The proof 'kid' must be a DID URL with a key fragment.");
        }

        // 2. Resolve the Holder DID Document
        DidDocument didDocument = didDocumentService.findDidDoc(holderDid);
        if (didDocument == null || !holderDid.equals(baseDid(didDocument.getId()))) {
            throw invalidProof("The resolved DID Document does not match the proof 'kid'.");
        }

        // 3. The key must be registered under 'authentication'
        List<String> authentication = didDocument.getAuthentication();
        if (authentication == null
                || authentication.stream().noneMatch(ref -> keyFragment.equals(fragment(ref)))) {
            throw invalidProof("The proof key is not registered for DID authentication.");
        }
        VerificationMethod method = didDocument.getVerificationMethod().stream()
                .filter(candidate -> keyFragment.equals(fragment(candidate.getId())))
                .findFirst()
                .orElseThrow(() -> invalidProof("The verification method is not found."));

        // 4. Convert the P-256 publicKeyMultibase into a public JWK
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

    // DID URL without '?query' and '#fragment'
    private String baseDid(String didUrl) { ... }

    // Value after the last '#'; a bare reference such as "pin" is returned as is
    private String fragment(String value) { ... }

    private OID4VCIException invalidProof(String reason) {
        return new OID4VCIException(OID4VCIErrorCode.ERR_CODE_PROOF_INVALID, reason);
    }
}
```

*  `MultiBaseUtils` (`org.omnione.did.crypto.util`), `KeyUtil` (`org.omnione.did.oid4vc.formatter.util`), and `DidDocument`/`VerificationMethod` (`org.omnione.did.data.model.did`) come from the SDK libraries; `ECKey` and `Curve` come from Nimbus JOSE.

---

## 11. Single-use c_nonce (`CNonceStore.consume`)

A c_nonce issued by the nonce endpoint is single-use. When a proof carries a
`nonce` claim (see 10.1), `CredentialService` consumes the verified c_nonce once
with `CNonceStore.consume` after all proofs and the Holder DID are validated;
when it returns `false` (already used or expired),
the request fails with `SSDKOVC03003`. A credential revocation endpoint (see 12)
must consume the `nonce` of the revocation token through the same store, so a
c_nonce can be used only once across credential proofs and revocation requests.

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

The default `consume` is `contains` followed by `remove`, which is not atomic:
two concurrent requests that carry the same c_nonce can both pass `contains`
before either one removes it. `InMemoryCNonceStore` (registered when no
`CNonceStore` bean exists) and the example server's `JpaCNonceStore` both keep
this default. When several instances run, or the Wallet can send concurrent
requests, override `consume` so that checking and consuming happen atomically,
for example with a row lock, or with a conditional update such as
`update t_oid4vc_cnonce set consumed_at = now() where cnonce = ? and consumed_at is null and expires_at > now()`
that succeeds only when exactly one row is updated (see also
[OID4VCI_SDK-SERVER_API.md 2.5](OID4VCI_SDK-SERVER_API.md#25-store-interfaces)).

### 11.1 JPA Implementation Example

**1. Add a `consumed_at` column**

```xml
<changeSet id="add-oid4vc-cnonce-consumed-at" author="oid4vc-team">
    <addColumn tableName="t_oid4vc_cnonce">
        <column name="consumed_at" type="TIMESTAMP"/>
    </addColumn>
</changeSet>
```

Add the matching `consumedAt` field (`@Column(name = "consumed_at")`) to `Oid4vcCnonceEntity`.

**2. Repository with a locking query**

```java
@Repository
public interface Oid4vcCnonceRepository extends JpaRepository<Oid4vcCnonceEntity, Long> {
    Optional<Oid4vcCnonceEntity> findByCnonce(String cnonce);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from Oid4vcCnonceEntity n where n.cnonce = :cnonce")
    Optional<Oid4vcCnonceEntity> findByCnonceForUpdate(@Param("cnonce") String cnonce);
}
```

**3. `CNonceStore` with an atomic `consume`**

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
        // The row lock serializes concurrent requests that use the same c_nonce.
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

- `contains` also excludes consumed and expired values, so the SDK rejects them while checking the proofs.
- `remove` delegates to `consume`, so a used c_nonce is marked with `consumed_at` instead of being deleted. Delete old rows with a separate cleanup job if needed.
- When the caller already runs in a transaction (for example the revocation service in 12.2), `consume` joins it, and the consumption is rolled back together with a failed status change.

---

## 12. Credential Revocation Endpoint

The SDK provides building blocks for holder-initiated credential revocation (an
OpenDID extension) but does not register an endpoint. The application server
exposes the endpoint, checks the c_nonce and the holder, and changes the
credential status to `INVALID`.

| Provided by the SDK | Description |
|---------------------|-------------|
| `CredentialRevocationTokenVerifier` | Bean that parses and verifies `revocation_token` and returns `VerifiedCredentialRevocation` |
| `CredentialRevocationKeyResolver` | Functional interface that resolves the Holder public key: `PublicKey resolve(String holderDid, String keyId)` |
| `CredentialRevocationRequest`, `CredentialRevocationResponse` | Request and response DTOs (`org.omnione.did.oid4vc.oid4vci.dto.revocation`) |
| `credential_revocation_endpoint` | Issuer Metadata field (see 2.2) |
| `SSDKOVC08000` - `SSDKOVC08003` | Error codes (HTTP 400, see `OID4VCISDKError.md`) |

The application server implements the endpoint registration and security, Holder
key resolution, the issuance lookup by status reference, the Holder DID check,
c_nonce consumption, and the status change.

### 12.1 Revocation Token

`CredentialRevocationTokenVerifier.verify(token, keyResolver)` checks the following.

| Item | Rule |
|------|------|
| Format | Compact JWS. A blank or malformed value fails with `SSDKOVC08000` |
| Header `alg` | `ES256`. The resolved key must be a P-256 EC public key, otherwise `SSDKOVC08003` |
| Header `typ` | `opendid-credential-revocation+jwt` |
| Header `kid` | DID URL (`did:...` followed by `?query` or `#fragment`) whose DID equals `iss` |
| `iss` | Holder DID |
| `iat`, `exp` | Required. `exp` is later than `iat` and at most 5 minutes after it. 60 seconds of clock skew are allowed; an expired token fails with `SSDKOVC08002` |
| `nonce` | Required. A c_nonce issued by the nonce endpoint |
| `credential_status.status_list.uri`, `credential_status.status_list.idx` | Required. `idx` is a non-negative integer |
| `aud` | Not checked |

Other header and claim failures return `SSDKOVC08001`, and an invalid signature
returns `SSDKOVC04001`. Exceptions thrown by the key resolver are propagated
unchanged (the example in 12.2 wraps them in `SSDKOVC08003`). The verifier does not
check whether the nonce is unused or whether the signer holds the credential; the
caller must check both. `VerifiedCredentialRevocation` contains `holderDid`,
`keyId`, `nonce`, `statusListUri`, `statusListIndex`, `issuedAt`, and `expiresAt`.
For the API reference, see
[OID4VCI_SDK-SERVER_API.md 1.4](OID4VCI_SDK-SERVER_API.md#14-credential-revocation).

### 12.2 Implementation Example

**1. Store the Holder DID at issuance**

Add a column such as `subject_did` to the issuance table and fill it in the
four-argument `allocate` of your `CredentialStatusLifecycle` (see 9.1). The example
server's `JpaCredentialStatusLifecycle` implements only the three-argument method,
so add an override like the following.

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

**2. Revocation service**

```java
@Service
@RequiredArgsConstructor
public class CredentialRevocationService {

    private final CredentialRevocationTokenVerifier tokenVerifier;      // SDK
    private final ProofKeyResolver proofKeyResolver;                    // see 10.2
    private final CNonceStore cNonceStore;                              // see 11
    private final Oid4vcCredentialIssuanceRepository issuanceRepository;
    private final CredentialManagementService credentialManagementService;

    @Transactional(rollbackFor = Exception.class)
    public CredentialRevocationResponse revoke(CredentialRevocationRequest request)
            throws OID4VCIException {
        // 1. Verify the revocation token with the Holder's authentication key
        VerifiedCredentialRevocation verified = tokenVerifier.verify(
                request == null ? null : request.getRevocationToken(), this::resolveHolderKey);

        // 2. Find the issued credential by status_list.uri + idx (row lock)
        Oid4vcCredentialIssuanceEntity issuance = issuanceRepository
                .findByStatusReferenceForUpdate(verified.statusListUri(), verified.statusListIndex())
                .filter(found -> found.getIssuanceState() == IssuanceState.ISSUED)
                .orElseThrow(() -> new OID4VCIException(
                        OID4VCIErrorCode.ERR_CODE_STATUS_LIST_CREDENTIAL_NOT_FOUND));

        // 3. Only the Holder DID proven at issuance may revoke the credential
        if (!verified.holderDid().equals(issuance.getSubjectDid())) {
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_REVOCATION_INVALID_TOKEN,
                    "iss does not match the credential holder");
        }

        // 4. Consume the c_nonce once (replay protection)
        if (!cNonceStore.consume(verified.nonce())) {
            throw new OID4VCIException(OID4VCIErrorCode.ERR_CODE_PROOF_INVALID_NONCE);
        }

        // 5. Change the status to INVALID (transition rules, list version, history).
        //    A credential that is already INVALID is reported as revoked.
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

    // CredentialRevocationKeyResolver: reuse the DID key resolution of 10.2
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

- `findByStatusReferenceForUpdate` is an application repository method: a `PESSIMISTIC_WRITE` query on `statusList.listUri` and `statusListIndex`.
- `CredentialManagementService.changeStatus` is the example server's status service. It applies `CredentialStatusTransitionPolicy`, increments the Status List version, and records the status history. `CredentialStatusLifecycle` has no status change method.
- Token verification, the issuance lookup, the Holder DID check, c_nonce consumption, and the status change run in one transaction. If the status change fails, the c_nonce consumption is rolled back as well, and the Wallet retries with a new c_nonce.

**3. Controller, endpoint registration, and security**

```java
// CredentialIssuanceController
public CredentialRevocationResponse revokeCredential(@RequestBody CredentialRevocationRequest request)
        throws OID4VCIException {
    return credentialRevocationService.revoke(request);
}

// IssuerEndpointConfig.registerIssuerEndpoints()
registerEndpoint(metadata.getCredentialRevocationEndpoint(), RequestMethod.POST,
        "revokeCredential", CredentialRevocationRequest.class);

// IssuerSecurityConfig: no access token; revocation_token authenticates the Holder
.securityMatcher(..., "/credential-lifecycle/**")   // handled by anyRequest().permitAll()
```

**4. Publish the endpoint in the Issuer Metadata**

```json
{
  "credential_revocation_endpoint": "http://10.48.17.124:8082/credential-lifecycle/revoke"
}
```

The Wallet uses the full URL from the metadata. Any path works as long as the
metadata value and the registered mapping match; the path above follows the
did-issuer-server reference implementation, which registers the fixed path
`/credential-lifecycle/revoke` and sets `credential_revocation_endpoint` to
`{credential_issuer}/credential-lifecycle/revoke` when it serves the metadata.

### 12.3 Request and Response Example

**Request**

```http
POST /credential-lifecycle/revoke
Content-Type: application/json;charset=utf-8

{
    "revocation_token": "eyJhbGciOiJFUzI1NiIsInR5cCI6Im9wZW5kaWQtY3JlZGVudGlhbC1yZXZvY2F0aW9uK2p3dCIsImtpZCI6ImRpZDpvbW46aG9sZGVyP3ZlcnNpb25JZD0xI3BpbiJ9.payload.signature"
}
```

```json
// revocation_token header and payload (decoded)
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

**Response**

```json
{
    "credential_status": {
        "status_list": { "uri": "http://10.48.17.124:8082/status-lists/1", "idx": 42 },
        "status": "INVALID"
    },
    "revoked_at": "2026-10-21T01:15:01.123456Z"
}
```

An `OID4VCIException` from the service is returned through the SDK's
`GlobalExceptionHandler` with the HTTP status of its error code (for example
`SSDKOVC08001` -> 400, `SSDKOVC07002` -> 404).
