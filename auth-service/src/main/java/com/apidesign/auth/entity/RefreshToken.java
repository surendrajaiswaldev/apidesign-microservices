package com.apidesign.auth.entity;

import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table("refresh_tokens")
public class RefreshToken {

    @Id
    private Long id;

    @Column("token_hash")
    private String tokenHash;

    @Column("credential_id")
    private Long credentialId;

    @Column("family_id")
    private UUID familyId;

    @Column("expires_at")
    private Instant expiresAt;

    @Column("revoked")
    private Boolean revoked;

    @Column("replaced_by_hash")
    private String replacedByHash;

    @Column("created_at")
    private Instant createdAt;
}
