-- Conversations table for 1:1 private chats
CREATE TABLE conversations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    participant_a_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    participant_b_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    closed_by_user_id UUID REFERENCES users(id),
    closed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    -- Ensure participant_a_id < participant_b_id for unique pair constraint
    CONSTRAINT chk_participant_order CHECK (participant_a_id < participant_b_id),
    CONSTRAINT chk_conversation_status CHECK (status IN ('OPEN', 'CLOSED'))
);

-- Unique constraint to prevent duplicate conversations between same users
CREATE UNIQUE INDEX idx_conversations_pair ON conversations(participant_a_id, participant_b_id);

-- Indexes for faster lookups
CREATE INDEX idx_conversations_participant_a ON conversations(participant_a_id);
CREATE INDEX idx_conversations_participant_b ON conversations(participant_b_id);
CREATE INDEX idx_conversations_status ON conversations(status);
CREATE INDEX idx_conversations_created_at ON conversations(created_at);
