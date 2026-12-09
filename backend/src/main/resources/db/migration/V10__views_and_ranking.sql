-- How many times each video was watched, and its "For you" rank (recomputed every few minutes).
ALTER TABLE videos ADD COLUMN view_count BIGINT NOT NULL DEFAULT 0;
ALTER TABLE videos ADD COLUMN score DOUBLE NOT NULL DEFAULT 0;
CREATE INDEX idx_videos_score ON videos (score, created_at, id);

-- Last time each person watched each video, so replays within a few hours count once.
CREATE TABLE video_views (
    video_id  BIGINT      NOT NULL,
    user_id   BIGINT      NOT NULL,
    viewed_at DATETIME(6) NOT NULL,
    PRIMARY KEY (video_id, user_id),
    CONSTRAINT fk_video_views_video FOREIGN KEY (video_id) REFERENCES videos (id) ON DELETE CASCADE,
    CONSTRAINT fk_video_views_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);
