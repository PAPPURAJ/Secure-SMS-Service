package com.rajbtc.securesmsservice.utils;

import android.content.Context;
import android.content.SharedPreferences;

import com.rajbtc.securesmsservice.conversation.ConversationItem;
import com.rajbtc.securesmsservice.message.MessageItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class HistoryManager {
    private static final String PREF_NAME = "HistoryPrefs";
    private static final String KEY_NUMBERS = "recent_numbers";
    private static final String KEY_MESSAGES_PREFIX = "messages_";
    private static final int MAX_MESSAGES_PER_THREAD = 500;
    private final SharedPreferences sp;

    public HistoryManager(Context context) {
        sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public void addConversation(String number, String lastMessage, long timestamp) {
        if (number == null || number.isEmpty())
            return;

        // Add to the set of numbers
        Set<String> current = sp.getStringSet(KEY_NUMBERS, new HashSet<>());
        Set<String> updated = new HashSet<>(current);
        updated.add(number);
        sp.edit().putStringSet(KEY_NUMBERS, updated).apply();

        // Save metadata
        try {
            org.json.JSONObject json = new org.json.JSONObject();
            json.put("lastMsg", lastMessage);
            json.put("time", timestamp);
            sp.edit().putString("meta_" + number, json.toString()).apply();
        } catch (org.json.JSONException e) {
            e.printStackTrace();
        }
    }

    // Deprecated but kept for compatibility if needed, redirects to new method
    public void addNumber(String number) {
        addConversation(number, "Start of conversation", System.currentTimeMillis());
    }

    public List<ConversationItem> getConversations() {
        Set<String> numbers = sp.getStringSet(KEY_NUMBERS, new HashSet<>());
        List<ConversationItem> list = new ArrayList<>();

        for (String num : numbers) {
            String meta = sp.getString("meta_" + num, null);
            String lastMsg = "Tap to resume";
            long time = 0;

            if (meta != null) {
                try {
                    org.json.JSONObject json = new org.json.JSONObject(meta);
                    lastMsg = json.optString("lastMsg", "Tap to resume");
                    time = json.optLong("time", 0);
                } catch (org.json.JSONException e) {
                    e.printStackTrace();
                }
            }
            list.add(new ConversationItem(num, lastMsg, time));
        }

        Collections.sort(list); // Sorts by timestamp descending
        return list;
    }

    /**
     * Add a message to a conversation thread.
     */
    public void addMessage(String number, String text, boolean isSent, long timestamp) {
        if (number == null || number.isEmpty() || text == null) return;

        addConversation(number, isSent ? "You: " + text : text, timestamp);

        List<MessageItem> messages = getMessages(number);
        messages.add(new MessageItem(text, isSent, timestamp));

        // Trim if too many
        while (messages.size() > MAX_MESSAGES_PER_THREAD) {
            messages.remove(0);
        }

        saveMessages(number, messages);
    }

    /**
     * Get all messages for a conversation.
     */
    public List<MessageItem> getMessages(String number) {
        String json = sp.getString(KEY_MESSAGES_PREFIX + number, null);
        if (json == null) return new ArrayList<>();

        List<MessageItem> list = new ArrayList<>();
        try {
            org.json.JSONArray arr = new org.json.JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                org.json.JSONObject obj = arr.getJSONObject(i);
                list.add(new MessageItem(
                        obj.optString("text", ""),
                        obj.optBoolean("sent", true),
                        obj.optLong("time", 0)
                ));
            }
        } catch (org.json.JSONException e) {
            e.printStackTrace();
        }
        return list;
    }

    private void saveMessages(String number, List<MessageItem> messages) {
        try {
            org.json.JSONArray arr = new org.json.JSONArray();
            for (MessageItem m : messages) {
                org.json.JSONObject obj = new org.json.JSONObject();
                obj.put("text", m.getText());
                obj.put("sent", m.isSent());
                obj.put("time", m.getTimestamp());
                arr.put(obj);
            }
            sp.edit().putString(KEY_MESSAGES_PREFIX + number, arr.toString()).apply();
        } catch (org.json.JSONException e) {
            e.printStackTrace();
        }
    }

    // For backward compatibility mostly
    public List<String> getRecentNumbers() {
        List<ConversationItem> items = getConversations();
        List<String> nums = new ArrayList<>();
        for (ConversationItem item : items) {
            nums.add(item.getNumber());
        }
        return nums;
    }
}
