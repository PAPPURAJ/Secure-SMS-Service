package com.rajbtc.securesmsservice.message;

/**
 * Represents a single message in a conversation thread.
 */
public class MessageItem {
    private final String text;
    private final boolean isSent;
    private final long timestamp;

    public MessageItem(String text, boolean isSent, long timestamp) {
        this.text = text;
        this.isSent = isSent;
        this.timestamp = timestamp;
    }

    public String getText() {
        return text;
    }

    public boolean isSent() {
        return isSent;
    }

    public long getTimestamp() {
        return timestamp;
    }
}
