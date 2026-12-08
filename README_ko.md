# OID4VCI SDK Server

OID4VCI SDK Server 저장소에 오신 것을 환영합니다. <br>
이 저장소는 OID4VCI (OpenID for Verifiable Credential Issuance) SDK 서버를 위한 소스 코드, 문서 및 관련 리소스를 포함하고 있습니다.

## 프로젝트 구성

이 저장소는 다음과 같은 주요 구성 요소로 이루어져 있습니다:

| 구성 요소 | 항목 | 설명 |
|-----------|------|-------------|
| **OID4VCI SDK Server** | [did-oid4vci-sdk-server](source/issuer-example-server/did-oid4vci-sdk-server) | OID4VCI 프로토콜을 구현하는 핵심 SDK 라이브러리 |
| **Authorization SDK Server** | [did-oid4vc-authorization-sdk-server](source/issuer-example-server/did-oid4vc-authorization-sdk-server) | 인가 서버 기능을 위한 SDK 라이브러리 |
| **Issuer Example Server** | [issuer-example-server](source/issuer-example-server) | SDK를 사용하여 구축된 예제 애플리케이션 서버 |

> **참고**: `did-oid4vci-sdk-server` 및 `did-oid4vc-authorization-sdk-server`가 실제 SDK이며, `issuer-example-server`는 이 SDK들을 통합한 예제 애플리케이션입니다. SDK 통합 방법은 예제 서버 구현 또는 [OID4VCI SDK 통합 가이드](docs/api/OID4VCI_SDK-INTEGRATION_GUIDE_ko.md)를 참조하십시오.

## S/W 사양
| 구분              | 내용                                 |
|-------------------|--------------------------------------|
| OS                | macOS / Linux / Windows 10 이상       |
| Language          | Java 21 이상                          |
| Framework         | Spring Boot 3.2.4                     |
| IDE               | IntelliJ IDEA                         |
| Build System      | 포함된 Gradle wrapper 8.14.3          |
| Compatibility     | JDK 21 이상                            |
| 실행 서비스       | 예제 서버에서 사용하는 데이터베이스 및 기타 서비스 설정 |

## 폴더 구조
프로젝트 디렉터리 내 주요 폴더와 문서에 대한 개요:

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

각 폴더와 파일에 대한 설명은 다음과 같습니다:

| 이름 | 설명 |
|------|-------------|
| CHANGELOG.md | 프로젝트의 버전별 변경 사항 |
| CLA.md | 기여자 라이선스 동의서 |
| CODE_OF_CONDUCT.md | 기여자 행동 강령 |
| CONTRIBUTING.md | 기여 가이드라인 및 절차 |
| LICENSE | 라이선스 |
| dependencies-license.md | 프로젝트 의존성 라이선스 정보 |
| MAINTAINERS.md | 프로젝트 유지관리자 가이드라인 |
| RELEASE-PROCESS.md | 새 버전 출시 절차 |
| SECURITY.md | 보안 정책 및 취약점 보고 |
| docs | 문서 |
| ┖ api | API 및 통합 가이드 문서 |
| source | SDK 및 예제 서버 소스 코드 프로젝트 |
| ┖ issuer-example-server | Issuer 예제 서버 소스 코드 |
| &nbsp;&nbsp;&nbsp;┖ did-oid4vci-sdk-server | OID4VCI SDK 서버 소스 코드 |
| &nbsp;&nbsp;&nbsp;┖ did-oid4vc-authorization-sdk-server | Authorization SDK 서버 소스 코드 |
| &nbsp;&nbsp;&nbsp;┖ cert | 예제 서버에서 사용하는 샘플 인증서 (Root CA, 중간 CA, Issuer, Holder) |
| &nbsp;&nbsp;&nbsp;┖ metadata | 샘플 Credential Issuer 메타데이터 파일 |
| &nbsp;&nbsp;&nbsp;┖ src | 예제 서버 애플리케이션 소스 코드 |
| ┖ release | 사전 빌드된 OID4VCI SDK 및 Authorization SDK jar 파일 |

<br/>

## 설치 및 운영 가이드

OID4VCI SDK 서버 통합에 대한 자세한 내용은 아래 가이드를 참조하십시오:
- [OID4VCI SDK 통합 가이드](docs/api/OID4VCI_SDK-INTEGRATION_GUIDE_ko.md)

예제 서버는 Gradle 멀티 프로젝트 빌드입니다. `settings.gradle`은 formatter, mdoc, SD-JWT 소스 프로젝트를 `source/issuer-example-server`의 형제 디렉터리로 포함합니다. 예제 서버를 빌드하기 전에 이 프로젝트들을 해당 경로에 배치해야 합니다. `source/release`의 SDK JAR는 사전 빌드된 산출물이며, 누락된 형제 소스 프로젝트를 예제 서버 빌드에서 자동으로 대체하지 않습니다.

## API 참고 문서

- **OID4VCI SDK Server API**: OID4VCI SDK 서버 API 엔드포인트 및 사용법에 대한 자세한 참조.
    - [OID4VCI SDK Server API Reference](docs/api/OID4VCI_SDK-SERVER_API_ko.md)

## 오류 코드

- **OID4VCI SDK Errors**: OID4VCI SDK의 에러 코드 및 문제 해결 가이드.
    - [OID4VCI SDK Error Code Reference](docs/api/OID4VCISDKError.md)

## Change Log

Change Log에는 버전별 변경 사항과 업데이트가 자세히 기록되어 있습니다. 다음에서 확인할 수 있습니다:
- [Change Log](./CHANGELOG.md)

## 기여

기여 절차와 행동 강령에 대한 자세한 내용은 [CONTRIBUTING.md](CONTRIBUTING.md)와 [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md)를 참조해 주십시오.

## 라이선스
[Apache 2.0](LICENSE)
