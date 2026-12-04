CREATE TABLE videos (
    id               BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    author_id        BIGINT        NOT NULL,
    public_id        VARCHAR(255)  NOT NULL,
    caption          VARCHAR(2200),
    duration_seconds DOUBLE,
    width            INT,
    height           INT,
    created_at       DATETIME(6)   NOT NULL,
    CONSTRAINT uk_videos_public_id UNIQUE (public_id),
    CONSTRAINT fk_videos_author FOREIGN KEY (author_id) REFERENCES users (id)
);

CREATE INDEX idx_videos_author_created ON videos (author_id, created_at);
CREATE INDEX idx_videos_created ON videos (created_at);
