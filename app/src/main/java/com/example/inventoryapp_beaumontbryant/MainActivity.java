package com.example.inventoryapp_beaumontbryant;

import android.content.Intent;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {
    private EditText username, password;
    private DatabaseHelper database;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        database = new DatabaseHelper(this);
        username = findViewById(R.id.editUsername);
        password = findViewById(R.id.editPassword);
        findViewById(R.id.buttonLogin).setOnClickListener(v -> authenticate(false));
        findViewById(R.id.buttonCreateAccount).setOnClickListener(v -> authenticate(true));
    }
    private void authenticate(boolean create) {
        String name = username.getText().toString().trim();
        String secret = password.getText().toString();
        if (name.isEmpty() || secret.isEmpty()) {
            Toast.makeText(this, "Enter a username and password", Toast.LENGTH_SHORT).show(); return;
        }
        if (create && secret.length() < 8) { password.setError("Use at least 8 characters"); return; }
        setButtons(false);
        // Password derivation runs off the UI thread to keep the screen responsive.
        worker.execute(() -> {
            long result;
            try { result = create ? database.register(name, secret) : database.login(name, secret); }
            catch (RuntimeException e) { result = -2; }
            final long id = result;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                setButtons(true);
                if (id > 0) {
                    password.setText("");
                    Intent intent = new Intent(this, InventoryActivity.class);
                    intent.putExtra("user_id", id);
                    startActivity(intent);
                } else {
                    String message = id == -2 ? "Unable to access account" : create ? "Username unavailable or account could not be created" : "Invalid username or password";
                    Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                }
            });
        });
    }
    private void setButtons(boolean enabled) {
        findViewById(R.id.buttonLogin).setEnabled(enabled);
        findViewById(R.id.buttonCreateAccount).setEnabled(enabled);
    }
    @Override protected void onDestroy() {
        worker.execute(() -> database.close());
        worker.shutdown();
        super.onDestroy();
    }
}
