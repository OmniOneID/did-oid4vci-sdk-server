/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.example.did.oid4vc.issuer.db.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "t_oid4vc_credential_config", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"config_id", "credential_identifier"})
})
public class Oid4vcCredentialConfigEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "config_id", length = 128, nullable = false)
    private String configId;

    @Column(name = "format", length = 128, nullable = false)
    private String format;

    @Column(name = "credential_identifier", length = 128, nullable = false)
    private String credentialIdentifier;

    @Column(name = "enabled", nullable = false)
    private boolean enabled = true;
}
