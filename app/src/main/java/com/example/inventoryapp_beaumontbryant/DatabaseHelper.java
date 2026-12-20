package com.example.inventoryapp_beaumontbryant;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.util.Base64;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public class DatabaseHelper extends SQLiteOpenHelper {
    public DatabaseHelper(Context context) { super(context, "inventory.db", null, 1); }

    @Override public void onConfigure(SQLiteDatabase db) {
        db.setForeignKeyConstraintsEnabled(true);
    }
    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE users (id INTEGER PRIMARY KEY, username TEXT NOT NULL UNIQUE COLLATE NOCASE, salt TEXT NOT NULL, password_hash TEXT NOT NULL, phone TEXT NOT NULL DEFAULT '', sms_enabled INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE inventory (id INTEGER PRIMARY KEY, user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE, name TEXT NOT NULL, quantity INTEGER NOT NULL CHECK(quantity >= 0))");
    }
    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        throw new IllegalStateException("Database migration required");
    }
    // Derive a salted password hash instead of storing the original password.
    private byte[] hash(String password, byte[] salt) {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, 210000, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (Exception e) { throw new IllegalStateException("Password hashing failed", e); }
        finally { spec.clearPassword(); }
    }
    public long register(String username, String password) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        ContentValues values = new ContentValues();
        values.put("username", username);
        values.put("salt", Base64.encodeToString(salt, Base64.NO_WRAP));
        values.put("password_hash", Base64.encodeToString(hash(password, salt), Base64.NO_WRAP));
        return getWritableDatabase().insert("users", null, values);
    }
    public long login(String username, String password) {
        try (Cursor c = getReadableDatabase().query("users", new String[]{"id", "salt", "password_hash"}, "username = ?", new String[]{username}, null, null, null)) {
            if (c.moveToFirst()) {
                byte[] salt = Base64.decode(c.getString(1), Base64.DEFAULT);
                byte[] expected = Base64.decode(c.getString(2), Base64.DEFAULT);
                if (MessageDigest.isEqual(expected, hash(password, salt))) return c.getLong(0);
            }
        }
        return -1;
    }
    public Cursor items(long userId) {
        return getReadableDatabase().query("inventory", new String[]{"id", "name", "quantity"}, "user_id = ?", new String[]{String.valueOf(userId)}, null, null, "name COLLATE NOCASE");
    }
    public long addItem(long userId, String name, int quantity) {
        ContentValues v = new ContentValues();
        v.put("user_id", userId); v.put("name", name); v.put("quantity", quantity);
        return getWritableDatabase().insert("inventory", null, v);
    }
    public boolean updateItem(long userId, long id, int quantity) {
        ContentValues v = new ContentValues(); v.put("quantity", quantity);
        return getWritableDatabase().update("inventory", v, "id = ? AND user_id = ?", new String[]{String.valueOf(id), String.valueOf(userId)}) == 1;
    }
    public boolean deleteItem(long userId, long id) {
        return getWritableDatabase().delete("inventory", "id = ? AND user_id = ?", new String[]{String.valueOf(id), String.valueOf(userId)}) == 1;
    }
    public String phone(long userId) {
        try (Cursor c = getReadableDatabase().query("users", new String[]{"phone"}, "id = ?", new String[]{String.valueOf(userId)}, null, null, null)) {
            return c.moveToFirst() ? c.getString(0) : "";
        }
    }
    public boolean smsEnabled(long userId) {
        try (Cursor c = getReadableDatabase().query("users", new String[]{"sms_enabled"}, "id = ?", new String[]{String.valueOf(userId)}, null, null, null)) {
            return c.moveToFirst() && c.getInt(0) == 1;
        }
    }
    public void saveSms(long userId, String phone, boolean enabled) {
        ContentValues v = new ContentValues(); v.put("phone", phone); v.put("sms_enabled", enabled ? 1 : 0);
        getWritableDatabase().update("users", v, "id = ?", new String[]{String.valueOf(userId)});
    }
}
