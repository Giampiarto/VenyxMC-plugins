CREATE TABLE IF NOT EXISTS vx_state (owner CHAR(36) NOT NULL, metric VARCHAR(96) NOT NULL, points BIGINT NOT NULL, nickname VARCHAR(64) NOT NULL, PRIMARY KEY(owner,metric), INDEX vx_top(metric,points));
CREATE TABLE IF NOT EXISTS vx_schema (version INT PRIMARY KEY);
INSERT IGNORE INTO vx_schema VALUES(1);
