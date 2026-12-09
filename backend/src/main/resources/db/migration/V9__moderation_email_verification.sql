-- Report review: each report is OPEN until a moderator dismisses it or acts on it.
ALTER TABLE reports ADD COLUMN status VARCHAR(16) NOT NULL DEFAULT 'OPEN';
ALTER TABLE reports ADD COLUMN action VARCHAR(32);
ALTER TABLE reports ADD COLUMN resolved_by BIGINT;
ALTER TABLE reports ADD COLUMN resolved_at DATETIME(6);
ALTER TABLE reports ADD CONSTRAINT fk_reports_resolved_by FOREIGN KEY (resolved_by) REFERENCES users (id) ON DELETE SET NULL;
CREATE INDEX idx_reports_status ON reports (status, created_at);

-- Bans and email confirmation. People who signed up before this count as confirmed.
ALTER TABLE users ADD COLUMN banned_at DATETIME(6);
ALTER TABLE users ADD COLUMN email_verified BOOLEAN NOT NULL DEFAULT TRUE;

CREATE TABLE email_verifications (
    id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT      NOT NULL,
    code_hash  VARCHAR(64) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    attempts   INT         NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_email_verifications_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);
CREATE INDEX idx_email_verifications_user ON email_verifications (user_id);
