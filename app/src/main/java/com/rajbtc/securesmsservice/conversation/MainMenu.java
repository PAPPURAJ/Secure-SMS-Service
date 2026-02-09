package com.rajbtc.securesmsservice.conversation;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import android.Manifest;
import android.app.AlertDialog;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Telephony;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.EditText;
import android.widget.Toast;

import com.google.android.material.textfield.TextInputEditText;
import com.rajbtc.securesmsservice.LoginActivity;
import com.rajbtc.securesmsservice.R;
import com.rajbtc.securesmsservice.message.AESUtils;
import com.rajbtc.securesmsservice.message.MainMessage;
import com.rajbtc.securesmsservice.utils.HistoryManager;

import java.util.ArrayList;
import java.util.List;

public class MainMenu extends AppCompatActivity {
    private SharedPreferences sp;
    private HistoryManager historyManager;
    private HistoryAdapter adapter;
    private List<ConversationItem> allConversations = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main_menu);

        androidx.appcompat.widget.Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(false);
        }

        sp = getSharedPreferences("LoginInfo", MODE_PRIVATE);
        historyManager = new HistoryManager(this);

        setupSearch();
        setupRecyclerView();
        setupFab();
    }

    @Override
    protected void onResume() {
        super.onResume();
        allConversations = historyManager.getConversations();
        filterConversations(((TextInputEditText) findViewById(R.id.etSearch)).getText().toString().trim());
    }

    private void setupSearch() {
        TextInputEditText etSearch = findViewById(R.id.etSearch);
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterConversations(s.toString().trim());
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private void filterConversations(String query) {
        if (adapter == null) return;
        List<ConversationItem> filtered = new ArrayList<>();
        if (query.isEmpty()) {
            filtered.addAll(allConversations);
        } else {
            String lower = query.toLowerCase();
            for (ConversationItem item : allConversations) {
                if (item.getNumber().toLowerCase().contains(lower) ||
                        (item.getLastMessage() != null && item.getLastMessage().toLowerCase().contains(lower))) {
                    filtered.add(item);
                }
            }
        }
        adapter.updateItems(filtered);
    }

    private void setupRecyclerView() {
        androidx.recyclerview.widget.RecyclerView rv = findViewById(R.id.recyclerHistory);
        rv.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(this));

        allConversations = historyManager.getConversations();
        adapter = new HistoryAdapter(allConversations, this::openConversation);
        rv.setAdapter(adapter);
    }

    private void setupFab() {
        findViewById(R.id.fabCompose).setOnClickListener(v -> openConversation(""));
    }

    private void openConversation(String number) {
        Intent intent = new Intent(MainMenu.this, MainMessage.class);
        if (number != null && !number.isEmpty()) {
            intent.putExtra("number", number);
        }
        startActivity(intent);
    }

    public void openDecrypt(android.view.View view) {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard.hasPrimaryClip() && clipboard.getPrimaryClip().getItemCount() > 0) {
            String encryptedText = clipboard.getPrimaryClip().getItemAt(0).getText().toString();
            String secret = sp.getString("key", "");
            String decrypted = AESUtils.decrypt(encryptedText, secret);

            if (decrypted != null) {
                new AlertDialog.Builder(this)
                        .setTitle("Decrypted Message")
                        .setMessage(decrypted)
                        .setPositiveButton("OK", null)
                        .show();
            } else {
                Toast.makeText(this, "Decryption failed (Wrong Key/Password?)", Toast.LENGTH_SHORT).show();
            }
        } else {
            Toast.makeText(this, "Clipboard is empty", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.menu_logout) {
            Toast.makeText(this, "Logged out!", Toast.LENGTH_SHORT).show();
            sp.edit().putBoolean("login", false).apply();
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        } else if (item.getItemId() == R.id.menu_secret) {
            openSettingsDialog();
        } else if (item.getItemId() == R.id.menu_default_sms) {
            requestDefaultSmsApp();
        }
        return true;
    }

    private void requestDefaultSmsApp() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.KITKAT) {
            Toast.makeText(this, "Requires Android 4.4 or higher.", Toast.LENGTH_SHORT).show();
            return;
        }

        String currentDefault = Telephony.Sms.getDefaultSmsPackage(this);
        if (getPackageName().equals(currentDefault)) {
            Toast.makeText(this, "Secure SMS is already the default SMS app.", Toast.LENGTH_SHORT).show();
            return;
        }

        // Request RECEIVE_SMS and READ_SMS for default SMS app
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            String[] perms = {Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS};
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECEIVE_SMS)
                    != PackageManager.PERMISSION_GRANTED
                    || ContextCompat.checkSelfPermission(this, Manifest.permission.READ_SMS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, perms, 200);
                Toast.makeText(this, "Grant permissions, then choose 'Set as default SMS app' again.",
                        Toast.LENGTH_LONG).show();
                return;
            }
        }

        Intent intent = new Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT);
        intent.putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, getPackageName());
        try {
            startActivity(intent);
            Toast.makeText(this, "Select Secure SMS as default.", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Could not open settings: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void openSettingsDialog() {
        EditText inputEt = new EditText(this);
        inputEt.setHint("Enter secret");
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Set Encryption Key")
                .setMessage("This key is used to encrypt/decrypt your messages.")
                .setView(inputEt)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dialogInterface, i) -> {
                    String decryptStr = inputEt.getText().toString();
                    if (!decryptStr.isEmpty()) {
                        sp.edit().putString("key", decryptStr).apply();
                        Toast.makeText(this, "Secret key saved!", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "Key cannot be empty!", Toast.LENGTH_SHORT).show();
                    }
                }).create().show();
    }
}