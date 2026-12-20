package com.example.inventoryapp_beaumontbryant;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

public class InventoryActivity extends AppCompatActivity {
    private DatabaseHelper database;
    private long userId;
    private TableLayout table;
    private TextView total;
    private EditText nameInput, quantityInput;
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_inventory);
        userId = getIntent().getLongExtra("user_id", -1);
        if (userId <= 0) { finish(); return; }
        database = new DatabaseHelper(this);
        table = findViewById(R.id.inventoryTable);
        total = findViewById(R.id.textStockTotal);
        nameInput = findViewById(R.id.editItemName);
        quantityInput = findViewById(R.id.editQuantity);
        findViewById(R.id.buttonAddItem).setOnClickListener(v -> addItem());
        findViewById(R.id.buttonNotifications).setOnClickListener(v -> {
            Intent intent = new Intent(this, NotificationsActivity.class);
            intent.putExtra("user_id", userId);
            startActivity(intent);
        });
        findViewById(R.id.buttonLogout).setOnClickListener(v -> finish());
        refreshInventory();
    }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private Integer parseQuantity(EditText input) {
        try {
            int quantity = Integer.parseInt(input.getText().toString().trim());
            if (quantity >= 0) return quantity;
        } catch (NumberFormatException ignored) { }
        input.setError("Enter a valid nonnegative quantity"); return null;
    }
    private void addItem() {
        String name = nameInput.getText().toString().trim();
        if (name.isEmpty()) { nameInput.setError("Enter an item name"); return; }
        Integer quantity = parseQuantity(quantityInput);
        if (quantity == null) return;
        if (database.addItem(userId, name, quantity) == -1) { showError(); return; }
        nameInput.setText(""); quantityInput.setText("");
        refreshInventory();
        SmsNotificationHelper.alert(this, database, userId, name, quantity);
    }
    // Rebuild the grid from SQLite after every successful change, keeping its header.
    private void refreshInventory() {
        if (table.getChildCount() > 1) table.removeViews(1, table.getChildCount() - 1);
        long stock = 0;
        int rowNumber = 0;
        try (Cursor c = database.items(userId)) {
            while (c.moveToNext()) {
                long id = c.getLong(0);
                String name = c.getString(1);
                int quantity = c.getInt(2);
                stock += quantity;
                TableRow row = new TableRow(this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(8), dp(4), dp(8), dp(4));
                row.setBackgroundColor(Color.parseColor(rowNumber++ % 2 == 0 ? "#FFFFFF" : "#E4EEE9"));
                TextView item = cell(name, "#334155");
                row.addView(item, new TableRow.LayoutParams(0, -2, 1f));
                row.addView(cell(String.valueOf(quantity), quantity <= SmsNotificationHelper.LOW_STOCK ? "#B45309" : "#245B4E"));
                LinearLayout actions = new LinearLayout(this);
                actions.setOrientation(LinearLayout.VERTICAL);
                Button edit = action("Edit", "#E4EEE9", "#245B4E");
                edit.setContentDescription("Edit " + name);
                edit.setOnClickListener(v -> editQuantity(id, name, quantity));
                Button delete = action("Delete", "#FCE4E4", "#A12828");
                delete.setContentDescription("Delete " + name);
                delete.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("Delete " + name + "?")
                    .setNegativeButton("Cancel", null).setPositiveButton("Delete", (d, w) -> {
                        if (database.deleteItem(userId, id)) refreshInventory(); else showError();
                    }).show());
                actions.addView(edit); actions.addView(delete); row.addView(actions); table.addView(row);
            }
        }
        total.setText("Items in stock: " + stock);
    }
    private TextView cell(String value, String color) {
        TextView view = new TextView(this);
        view.setText(value); view.setTextColor(Color.parseColor(color)); view.setTextSize(16);
        view.setPadding(0, 0, dp(8), 0); return view;
    }
    private Button action(String text, String background, String foreground) {
        Button button = new Button(this); button.setText(text); button.setAllCaps(false);
        button.setMinHeight(dp(48)); button.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor(background)));
        button.setTextColor(Color.parseColor(foreground)); return button;
    }
    private void editQuantity(long id, String name, int oldQuantity) {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER); input.setText(String.valueOf(oldQuantity));
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Update " + name).setView(input)
            .setNegativeButton("Cancel", null).setPositiveButton("Save", null).create();
        dialog.setOnShowListener(v -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b -> {
            Integer quantity = parseQuantity(input);
            if (quantity == null) return;
            if (!database.updateItem(userId, id, quantity)) { showError(); return; }
            dialog.dismiss(); refreshInventory();
            // Alert only when stock crosses the threshold, avoiding repeated texts.
            if (oldQuantity > SmsNotificationHelper.LOW_STOCK) SmsNotificationHelper.alert(this, database, userId, name, quantity);
        }));
        dialog.show();
    }
    private void showError() { Toast.makeText(this, "Unable to save inventory change", Toast.LENGTH_LONG).show(); }
    @Override protected void onDestroy() { if (database != null) database.close(); super.onDestroy(); }
}
