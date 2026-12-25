-- Files sent in messages. The bytes live in object storage (Cloudflare R2), only metadata is stored here.

CREATE TABLE attachments (
    id            UUID                        NOT NULL,
    uploader_id   UUID                        NOT NULL,
    -- Null until the message is sent, and again after the message is deleted.
    message_id    UUID,
    status        VARCHAR(20)                 NOT NULL,
    storage_key   VARCHAR(255)                NOT NULL,
    thumbnail_key VARCHAR(255),
    file_name     VARCHAR(255)                NOT NULL,
    mime_type     VARCHAR(100)                NOT NULL,
    size_bytes    BIGINT                      NOT NULL,
    width         INT,
    height        INT,
    position      INT                         NOT NULL DEFAULT 0,
    created_at    TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_attachments PRIMARY KEY (id),
    CONSTRAINT uk_attachments_storage_key UNIQUE (storage_key),
    CONSTRAINT fk_attachments_uploader FOREIGN KEY (uploader_id) REFERENCES users (id),
    -- SET NULL keeps the row, so the cleanup job can still find and delete the stored file.
    CONSTRAINT fk_attachments_message FOREIGN KEY (message_id) REFERENCES messages (id) ON DELETE SET NULL,
    CONSTRAINT ck_attachments_sent_ready CHECK (message_id IS NULL OR status = 'READY')
);

CREATE INDEX idx_attachments_message_id ON attachments (message_id);

-- Used by the cleanup job.
CREATE INDEX idx_attachments_unsent ON attachments (created_at) WHERE message_id IS NULL;
