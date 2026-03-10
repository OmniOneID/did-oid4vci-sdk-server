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
- `opendid-vc-sdk-1.0.0.jar` (in `did-oid4vci-sdk-server/libs/`)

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

## License
This project is licensed under the Apache License 2.0.
