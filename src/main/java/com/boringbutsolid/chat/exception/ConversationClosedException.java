package com.boringbutsolid.chat.exception;

public class ConversationClosedException extends RuntimeException {

    public ConversationClosedException() {
        super("Conversation is closed. No new messages can be sent.");
    }

    public ConversationClosedException(String message) {
        super(message);
    }
}
