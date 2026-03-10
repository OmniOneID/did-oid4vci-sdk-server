# Issuer Example Server

Issuer Example Server 소스 코드 저장소에 오신 것을 환영합니다. 이 프로젝트는 OID4VCI (OpenID for Verifiable Credential Issuance) 프로토콜을 사용한 발급자(Issuer) 서버의 참조 구현체입니다.

## 프로젝트 구조

이 프로젝트는 다음과 같은 구성 요소로 이루어져 있습니다:

```
issuer-example-server
├── did-oid4vci-sdk-server           # OID4VCI SDK (핵심 로직)
├── did-oid4vc-authorization-sdk-server # 인가(Authorization) SDK
├── libs                             # 공통 라이브러리
├── metadata                         # 발급자 메타데이터 파일 (JSON)
├── src                              # 발급자 예제 애플리케이션 소스 코드
│   ├── main
│   │   ├── java                     # Java 소스 코드 (com.example.did.oid4vc.issuer)
│   │   └── resources                # 설정 파일 (application.yml, DB 스크립트 등)
├── build.gradle                     # 프로젝트 빌드 설정
├── build.sh.                        # 빌드스크립트
└── README.md
```

## 디렉토리 상세 설명

| 이름 | 설명 |
|------|-------------|
| `did-oid4vci-sdk-server` | 핵심 OID4VCI SDK 로직을 포함하는 서브 프로젝트 |
| `did-oid4vc-authorization-sdk-server` | 인가 서버 연동을 위한 서브 프로젝트 |
| `libs` | 서명에 사용되는 `did-wallet-sdk-server-2.0.0.jar` 포함 |
| `metadata` | 다양한 발급자 메타데이터 설정(local, dev 등) 디렉토리 |
| `src/main/resources` | 애플리케이션 프로퍼티 및 UI 템플릿 포함 |


## 빌드방법
해당 디렉토리에서 build.sh를 실행하면 jar 파일이 release 경로에 생성됩니다.
- build.sh did-oid4vci-sdk-server : OID4VCI SDK 빌드
- build.sh did-oid4vc-authorization-sdk-server : 인가서버 빌드
- build.sh all : 전체 모듈 빌드


## 라이브러리

### 1. Open DID 라이브러리
SDK 및 애플리케이션에서 사용하는 핵심 라이브러리입니다:
- `did-wallet-sdk-server-2.0.0.jar` (`libs/` 폴더)
- `did-crypto-sdk-server-2.0.0.jar` (`did-oid4vci-sdk-server/libs/` 폴더)
- `did-datamodel-sdk-server-2.0.0.jar` (`did-oid4vci-sdk-server/libs/` 폴더)
- `did-sdk-common-2.0.0.jar` (`did-oid4vci-sdk-server/libs/` 폴더)
- `did-oid4vc-formatter-sdk-server-3.0.0.jar` (`did-oid4vci-sdk-server/libs/` 폴더)
- `did-sd-jwt-vc-sdk-server-3.0.0.jar` (`did-oid4vci-sdk-server/libs/` 폴더)
- `did-mso-mdoc-sdk-server-3.0.0.jar` (`did-oid4vci-sdk-server/libs/` 폴더)
- `opendid-vc-sdk-1.0.0.jar` (`did-oid4vci-sdk-server/libs/` 폴더)

### 2. 외부 라이브러리
Gradle을 통해 관리되는 주요 종속성입니다:
- Spring Boot 3.2.4
- Spring Security & OAuth2 Authorization Server
- Spring Data JPA & PostgreSQL
- Liquibase (DB 스키마 관리)
- OpenFeign (HTTP 클라이언트)
- Google ZXing (QR 코드 생성)

## 관련 문서

통합 및 API 사용에 대한 자세한 내용은 다음을 참조하십시오:
- [OID4VCI SDK 통합 가이드](../../docs/api/OID4VCI_SDK-INTEGRATION_GUIDE_ko.md)
- [OID4VCI SDK 서버 API 참조](../../docs/api/OID4VCI_SDK-SERVER_API_ko.md)

## 라이선스
이 프로젝트는 Apache License 2.0에 따라 라이선스가 부여됩니다.
