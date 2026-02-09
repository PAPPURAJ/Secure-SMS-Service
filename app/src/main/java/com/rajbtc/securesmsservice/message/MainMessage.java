package com.rajbtc.securesmsservice.message;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import android.Manifest;
import android.app.AlertDialog;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Telephony;
import android.telephony.SmsManager;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import com.google.android.material.appbar.MaterialToolbar;
import com.rajbtc.securesmsservice.R;
import com.rajbtc.securesmsservice.utils.HistoryManager;

import java.util.List;

public class MainMessage extends AppCompatActivity {

    private static final int PERMISSION_REQUEST_SEND_SMS = 100;

    private EditText msgEt;
    private EditText recipientEt;
    private SharedPreferences sp;
    private HistoryManager historyManager;
    private MessageAdapter messageAdapter;
    private RecyclerView recyclerThread;
    private String currentNumber;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main_message);
        sp = getSharedPreferences("LoginInfo", MODE_PRIVATE);
        historyManager = new HistoryManager(this);

        msgEt = findViewById(R.id.mainMsgEt);
        recipientEt = findViewById(R.id.etRecipient);
        recyclerThread = findViewById(R.id.recyclerThread);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        findViewById(R.id.btnSend).setOnClickListener(v -> mainMsgSendClick(v));

        String intentNumber = getIntent().getStringExtra("number");
        if (intentNumber != null && !intentNumber.isEmpty()) {
            recipientEt.setText(intentNumber);
            updateToolbarTitle(intentNumber);
        }
        currentNumber = intentNumber != null ? intentNumber : "";

        setupRecyclerView();
        loadMessages();
    }

    private void updateToolbarTitle(String number) {
        currentNumber = number;
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(number.isEmpty() ? "New message" : formatNumber(number));
        }
    }

    private String formatNumber(String number) {
        return number.length() > 12 ? number.substring(0, 8) + "..." : number;
    }

    private void setupRecyclerView() {
        recyclerThread.setLayoutManager(new LinearLayoutManager(this));
        messageAdapter = new MessageAdapter();
        recyclerThread.setAdapter(messageAdapter);
    }

    private void loadMessages() {
        String number = recipientEt.getText().toString().trim();
        if (number.isEmpty()) return;

        List<MessageItem> messages = historyManager.getMessages(number);
        messageAdapter.setMessages(messages);
        scrollToBottom();
    }

    private void scrollToBottom() {
        if (messageAdapter.getItemCount() > 0) {
            recyclerThread.post(() -> recyclerThread.smoothScrollToPosition(messageAdapter.getItemCount() - 1));
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_chat, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.menu_decrypt) {
            decryptFromClipboard(null);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    public void mainMsgSendClick(View view) {
        String msg = msgEt.getText().toString();
        String number = recipientEt.getText().toString().trim();

        if (number.isEmpty()) {
            Toast.makeText(this, "Please enter a recipient number!", Toast.LENGTH_SHORT).show();
            return;
        }

        if (msg.trim().isEmpty()) {
            Toast.makeText(this, "Message is empty!", Toast.LENGTH_SHORT).show();
            return;
        }

        if (sendSecureMsg(msg, number)) {
            long timestamp = System.currentTimeMillis();
            historyManager.addMessage(number, msg, true, timestamp);
            messageAdapter.addMessage(new MessageItem(msg, true, timestamp));
            msgEt.setText("");
            updateToolbarTitle(number);
            scrollToBottom();
        }
    }

    /** @return true if message was sent (or handed off to intent), false if permission needed */
    boolean sendSecureMsg(String msg, String number) {
        String secret = sp.getString("key", "");
        if (secret.isEmpty()) {
            Toast.makeText(this, "Please set a secret key in settings first!", Toast.LENGTH_LONG).show();
            return false;
        }

        String encrypted = AESUtils.encrypt(msg, secret);
        if (encrypted == null) {
            Toast.makeText(this, "Encryption failed.", Toast.LENGTH_SHORT).show();
            return false;
        }

        // Use SmsManager for direct send (no app switch)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.SEND_SMS}, PERMISSION_REQUEST_SEND_SMS);
                Toast.makeText(this, "SMS permission required to send directly.", Toast.LENGTH_SHORT).show();
                return false;
            }
        }

        sendViaSmsManager(number, encrypted);
        return true;
    }

    private void sendViaSmsManager(String number, String text) {
        try {
            String destAddr = number.replaceAll("[^\\d+]", "");
            if (destAddr.isEmpty()) {
                destAddr = number;
            }

            SmsManager smsManager = SmsManager.getDefault();
            if (text.length() <= 160) {
                smsManager.sendTextMessage(destAddr, null, text, null, null);
            } else {
                for (String part : smsManager.divideMessage(text)) {
                    smsManager.sendTextMessage(destAddr, null, part, null, null);
                }
            }
            Toast.makeText(this, "Message sent", Toast.LENGTH_SHORT).show();
        } catch (SecurityException e) {
            fallbackToIntent(number, text);
        } catch (Exception e) {
            Toast.makeText(this, "Send failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            fallbackToIntent(number, text);
        }
    }

    /** Fallback: open system SMS app with message pre-filled */
    private void fallbackToIntent(String number, String text) {
        Intent intent = new Intent(Intent.ACTION_SENDTO);
        intent.setData(Uri.parse("smsto:" + number));
        intent.putExtra("sms_body", text);
        try {
            startActivity(intent);
            Toast.makeText(this, "Opening SMS app...", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "No SMS app found.", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                          @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST_SEND_SMS) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "Permission granted. Try sending again.", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "SMS permission denied. Will use system SMS app when sending.",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    public void decryptFromClipboard(View view) {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard.hasPrimaryClip() && clipboard.getPrimaryClip().getItemCount() > 0) {
            String encryptedText = clipboard.getPrimaryClip().getItemAt(0).getText().toString();
            String secret = sp.getString("key", "");

            if (secret.isEmpty()) {
                Toast.makeText(this, "Secret not key set! Go to options.", Toast.LENGTH_SHORT).show();
                return;
            }

            try {
                String decrypted = AESUtils.decrypt(encryptedText, secret);
                if (decrypted != null) {
                    new AlertDialog.Builder(this)
                            .setTitle("Decrypted Message")
                            .setMessage(decrypted)
                            .setPositiveButton("Copy", (d, w) -> {
                                // Optional
                            })
                            .setNegativeButton("Close", null)
                            .show();

                    // Save to local history if we have a number
                    String number = recipientEt.getText().toString().trim();
                    if (!number.isEmpty()) {
                        long ts = System.currentTimeMillis();
                        historyManager.addMessage(number, decrypted, false, ts);
                        messageAdapter.addMessage(new MessageItem(decrypted, false, ts));
                        scrollToBottom();
                    }
                } else {
                    Toast.makeText(this, "Decryption failed. Wrong key or invalid text.", Toast.LENGTH_SHORT).show();
                }
            } catch (Exception e) {
                Toast.makeText(this, "Error decrypting: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        } else {
            Toast.makeText(this, "Clipboard is empty", Toast.LENGTH_SHORT).show();
        }
    }
}
