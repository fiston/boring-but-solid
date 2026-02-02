-- Messages table
CREATE TABLE messages (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    conversation_id UUID NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    sender_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    body TEXT NOT NULL,
    sequence BIGINT NOT NULL,
    client_message_id VARCHAR(255),
    sent_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    -- Ensure sequence is unique per conversation
    CONSTRAINT uk_messages_conversation_sequence UNIQUE (conversation_id, sequence),
    -- Ensure client_message_id is unique per conversation for idempotency
    CONSTRAINT uk_messages_conversation_client_id UNIQUE (conversation_id, client_message_id)
);

-- Indexes for efficient querying
CREATE INDEX idx_messages_conversation_id ON messages(conversation_id);
CREATE INDEX idx_messages_conversation_sequence ON messages(conversation_id, sequence);
CREATE INDEX idx_messages_conversation_sent_at ON messages(conversation_id, sent_at);
CREATE INDEX idx_messages_sender_id ON messages(sender_id);

-- Sequence generator for message ordering per conversation
CREATE SEQUENCE IF NOT EXISTS message_sequence_seq START WITH 1 INCREMENT BY 1;
