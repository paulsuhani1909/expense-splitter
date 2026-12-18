-- Server-side record of every refresh token we hand out, so logging out really ends the session.
-- jti is the random id stored inside the signed token. A token is usable once: using it revokes it
-- and issues a replacement (rotation).
CREATE TABLE refresh_tokens (
    jti        VARCHAR(36) PRIMARY KEY,
    user_id    BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    revoked_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_refresh_tokens_user ON refresh_tokens (user_id);
CREATE INDEX idx_refresh_tokens_expiry ON refresh_tokens (expires_at);
