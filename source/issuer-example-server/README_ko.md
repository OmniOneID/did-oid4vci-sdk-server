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
멀티 프로젝트 `settings.gradle`은 formatter, mdoc, SD-JWT 소스 프로젝트를 각각 `../did-oid4vc-formatter-sdk-server`, `../did-mso-mdoc-sdk-server`, `../did-sd-jwt-vc-sdk-server`에서 참조합니다. wrapper 실행 전에 해당 형제 디렉터리가 있어야 합니다. 상태 지원 OID4VCI 모듈에는 `CredentialStatusInfo`를 제공하는 formatter 빌드가 필요하며, 이 SDK 모음의 별도 formatter 소스에는 현재 해당 API가 없습니다.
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
- `opendid-vc-sdk-server-1.0.0.jar` (`did-oid4vci-sdk-server/libs/` 폴더)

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

## Status List SDK와 Server 책임 경계

Status List 구현은 재사용 가능한 프로토콜 동작과 운영 저장 책임을 다음과 같이 분리합니다.

| 계층 | 책임 |
|---|---|
| `did-oid4vci-sdk-server` | Status 모델과 검증, bit 인코딩, SD-JWT/mdoc 상태 참조, Status List JWT 생성 및 서명 형식, Credential 상태 전이 정책, 공개 `GET /status-lists/{listId}` endpoint |
| Example server | JPA Entity와 Repository, 비관적 잠금, 인덱스 할당 및 lifecycle transaction, 감사 이력, Liquibase migration, bootstrap, 키 rotation, 만료 작업, 관리 endpoint |

SDK는 저장소와 무관한 `StatusListSnapshotSource` Port로 상태 snapshot을 읽습니다. 운영 환경은
이 Port와 기존 `KeyDataProvider`를 제공하며, Example server는 `JpaStatusListSnapshotSource`와
`MockKeyDataProvider`를 제공합니다. `CredentialStatusLifecycle`은 상태 기능이 있는 Credential의
인덱스 할당과 발급 결과 반영을 위한 확장 지점입니다. 이 Port 구현은 SDK의 token, SD-JWT,
mdoc 또는 공개 HTTP 구현을 변경하지 않고 교체할 수 있습니다.

공개 Status List endpoint는 `local` 이외 profile에서 기본 활성화됩니다.
`issuer.status-list.endpoint-enabled=false`로 비활성화할 수 있습니다. Credential 및 Status List
관리 기능은 `/admin/**`에 유지되며 `credential_admin` scope가 필요합니다.

Status List API와 SPI는 [OID4VCI SDK API 문서](../../docs/api/OID4VCI_SDK-SERVER_API_ko.md)를 참고하십시오.

## 라이선스
이 프로젝트는 Apache License 2.0에 따라 라이선스가 부여됩니다.
