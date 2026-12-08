# Changelog

## Unreleased (after v3.0.0)

Changes below were added after the initial v3.0.0 release entry dated 2026-01-30. They are not part of that published baseline and have no release date yet.

### 🚀 New Features
- Token Status List support
    - Status references in issued SD-JWT VCs (`status.status_list`) and mdoc MSOs for status-enabled formats (`dc+sd-jwt*`, `mso_mdoc*`), allocated through the `CredentialStatusLifecycle` SPI
    - Public Status List Token endpoint `GET /status-lists/{listId}` (`application/statuslist+jwt`), which can be turned off with `issuer.status-list.endpoint-enabled=false`
    - Status List SPIs and models: `StatusListSnapshotSource`, `StatusListJwtSigner` (default `CompactStatusListJwtSigner`, ES256), `StatusListEncoder` (`TokenStatusListEncoder`), `StatusListTokenService`, `CredentialStatus` (`VALID`, `INVALID`, `SUSPENDED`, `RESERVED`), `CredentialStatusTransitionPolicy`
    - Example server: JPA status lifecycle and Status List persistence (Liquibase `set.1/credential-status-list.xml`), admin APIs under `/admin/credentials` and `/admin/status-lists` (requires the `credential_admin` scope), Status List bootstrap at startup (`issuer.status-list.bootstrap.*`) and a scheduled job that deactivates expired lists (`issuer.status-list.deactivation-cron`)
    - Status List components are disabled in the `local` profile
- DID-based credential formats `dc+sd-jwt-did` and `mso_mdoc-did`
- mDoc (`mso_mdoc`) issuance based on ISO/IEC 18013-5 and ISO/IEC 23220-3 (#3)
- EUDI Wallet interoperability and Formatter SDK unification (#2)
    - Credential generators are provided by the Formatter SDK (`did-oid4vc-formatter-sdk-server`)
    - User ID-based dynamic claims for credential offers (`UserClaimsStore`; claims editor in the example server)
- JWE credential response encryption (`ECDH-ES` / `ECDH-ES+A256KW` with `A256GCM`) when the issuer metadata sets `credential_response_encryption.encryption_required=true`
- Optional transaction code for pre-authorized code offers (`txCodeRequired`)
- Holder DID proof key resolution: JWT proofs that use `kid` are resolved through a `ProofKeyResolver` bean
- Credential revocation building blocks for holder-initiated revocation (the SDK does not expose a revocation endpoint)
    - `CredentialRevocationTokenVerifier` with the `CredentialRevocationKeyResolver` SPI
    - `CredentialRevocationRequest` / `CredentialRevocationResponse` DTOs
    - `credential_revocation_endpoint` field in the Credential Issuer metadata

### Added
- Error codes for Status List (`SSDKOVC07000`–`SSDKOVC07005`) and Credential Revocation (`SSDKOVC08000`–`SSDKOVC08003`)
- `CNonceStore.consume(String)` default method for single-use c_nonce handling
- `CredentialStatusLifecycle.allocate(userId, subjectDid, configId, format)` default method that passes the holder DID proven at issuance
- Credential configuration sources: `CredentialConfigurationSource` SPI with YAML, DB, and composite sources (`issuer.sdk.config-source.type`, `issuer.sdk.config-source.priority`) (#4)
- `/.well-known/jwt-vc-issuer` endpoint (#4)
- Android and iOS OpenID wallet clients in the Authorization SDK (`clients.android-openid`, `clients.ios-openid`) (#4)
- `build.sh` and prebuilt SDK jars in `source/release` (#3)
- Token Status List integration and management API documentation

### Breaking Changes
- Credential format ID `mso-mdoc` is renamed to `mso_mdoc`; the DID-based variant is `mso_mdoc-did`. Update credential configurations (YAML/DB) and issuer metadata.
- Error code prefix changed from `SSOID4VCI` to `SSDKOVC` (#3)
- `GlobalExceptionHandler` now returns the HTTP status defined by each error code (`getHttpStatus()`, default 400) instead of always returning 400. `SSDKOVC07000` and `SSDKOVC07002` return 404; `SSDKOVC07001` and `SSDKOVC07005` return 409.
- JWT proof rules in `CredentialService.issueCredential`
    - Each proof JWT header must contain exactly one of `kid`, `jwk`, or `x5c`
    - A `kid` proof requires a `ProofKeyResolver` bean; the SDK and the example server do not provide one
    - All proofs in one request must resolve to the same holder DID
    - Status-enabled formats (`dc+sd-jwt*`, `mso_mdoc*`) require a proof whose DID `kid` is resolved through `ProofKeyResolver`, even when no `CredentialStatusLifecycle` bean is registered
- `KeyDataProvider.getKeyInfo` returns `IssuerKeyInfo`, and `ProtocolIssuer.issueCredential` takes `IssuerKeyInfo` instead of a key map; the legacy `issuer` package (`CredentialIssuer`, `JwtVcIssuer`, `LdpVcIssuer`, `MdocIssuer`, `VcIssuer`) is removed (#2, #3)
- `IssuerMetadataResponse` follows the OID4VCI 1.0 metadata fields: `authorization_servers`, `credential_request_encryption`, `credential_response_encryption`, `display`, `grants_supported`, `batch_credential_issuance`; `authorization_server`, `token_endpoint`, `credential_response_encryption_alg_values_supported`, `credential_response_encryption_enc_values_supported`, `require_credential_response_encryption`, and `credential_identifiers_supported` are removed (#4)
- Credential offer URIs include the credential configuration ID (`{credential_offer_endpoint}/{request_id}/{configuration_id}`), and the credential offer methods take a `configurationId` argument
- `CredentialService.getDeferredCredential` returns `Object` (a `CredentialResponse` or a compact JWE string) instead of `CredentialResponse`

### Changed
- `AuthorizationFeign.sendPreAuthorize` sends the `txCodeRequired` request parameter. The Authorization SDK must support this parameter for `txCodeRequired=false` to take effect; when no transaction code is generated, the credential offer omits `tx_code`.
- The c_nonce is consumed once, after all proofs and the holder DID check have passed. A reused c_nonce returns `SSDKOVC03003`.
- Transaction codes are 6 digits (previously 4) (#4)
- Status-aware Formatter, SD-JWT VC, and mso_mdoc SDK jars are bundled in `did-oid4vci-sdk-server/libs`. The SDK build uses the `did-oid4vc-formatter-sdk-server` source project when it is checked out next to `issuer-example-server`, and the bundled jar otherwise.
- Example server: the default profile is `dev`; the default credential configurations use `dc+sd-jwt-did` and `mso_mdoc-did`; Actuator exposes `health`, `info`, and `metrics`

### Fixed
- JWT proofs that use `jwk` (or a `kid` resolved through `ProofKeyResolver`) are now signature-verified (EC and RSA keys)
- Authorization SDK: pre-authorized code token requests from public (`none`) clients are accepted without `client_id`
- Missing fields in the Issuer Metadata DTO and missing bean registration when a database is connected (#4)
- Static analysis findings (#2)


## v3.0.0 (2026-01-30)

### Added
- Initial release of OID4VCI SDK Server
- Core SDK library implementing the OpenID for Verifiable Credential Issuance (OID4VCI) protocol
- Authorization SDK library for Authorization Server integration
- Issuer Example Server for demonstration
- OID4VCI SDK Integration Guide and API Reference
- Error code reference for OID4VCI SDK and VC Issuer components
