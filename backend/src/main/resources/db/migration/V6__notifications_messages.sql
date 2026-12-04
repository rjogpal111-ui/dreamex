CREATE TABLE notifications (
    id           BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    recipient_id BIGINT       NOT NULL,
    actor_id     BIGINT       NOT NULL,
    type         VARCHAR(20)  NOT NULL,
    video_id     BIGINT,
    preview      VARCHAR(200),
    read_at      DATETIME(6),
    created_at   DATETIME(6)  NOT NULL,
    CONSTRAINT fk_notif_recipient FOREIGN KEY (recipient_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_notif_actor FOREIGN KEY (actor_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_notif_video FOREIGN KEY (video_id) REFERENCES videos (id) ON DELETE CASCADE
);
CREATE INDEX idx_notif_recipient_created ON notifications (recipient_id, created_at);

CREATE TABLE messages (
    id           BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    sender_id    BIGINT        NOT NULL,
    recipient_id BIGINT        NOT NULL,
    body         VARCHAR(1000) NOT NULL,
    read_at      DATETIME(6),
    created_at   DATETIME(6)   NOT NULL,
    CONSTRAINT fk_msg_sender FOREIGN KEY (sender_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_msg_recipient FOREIGN KEY (recipient_id) REFERENCES users (id) ON DELETE CASCADE
);
CREATE INDEX idx_msg_sender_recipient ON messages (sender_id, recipient_id);
CREATE INDEX idx_msg_recipient_read ON messages (recipient_id, read_at);
