package com.rajbtc.securesmsservice.conversation;

public class ConversationItem implements Comparable<ConversationItem> {
    private String number;
    private String lastMessage;
    private long timestamp;

    public ConversationItem(String number, String lastMessage, long timestamp) {
        this.number = number;
        this.lastMessage = lastMessage;
        this.timestamp = timestamp;
    }

    public String getNumber() {
        return number;
    }

    public String getLastMessage() {
        return lastMessage;
    }

    public long getTimestamp() {
        return timestamp;
    }

    @Override
    public int compareTo(ConversationItem o) {
        // Sort descending by timestamp
        return Long.compare(o.timestamp, this.timestamp);
    }
}
