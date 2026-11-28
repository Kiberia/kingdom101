CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(24) NOT NULL,
    password_hash CHAR(32) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    last_login_at TIMESTAMP
);

CREATE UNIQUE INDEX users_username_lower_idx ON users (username);
