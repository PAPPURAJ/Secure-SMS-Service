package com.rajbtc.securesmsservice.sms;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.provider.Telephony;
import android.telephony.SmsMessage;
import android.util.Log;

import com.rajbtc.securesmsservice.message.AESUtils;
import com.rajbtc.securesmsservice.utils.HistoryManager;

/**
 * Receives incoming SMS when Secure SMS is set as the default SMS app.
 * Attempts to decrypt messages; stores both encrypted and decrypted in history.
 */
public class SmsReceiver extends BroadcastReceiver {

    private static final String TAG = "SmsReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;

        // Only process when we're the default SMS app (SMS_DELIVER_ACTION)
        if (!Telephony.Sms.Intents.SMS_DELIVER_ACTION.equals(intent.getAction())) {
            return;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
            String defaultPackage = Telephony.Sms.getDefaultSmsPackage(context);
            if (defaultPackage == null || !defaultPackage.equals(context.getPackageName())) {
                return; // Not the default app, ignore
            }
        }

        Bundle bundle = intent.getExtras();
        if (bundle == null) return;

        Object[] pdus = (Object[]) bundle.get("pdus");
        if (pdus == null || pdus.length == 0) return;

        SharedPreferences prefs = context.getSharedPreferences("LoginInfo", Context.MODE_PRIVATE);
        String secret = prefs.getString("key", "");
        HistoryManager historyManager = new HistoryManager(context);

        StringBuilder fullMessage = new StringBuilder();
        String senderNumber = null;

        for (Object pdu : pdus) {
            SmsMessage sms = SmsMessage.createFromPdu((byte[]) pdu);
            if (sms != null) {
                if (senderNumber == null) {
                    senderNumber = sms.getDisplayOriginatingAddress();
                    if (senderNumber != null) {
                        senderNumber = senderNumber.replaceAll("\\s", "");
                    }
                }
                String body = sms.getMessageBody();
                if (body != null) {
                    fullMessage.append(body);
                }
            }
        }

        String rawText = fullMessage.toString().trim();
        if (senderNumber == null || rawText.isEmpty()) return;

        String decryptedText = null;
        if (!secret.isEmpty()) {
            decryptedText = AESUtils.decrypt(rawText, secret);
        }

        String displayText = (decryptedText != null) ? decryptedText : rawText;
        long timestamp = System.currentTimeMillis();

        historyManager.addMessage(senderNumber, displayText, false, timestamp);

        Log.d(TAG, "Stored SMS from " + senderNumber + ": " + (decryptedText != null ? "decrypted" : "raw"));
    }
}
