package com.talentFlow.auth.domain;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.Date;

/**
 * A single access token that was explicitly revoked (e.g. on logout) before it expired.
 * Documents are removed by a TTL index on {@code expiresAt} once the token would have expired anyway.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "revoked_tokens")
public class RevokedToken {

    /** The token's {@code jti}, or a SHA-256 hash of the token for tokens issued without one. */
    @Id
    private String id;

    @Indexed(expireAfterSeconds = 0)
    private Date expiresAt;
}
