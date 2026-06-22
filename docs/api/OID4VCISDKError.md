# OID4VCI SDK Error Codes

This document defines the error codes used by OID4VCI SDK v3.0.0. The source of truth is `OID4VCIErrorCode`; all concrete error codes start with the `SSDKOVC` prefix.

## 1. Credential Offer (01)
Errors related to the issuance offer process.

| Error Code | Message | Description |
|------------|---------|-------------|
| SSDKOVC01000 | Credential offer not found | The requested Credential Offer could not be found. |
| SSDKOVC01001 | Credential offer has expired | The Credential Offer has expired. |
| SSDKOVC01002 | Invalid credential offer status | The status of the Credential Offer is incorrect. |
| SSDKOVC01003 | Failed to generate credential offer | Failed to generate the Credential Offer. |

## 2. Issuance (02)
Errors related to the verifiable credential issuance process.

| Error Code | Message | Description |
|------------|---------|-------------|
| SSDKOVC02000 | Invalid issuance request | The issuance request parameters are incorrect. |
| SSDKOVC02001 | Unsupported credential format | The requested credential format is not supported. |
| SSDKOVC02002 | Requested credential configuration not found | The requested credential configuration (Configuration ID) could not be found. |
| SSDKOVC02003 | Failed to generate credential | An error occurred during credential generation. |
| SSDKOVC02004 | User not found | The user could not be identified. |
| SSDKOVC02005 | Deferred transaction not found | The deferred issuance transaction could not be found. |

## 3. Proof / Nonce (03)
Errors related to proof of possession and nonce validation.

| Error Code | Message | Description |
|------------|---------|-------------|
| SSDKOVC03000 | Invalid proof of possession | Verification of the proof of possession (Proof) failed. |
| SSDKOVC03001 | Proof of possession is missing | The proof of possession data is missing. |
| SSDKOVC03002 | Unsupported proof type | The requested proof type is not supported. |
| SSDKOVC03003 | Invalid or expired c_nonce | The c_nonce is invalid or has expired. |
| SSDKOVC03004 | Failed to parse proof | Failed to parse the Proof data. |

## 4. JWS/JWT (04)
Errors related to signing and token processing.

| Error Code | Message | Description |
|------------|---------|-------------|
| SSDKOVC04000 | Failed to sign JWT | Failed to generate the JWT signature. |
| SSDKOVC04001 | Failed to verify JWS | Failed to verify the JWS signature. |
| SSDKOVC04002 | Invalid JWT format | The JWT format is incorrect. |
| SSDKOVC04003 | Unsupported signing algorithm | The requested signing algorithm is not supported. |

## 5. Metadata (05)
Errors related to metadata processing.

| Error Code | Message | Description |
|------------|---------|-------------|
| SSDKOVC05000 | Failed to load issuer metadata | Failed to load the issuer metadata. |
| SSDKOVC05001 | Invalid metadata format | The metadata format is incorrect. |
| SSDKOVC05002 | Required metadata field is missing | A required metadata field is missing. |

## 6. Store (06)
Errors related to data storage.

| Error Code | Message | Description |
|------------|---------|-------------|
| SSDKOVC06000 | Failed to save to store | Failed to save data to the store. |
| SSDKOVC06001 | Failed to load from store | Failed to load data from the store. |
| SSDKOVC06002 | Failed to delete from store | Failed to delete data from the store. |

## 7. General (99)
Common errors.

| Error Code | Message | Description |
|------------|---------|-------------|
| SSDKOVC99000 | Invalid parameter | The parameter is invalid. |
| SSDKOVC99001 | Parameter cannot be null | The parameter cannot be null. |
| SSDKOVC99002 | Parameter cannot be empty | The parameter cannot be empty. |
| SSDKOVC99999 | Unexpected error occurred | An unexpected server error occurred. |
