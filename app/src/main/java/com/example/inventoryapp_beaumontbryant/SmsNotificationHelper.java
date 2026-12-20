package com.example.inventoryapp_beaumontbryant;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.telephony.SmsManager;
import android.widget.Toast;
import androidx.core.content.ContextCompat;

public final class SmsNotificationHelper {
    public static final int LOW_STOCK = 5;
    private SmsNotificationHelper() { }
    public static boolean hasPermission(Context context) {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED;
    }
    public static boolean validPhone(String phone) { return phone.matches("[+]?[0-9]{4,15}"); }
    // Permission and user preference are checked before every outgoing alert.
    public static void alert(Context context, DatabaseHelper db, long userId, String name, int quantity) {
        if (quantity > LOW_STOCK || !hasPermission(context) || !db.smsEnabled(userId)) return;
        String phone = db.phone(userId);
        if (!validPhone(phone)) return;
        try {
            SmsManager manager = SmsManager.getDefault();
            String message = "Low inventory: " + name + " has " + quantity + " units remaining.";
            java.util.ArrayList<String> parts = manager.divideMessage(message);
            if (parts.size() == 1) manager.sendTextMessage(phone, null, message, null, null);
            else manager.sendMultipartTextMessage(phone, null, parts, null, null);
            Toast.makeText(context, "Low-stock SMS requested", Toast.LENGTH_SHORT).show();
        } catch (RuntimeException e) {
            Toast.makeText(context, "SMS unavailable; inventory was saved", Toast.LENGTH_LONG).show();
        }
    }
}
