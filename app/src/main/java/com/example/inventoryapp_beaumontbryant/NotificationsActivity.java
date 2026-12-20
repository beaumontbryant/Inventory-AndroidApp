package com.example.inventoryapp_beaumontbryant;

import android.Manifest;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

public class NotificationsActivity extends AppCompatActivity {
    private DatabaseHelper database;
    private long userId;
    private EditText phoneInput;
    private TextView status;
    private Button enable, continueButton;
    private final ActivityResultLauncher<String> requestSmsPermission = registerForActivityResult(
        new ActivityResultContracts.RequestPermission(), granted -> {
            String phone = phoneInput.getText().toString().trim();
            database.saveSms(userId, phone, granted && SmsNotificationHelper.validPhone(phone));
            updateStatus();
        });
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notifications);
        userId = getIntent().getLongExtra("user_id", -1);
        if (userId <= 0) { finish(); return; }
        database = new DatabaseHelper(this);
        phoneInput = findViewById(R.id.editPhone);
        status = findViewById(R.id.textPermissionStatus);
        enable = findViewById(R.id.buttonEnableSms);
        continueButton = findViewById(R.id.buttonContinue);
        phoneInput.setText(database.phone(userId));
        enable.setOnClickListener(v -> {
            String phone = phoneInput.getText().toString().trim();
            if (!SmsNotificationHelper.validPhone(phone)) { phoneInput.setError("Enter a valid phone number (digits and optional +)"); return; }
            if (SmsNotificationHelper.hasPermission(this)) { database.saveSms(userId, phone, true); updateStatus(); }
            else requestSmsPermission.launch(Manifest.permission.SEND_SMS);
        });
        findViewById(R.id.buttonDisableSms).setOnClickListener(v -> {
            database.saveSms(userId, database.phone(userId), false); updateStatus();
        });
        continueButton.setOnClickListener(v -> finish());
        updateStatus();
    }
    private void updateStatus() {
        boolean permitted = SmsNotificationHelper.hasPermission(this);
        boolean active = permitted && database.smsEnabled(userId);
        status.setText(active ? "SMS alerts enabled" : permitted ? "SMS alerts disabled" : "SMS permission not granted");
        enable.setText(active ? "Save Phone Number" : "Enable SMS Notifications");
        continueButton.setText(active ? "Return to Inventory" : "Continue Without SMS");
    }
    @Override protected void onDestroy() { if (database != null) database.close(); super.onDestroy(); }
}
