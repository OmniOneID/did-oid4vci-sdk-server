# Issuer Example Server

Welcome to the Issuer Example Server source code repository. This project is a reference implementation of an Issuer server using the OID4VCI (OpenID for Verifiable Credential Issuance) protocol.

## Project Structure

This project consists of the following components:

```
issuer-example-server
├── did-oid4vci-sdk-server           # OID4VCI SDK (Core Logic)
├── did-oid4vc-authorization-sdk-server # Authorization SDK
├── libs                             # Shared libraries
├── metadata                         # Issuer Metadata files (JSON)
├── src                              # Issuer Example Application source code
│   ├── main
│   │   ├── java                     # Java source code (com.example.did.oid4vc.issuer)
│   │   └── resources                # Configuration files (application.yml, DB scripts)
├── build.gradle                     # Project build configuration
├── build.sh                         # build script
└── README.md
```

## Directory Details

| Name | Description |
|------|-------------|
| `did-oid4vci-sdk-server` | Subproject containing the core OID4VCI SDK logic |
| `did-oid4vc-authorization-sdk-server` | Subproject for Authorization Server integration |
| `libs` | Contains `did-wallet-sdk-server-2.0.0.jar` used for signing |
| `metadata` | Directory for various Issuer Metadata configurations (local, dev, etc.) |
| `src/main/resources` | Contains application properties and UI templates |

## Build Instructions

Execute build.sh in this directory to generate the jar files in the release directory.

The multi-project `settings.gradle` also references the formatter, mdoc, and SD-JWT source projects at `../did-oid4vc-formatter-sdk-server`, `../did-mso-mdoc-sdk-server`, and `../did-sd-jwt-vc-sdk-server`. Those sibling directories must exist before running the wrapper. For the status-enabled OID4VCI module, use a formatter build that provides `CredentialStatusInfo`; the separate formatter source in this SDK collection does not currently provide that API.

- build.sh did-oid4vci-sdk-server : Build the OID4VCI SDK
- build.sh did-oid4vc-authorization-sdk-server : Build the Authorization Server
- build.sh all : Build all modules

## Libraries

### 1. Open DID Libraries
These core libraries are used by the SDKs and the application:
- `did-wallet-sdk-server-2.0.0.jar` (in `libs/`)
- `did-crypto-sdk-server-2.0.0.jar` (in `did-oid4vci-sdk-server/libs/`)
- `did-datamodel-sdk-server-2.0.0.jar` (in `did-oid4vci-sdk-server/libs/`)
- `did-sdk-common-2.0.0.jar` (in `did-oid4vci-sdk-server/libs/`)
- `did-oid4vc-formatter-sdk-server-3.0.0.jar` (in `did-oid4vci-sdk-server/libs/`)
- `did-sd-jwt-vc-sdk-server-3.0.0.jar` (in `did-oid4vci-sdk-server/libs/`)
- `did-mso-mdoc-sdk-server-3.0.0.jar` (in `did-oid4vci-sdk-server/libs/`)
- `opendid-vc-sdk-server-1.0.0.jar` (in `did-oid4vci-sdk-server/libs/`)

### 2. Third-Party Libraries
Key dependencies managed via Gradle:
- Spring Boot 3.2.4
- Spring Security & OAuth2 Authorization Server
- Spring Data JPA & PostgreSQL
- Liquibase (DB Schema Management)
- OpenFeign (HTTP Client)
- Google ZXing (QR Code Generation)

## Documentation

For more detailed information on integration and API usage, refer to:
- [OID4VCI SDK Integration Guide](../../docs/api/OID4VCI_SDK-INTEGRATION_GUIDE.md)
- [OID4VCI SDK Server API Reference](../../docs/api/OID4VCI_SDK-SERVER_API.md)

## Status List SDK and Server Boundaries

The Status List implementation separates reusable protocol behavior from operational persistence:

| Layer | Responsibilities |
|---|---|
| `did-oid4vci-sdk-server` | Status models and validation, bit encoding, SD-JWT/mdoc status references, Status List JWT creation and signing format, credential status transition policy, and the public `GET /status-lists/{listId}` endpoint |
| Example server | JPA entities and repositories, pessimistic locking, index allocation and lifecycle transactions, audit history, Liquibase migrations, bootstrap, key rotation, expiration jobs, and administrative endpoints |

The SDK reads persistence-neutral snapshots through `StatusListSnapshotSource`. A deployment supplies
that port and the existing `KeyDataProvider`; this example supplies `JpaStatusListSnapshotSource` and
`MockKeyDataProvider`. `CredentialStatusLifecycle` is the issuance extension point for allocating and
committing status-enabled credentials. These ports can be replaced without changing the SDK token,
SD-JWT, mdoc, or public HTTP implementation.

The public Status List endpoint is enabled by default outside the `local` profile. Set
`issuer.status-list.endpoint-enabled=false` to disable it. Administrative credential and Status List
operations remain under `/admin/**` and require the `credential_admin` scope.

See the [OID4VCI SDK API reference](../../docs/api/OID4VCI_SDK-SERVER_API.md) for the Status List API and SPI.

## License
This project is licensed under the Apache License 2.0.
