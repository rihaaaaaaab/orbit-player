-- Tables of the Orbit Player database. Safe to run many times.

-- One row = one account. We store a salted PBKDF2 hash, never the password itself.
CREATE TABLE IF NOT EXISTS app_user (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    email         VARCHAR(100) NOT NULL UNIQUE,
    display_name  VARCHAR(50)  NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    theme         VARCHAR(20)  NOT NULL DEFAULT 'VIOLET',
    visualizer    VARCHAR(20)  NOT NULL DEFAULT 'Bars',
    avatar        MEDIUMBLOB   NULL,   -- profile picture (256x256 PNG bytes), NULL = initials
    created_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- A playlist belongs to one user. Two users may both have a playlist called "Gym", so the
-- name is unique per user (not globally). user_id is nullable ONLY for playlists created
-- before accounts existed (the first account adopts them); see MySqlUserDao.create.
CREATE TABLE IF NOT EXISTS playlist (
    id         INT AUTO_INCREMENT PRIMARY KEY,
    user_id    INT NULL,
    name       VARCHAR(100) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uq_playlist_user_name (user_id, name),
    CONSTRAINT fk_playlist_user
        FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE
);

-- One row = one track inside one playlist. We copy title/artist/cover so a playlist can be
-- shown without asking Deezer. The preview link is NOT stored because it expires.
CREATE TABLE IF NOT EXISTS playlist_track (
    playlist_id      INT          NOT NULL,
    track_id         VARCHAR(64)  NOT NULL,
    title            VARCHAR(255) NOT NULL,
    artist           VARCHAR(255) NOT NULL,
    cover_url        VARCHAR(500),
    duration_seconds INT          NOT NULL DEFAULT 0,
    sort_order       INT          NOT NULL,
    PRIMARY KEY (playlist_id, track_id),
    CONSTRAINT fk_playlist_track_playlist
        FOREIGN KEY (playlist_id) REFERENCES playlist (id) ON DELETE CASCADE
);

-- Artists a user follows. The composite primary key (user, artist) forbids duplicates.
CREATE TABLE IF NOT EXISTS liked_artist (
    user_id     INT          NOT NULL,
    artist_name VARCHAR(190) NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, artist_name),
    CONSTRAINT fk_liked_artist_user
        FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE
);

-- One row = one play (a song started). Statistics are computed from this table with GROUP BY.
-- Title and artist are copied so the history survives even if the song disappears from the catalog.
CREATE TABLE IF NOT EXISTS play_history (
    id               INT AUTO_INCREMENT PRIMARY KEY,
    user_id          INT          NOT NULL,
    track_id         VARCHAR(64)  NOT NULL,
    title            VARCHAR(255) NOT NULL,
    artist           VARCHAR(255) NOT NULL,
    cover_url        VARCHAR(500),
    duration_seconds INT          NOT NULL DEFAULT 0,
    played_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_play_history_user (user_id, id),
    CONSTRAINT fk_play_history_user
        FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE
);
