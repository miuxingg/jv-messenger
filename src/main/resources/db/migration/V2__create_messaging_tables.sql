-- Messaging: conversations, their members and messages.

CREATE TABLE conversations (
    id              UUID                        NOT NULL,
    type            VARCHAR(30)                 NOT NULL,
    name            VARCHAR(50),
    direct_key      VARCHAR(73),
    created_by_id   UUID,
    last_seq        BIGINT                      NOT NULL DEFAULT 0,
    last_message_at TIMESTAMP(6) WITH TIME ZONE,
    created_at      TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    updated_at      TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_conversations PRIMARY KEY (id),
    CONSTRAINT uk_conversations_direct_key UNIQUE (direct_key),
    CONSTRAINT fk_conversations_created_by FOREIGN KEY (created_by_id) REFERENCES users (id) ON DELETE SET NULL,
    -- A direct chat always has a key, a group never does.
    CONSTRAINT ck_conversations_direct_key CHECK (
        (type = 'DIRECT' AND direct_key IS NOT NULL)
        OR (type = 'GROUP' AND direct_key IS NULL)
    )
);

CREATE TABLE conversation_members (
    conversation_id UUID                        NOT NULL,
    user_id         UUID                        NOT NULL,
    role            VARCHAR(20)                 NOT NULL,
    last_read_seq   BIGINT                      NOT NULL DEFAULT 0,
    joined_at       TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    left_at         TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_conversation_members PRIMARY KEY (conversation_id, user_id),
    CONSTRAINT fk_conversation_members_conversation FOREIGN KEY (conversation_id) REFERENCES conversations (id) ON DELETE CASCADE,
    CONSTRAINT fk_conversation_members_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

-- The primary key starts with conversation_id, so "conversations of a user" needs its own index.
CREATE INDEX idx_conversation_members_user_id ON conversation_members (user_id);

CREATE TABLE messages (
    id                UUID                        NOT NULL,
    conversation_id   UUID                        NOT NULL,
    sender_id         UUID                        NOT NULL,
    seq               BIGINT                      NOT NULL,
    client_message_id UUID,
    type              VARCHAR(30)                 NOT NULL,
    content           TEXT,
    metadata          JSONB,
    reply_to_id       UUID,
    created_at        TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    edited_at         TIMESTAMP(6) WITH TIME ZONE,
    deleted_at        TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_messages PRIMARY KEY (id),
    -- Also serves as the index for loading history by conversation.
    CONSTRAINT uk_messages_conversation_seq UNIQUE (conversation_id, seq),
    CONSTRAINT uk_messages_sender_client UNIQUE (sender_id, client_message_id),
    CONSTRAINT fk_messages_conversation FOREIGN KEY (conversation_id) REFERENCES conversations (id) ON DELETE CASCADE,
    -- No cascade: a user who has sent messages cannot be hard-deleted.
    CONSTRAINT fk_messages_sender FOREIGN KEY (sender_id) REFERENCES users (id),
    CONSTRAINT fk_messages_reply_to FOREIGN KEY (reply_to_id) REFERENCES messages (id)
);

-- Full-text search on message content.
CREATE EXTENSION IF NOT EXISTS unaccent WITH SCHEMA public;
CREATE EXTENSION IF NOT EXISTS btree_gin WITH SCHEMA public;

-- unaccent() is only STABLE, but a generated column needs an IMMUTABLE function.
CREATE FUNCTION public.immutable_unaccent(text) RETURNS text
    LANGUAGE sql IMMUTABLE PARALLEL SAFE STRICT
AS $$ SELECT public.unaccent('public.unaccent'::regdictionary, normalize($1, NFC)) $$;

-- Maintained by Postgres; not mapped in MessageEntity.
ALTER TABLE messages ADD COLUMN content_tsv TSVECTOR
    GENERATED ALWAYS AS (
        to_tsvector('simple', public.immutable_unaccent(coalesce(content, '')))
    ) STORED;

-- Queries must repeat the WHERE conditions to use this index.
CREATE INDEX idx_messages_search ON messages
    USING GIN (conversation_id, content_tsv)
    WHERE deleted_at IS NULL AND type = 'TEXT';
