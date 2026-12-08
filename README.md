# OID4VCI SDK Server

Welcome to the OID4VCI SDK Server Repository. <br>
This repository contains the source code, documentation, and related resources for the OID4VCI (OpenID for Verifiable Credential Issuance) SDK Server.

## Project Structure

This repository consists of several main components:

| Component | Item | Description |
|-----------|------|-------------|
| **OID4VCI SDK Server** | [did-oid4vci-sdk-server](source/issuer-example-server/did-oid4vci-sdk-server) | Core SDK library implementing the OID4VCI protocol |
| **Authorization SDK Server** | [did-oid4vc-authorization-sdk-server](source/issuer-example-server/did-oid4vc-authorization-sdk-server) | SDK library for Authorization Server functionality |
| **Issuer Example Server** | [issuer-example-server](source/issuer-example-server) | Example application server built using the SDKs |

> **Note**: `did-oid4vci-sdk-server` and `did-oid4vc-authorization-sdk-server` are the actual SDKs, and `issuer-example-server` is an example application that integrates these SDKs. For SDK integration methods, please refer to the example server implementation or the [OID4VCI SDK Integration Guide](docs/api/OID4VCI_SDK-INTEGRATION_GUIDE.md).

## Software Specifications
| Category | Details |
|----------|---------|
| OS | macOS / Linux / Windows 10 or later |
| Language | Java 21 or later |
| Framework | Spring Boot 3.2.4 |
| IDE | IntelliJ IDEA |
| Build System | Gradle wrapper 8.14.3 (included) |
| Compatibility | JDK 21 or later |
| Runtime services | Configure the database and other services used by the example server |

## Folder Structure
Overview of the main folders and documents in the project directory:

```
did-oid4vci-sdk-server
├── CHANGELOG.md
├── CLA.md
├── CODE_OF_CONDUCT.md
├── CONTRIBUTING.md
├── LICENSE
├── dependencies-license.md
├── MAINTAINERS.md
├── README.md
├── README_ko.md
├── RELEASE-PROCESS.md
├── SECURITY.md
├── docs
│   └── api
│       ├── OID4VCI_SDK-SERVER_API.md
│       ├── OID4VCI_SDK-SERVER_API_ko.md
│       ├── OID4VCI_SDK-INTEGRATION_GUIDE.md
│       ├── OID4VCI_SDK-INTEGRATION_GUIDE_ko.md
│       └── OID4VCISDKError.md
└── source
    ├── issuer-example-server
    │   ├── did-oid4vci-sdk-server
    │   ├── did-oid4vc-authorization-sdk-server
    │   ├── cert
    │   ├── metadata
    │   └── src
    └── release
```

<br/>

Description of each folder and file:

| Name | Description |
|------|-------------|
| CHANGELOG.md | Version-specific changes for the project |
| CLA.md | Contributor License Agreement |
| CODE_OF_CONDUCT.md | Contributor code of conduct |
| CONTRIBUTING.md | Contribution guidelines and procedures |
| LICENSE | License |
| dependencies-license.md | License information for project dependencies |
| MAINTAINERS.md | Project maintainer guidelines |
| RELEASE-PROCESS.md | Release procedures for new versions |
| SECURITY.md | Security policy and vulnerability reporting |
| docs | Documentation |
| ┖ api | API and integration guide documents |
| source | SDK and example server source code projects |
| ┖ issuer-example-server | Issuer example server source code |
| &nbsp;&nbsp;&nbsp;┖ did-oid4vci-sdk-server | OID4VCI SDK server source code |
| &nbsp;&nbsp;&nbsp;┖ did-oid4vc-authorization-sdk-server | Authorization SDK server source code |
| &nbsp;&nbsp;&nbsp;┖ cert | Sample certificates (root CA, intermediate, issuer, holder) used by the example server |
| &nbsp;&nbsp;&nbsp;┖ metadata | Sample Credential Issuer metadata files |
| &nbsp;&nbsp;&nbsp;┖ src | Example server application source code |
| ┖ release | Prebuilt OID4VCI SDK and Authorization SDK jar files |

<br/>

## Installation and Operation Guide

For detailed instructions on OID4VCI SDK server integration, please refer to the guide below:
- [OID4VCI SDK Integration Guide](docs/api/OID4VCI_SDK-INTEGRATION_GUIDE.md)

The example server is a Gradle multi-project build. Its `settings.gradle` includes the formatter, mdoc, and SD-JWT source projects as sibling directories of `source/issuer-example-server`. Check out those projects at the expected paths before building the example server. The SDK JARs in `source/release` are prebuilt artifacts; the example server build does not substitute them for missing sibling source projects.

## API Reference

- **OID4VCI SDK Server API**: Detailed reference for the OID4VCI SDK server API endpoints and usage.
    - [OID4VCI SDK Server API Reference](docs/api/OID4VCI_SDK-SERVER_API.md)

## Error Codes

- **OID4VCI SDK Errors**: Error codes and troubleshooting guide for the OID4VCI SDK.
    - [OID4VCI SDK Error Code Reference](docs/api/OID4VCISDKError.md)

## Change Log

The Change Log contains detailed records of version-specific changes and updates. You can find it here:
- [Change Log](./CHANGELOG.md)

## Contributing

For details on contribution procedures and code of conduct, please refer to [CONTRIBUTING.md](CONTRIBUTING.md) and [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md).

## License
[Apache 2.0](LICENSE)
