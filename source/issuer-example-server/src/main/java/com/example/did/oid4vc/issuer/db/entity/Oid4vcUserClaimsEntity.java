package com.example.did.oid4vc.issuer.db.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "t_oid4vc_user_claims", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"user_id", "credential_type"})
})
public class Oid4vcUserClaimsEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", length = 128, nullable = false)
    private String userId;

    @Column(name = "credential_type", length = 128, nullable = false)
    private String credentialType;

    @Column(name = "claims", columnDefinition = "TEXT")
    private String claims; // JSON string
}
