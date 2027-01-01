ALTER TABLE it_news.feed_config
    ADD COLUMN retention_days INTEGER NOT NULL DEFAULT 7
        CONSTRAINT feed_config_retention_days_check CHECK (retention_days BETWEEN 1 AND 365);

ALTER TABLE it_news.feed_config_aud ADD COLUMN retention_days INTEGER;
