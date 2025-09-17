package com.example.spy;

import android.content.ContentResolver;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.CallLog;
import android.provider.ContactsContract;
import android.provider.Telephony;
import android.provider.BlockedNumberContract;
import android.telecom.TelecomManager;
import android.content.Context;
import android.app.role.RoleManager;
import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import io.flutter.embedding.android.FlutterActivity;
import io.flutter.embedding.engine.FlutterEngine;
import io.flutter.plugin.common.MethodCall;
import io.flutter.plugin.common.MethodChannel;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;

public class MainActivity extends FlutterActivity {
    private static final String CHANNEL = "spy/smscall";
    private static final int PERMISSION_REQUEST_CODE = 1;
    private static final String BLOCKED_NUMBERS_PREFS = "blocked_numbers";
    private static final String BLOCKED_NUMBERS_KEY = "numbers";
    private MethodChannel methodChannel;
    private MonitoringService monitoringService;
    private MethodChannel.Result pendingResult;
    private MethodChannel.Result pendingDialerRoleResult;

    @Override
    public void configureFlutterEngine(@NonNull FlutterEngine flutterEngine) {
        super.configureFlutterEngine(flutterEngine);
        
        methodChannel = new MethodChannel(flutterEngine.getDartExecutor().getBinaryMessenger(), CHANNEL);
        methodChannel.setMethodCallHandler(this::onMethodCall);
        
        // Set this activity instance for the monitoring service
        MonitoringService.setMainActivity(this);
    }

    private void onMethodCall(@NonNull MethodCall call, @NonNull MethodChannel.Result result) {
        switch (call.method) {
            case "checkPermissions":
                result.success(checkPermissions());
                break;
            case "requestPermissions":
                requestPermissions(result);
                break;
            case "startMonitoring":
                startMonitoringService();
                result.success(null);
                break;
            case "stopMonitoring":
                stopMonitoringService();
                result.success(null);
                break;
            case "getSmsHistory":
                result.success(getSmsHistory());
                break;
            case "getCallHistory":
                result.success(getCallHistory());
                break;
            case "getContacts":
                result.success(getContacts());
                break;
            case "getBlockedNumbers":
                result.success(getBlockedNumbers());
                break;
            case "blockNumber":
                String numberToBlock = call.argument("number");
                if (numberToBlock != null && !numberToBlock.isEmpty()) {
                    result.success(blockNumber(numberToBlock));
                } else {
                    result.success(false);
                }
                break;
            case "unblockNumber":
                String numberToUnblock = call.argument("number");
                if (numberToUnblock != null && !numberToUnblock.isEmpty()) {
                    result.success(unblockNumber(numberToUnblock));
                } else {
                    result.success(false);
                }
                break;
            case "canBlockNumbers":
                result.success(canBlockNumbers());
                break;
            case "syncBlockedNumber":
                String numberToSync = call.argument("number");
                if (numberToSync != null && !numberToSync.isEmpty()) {
                    result.success(syncBlockedNumber(numberToSync));
                } else {
                    result.success(false);
                }
                break;
            case "requestCallScreeningRole":
                requestCallScreeningRole(result);
                break;
            case "isCallScreeningRoleHeld":
                result.success(isCallScreeningRoleHeld());
                break;
            case "requestDialerRole":
                requestDialerRole(result);
                break;
            case "testCallBlocking":
                result.success(testCallBlocking());
                break;
            default:
                result.notImplemented();
                break;
        }
    }

    private boolean checkPermissions() {
        return ContextCompat.checkSelfPermission(this, android.Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED &&
               ContextCompat.checkSelfPermission(this, android.Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED &&
               ContextCompat.checkSelfPermission(this, android.Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED &&
               ContextCompat.checkSelfPermission(this, android.Manifest.permission.WRITE_CALL_LOG) == PackageManager.PERMISSION_GRANTED &&
               ContextCompat.checkSelfPermission(this, android.Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestPermissions(MethodChannel.Result result) {
        pendingResult = result;
        String[] permissions = {
            android.Manifest.permission.READ_SMS,
            android.Manifest.permission.RECEIVE_SMS,
            android.Manifest.permission.READ_PHONE_STATE,
            android.Manifest.permission.READ_CALL_LOG,
            android.Manifest.permission.WRITE_CALL_LOG,
            android.Manifest.permission.PROCESS_OUTGOING_CALLS,
            android.Manifest.permission.READ_CONTACTS,
            android.Manifest.permission.CALL_PHONE
        };
        ActivityCompat.requestPermissions(this, permissions, PERMISSION_REQUEST_CODE);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        
        if (requestCode == PERMISSION_REQUEST_CODE && pendingResult != null) {
            boolean allGranted = true;
            for (int result : grantResults) {
                if (result != PackageManager.PERMISSION_GRANTED) {
                    allGranted = false;
                    break;
                }
            }
            pendingResult.success(allGranted);
            pendingResult = null;
        }
    }

    private void startMonitoringService() {
        Intent serviceIntent = new Intent(this, MonitoringService.class);
        serviceIntent.putExtra("methodChannel", CHANNEL);
        startService(serviceIntent);
    }

    private void stopMonitoringService() {
        Intent serviceIntent = new Intent(this, MonitoringService.class);
        stopService(serviceIntent);
    }

    private List<Map<String, Object>> getSmsHistory() {
        List<Map<String, Object>> smsList = new ArrayList<>();
        ContentResolver contentResolver = getContentResolver();
        
        try {
            Cursor cursor = contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                new String[]{Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE, Telephony.Sms.TYPE},
                null,
                null,
                Telephony.Sms.DATE + " DESC"
            );

            if (cursor != null) {
                int count = 0;
                while (cursor.moveToNext() && count < 50) {
                    Map<String, Object> sms = new HashMap<>();
                    sms.put("sender", cursor.getString(cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)));
                    sms.put("body", cursor.getString(cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)));
                    
                    long dateMillis = cursor.getLong(cursor.getColumnIndexOrThrow(Telephony.Sms.DATE));
                    SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
                    sms.put("date", sdf.format(new Date(dateMillis)));
                    
                    int type = cursor.getInt(cursor.getColumnIndexOrThrow(Telephony.Sms.TYPE));
                    sms.put("type", type == Telephony.Sms.MESSAGE_TYPE_INBOX ? "RECEIVED" : "SENT");
                    
                    smsList.add(sms);
                    count++;
                }
                cursor.close();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        
        return smsList;
    }

    private List<Map<String, Object>> getCallHistory() {
        List<Map<String, Object>> callList = new ArrayList<>();
        ContentResolver contentResolver = getContentResolver();
        
        try {
            Cursor cursor = contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                new String[]{CallLog.Calls.NUMBER, CallLog.Calls.TYPE, CallLog.Calls.DATE, CallLog.Calls.DURATION},
                null,
                null,
                CallLog.Calls.DATE + " DESC"
            );

            if (cursor != null) {
                int count = 0;
                while (cursor.moveToNext() && count < 50) {
                    Map<String, Object> call = new HashMap<>();
                    call.put("number", cursor.getString(cursor.getColumnIndexOrThrow(CallLog.Calls.NUMBER)));
                    call.put("duration", cursor.getString(cursor.getColumnIndexOrThrow(CallLog.Calls.DURATION)));
                    
                    long dateMillis = cursor.getLong(cursor.getColumnIndexOrThrow(CallLog.Calls.DATE));
                    SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
                    call.put("date", sdf.format(new Date(dateMillis)));
                    
                    int type = cursor.getInt(cursor.getColumnIndexOrThrow(CallLog.Calls.TYPE));
                    String callType;
                    switch (type) {
                        case CallLog.Calls.INCOMING_TYPE:
                            callType = "INCOMING";
                            break;
                        case CallLog.Calls.OUTGOING_TYPE:
                            callType = "OUTGOING";
                            break;
                        case CallLog.Calls.MISSED_TYPE:
                            callType = "MISSED";
                            break;
                        default:
                            callType = "UNKNOWN";
                            break;
                    }
                    call.put("type", callType);
                    
                    callList.add(call);
                    count++;
                }
                cursor.close();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        
        return callList;
    }

    public void sendSmsToFlutter(Map<String, Object> smsData) {
        if (methodChannel != null) {
            methodChannel.invokeMethod("onSmsReceived", smsData);
        }
    }

    public void sendCallToFlutter(Map<String, Object> callData) {
        if (methodChannel != null) {
            methodChannel.invokeMethod("onCallReceived", callData);
        }
    }

    private List<Map<String, Object>> getContacts() {
        List<Map<String, Object>> contactsList = new ArrayList<>();
        ContentResolver contentResolver = getContentResolver();
        
        try {
            Cursor cursor = contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                new String[]{
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.TYPE
                },
                null,
                null,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
            );

            if (cursor != null) {
                int count = 0;
                while (cursor.moveToNext() && count < 100) {
                    Map<String, Object> contact = new HashMap<>();
                    String name = cursor.getString(cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME));
                    String number = cursor.getString(cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER));
                    int type = cursor.getInt(cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.TYPE));
                    
                    contact.put("name", name != null ? name : "Unknown");
                    contact.put("number", number != null ? number : "");
                    
                    String phoneType;
                    switch (type) {
                        case ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE:
                            phoneType = "Mobile";
                            break;
                        case ContactsContract.CommonDataKinds.Phone.TYPE_HOME:
                            phoneType = "Home";
                            break;
                        case ContactsContract.CommonDataKinds.Phone.TYPE_WORK:
                            phoneType = "Work";
                            break;
                        default:
                            phoneType = "Other";
                            break;
                    }
                    contact.put("type", phoneType);
                    
                    contactsList.add(contact);
                    count++;
                }
                cursor.close();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        
        return contactsList;
    }

    private List<String> getBlockedNumbers() {
        List<String> blockedNumbers = new ArrayList<>();
        
        // First try to get from system blocked numbers
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                boolean canBlock = BlockedNumberContract.canCurrentUserBlockNumbers(this);
                android.util.Log.d("MainActivity", "Can access blocked numbers: " + canBlock);
                
                // Try to read blocked numbers even if we can't block
                ContentResolver contentResolver = getContentResolver();
                
                Cursor cursor = contentResolver.query(
                    BlockedNumberContract.BlockedNumbers.CONTENT_URI,
                    new String[]{BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER},
                    null,
                    null,
                    null
                );
                
                if (cursor != null) {
                    android.util.Log.d("MainActivity", "Found " + cursor.getCount() + " system blocked numbers");
                    while (cursor.moveToNext()) {
                        String blockedNumber = cursor.getString(0);
                        if (blockedNumber != null) {
                            blockedNumbers.add(blockedNumber);
                            android.util.Log.d("MainActivity", "System blocked number: " + blockedNumber);
                        }
                    }
                    cursor.close();
                } else {
                    android.util.Log.w("MainActivity", "Cursor is null when querying system blocked numbers");
                }
            }
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "Error getting system blocked numbers: " + e.getMessage());
        }
        
        // Also get locally stored blocked numbers
        try {
            Set<String> localBlocked = getLocalBlockedNumbers();
            for (String number : localBlocked) {
                if (!blockedNumbers.contains(number)) {
                    blockedNumbers.add(number);
                }
            }
            android.util.Log.d("MainActivity", "Total blocked numbers (system + local): " + blockedNumbers.size());
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "Error getting local blocked numbers: " + e.getMessage());
        }
        
        return blockedNumbers;
    }

    private boolean blockNumber(String number) {
        boolean systemBlocked = false;
        boolean localBlocked = false;
        
        android.util.Log.d("MainActivity", "Attempting to block number: " + number);
        
        // Try to block using system BlockedNumberContract first
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                boolean canBlock = BlockedNumberContract.canCurrentUserBlockNumbers(this);
                android.util.Log.d("MainActivity", "Can use system blocking: " + canBlock);
                
                if (canBlock) {
                    ContentResolver contentResolver = getContentResolver();
                    
                    android.content.ContentValues values = new android.content.ContentValues();
                    values.put(BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER, number);
                    
                    Uri result = contentResolver.insert(BlockedNumberContract.BlockedNumbers.CONTENT_URI, values);
                    systemBlocked = (result != null);
                    android.util.Log.d("MainActivity", "System block result: " + systemBlocked + ", URI: " + result);
                } else {
                    android.util.Log.d("MainActivity", "System blocking not available - using local only");
                }
            }
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "Error with system blocking: " + e.getMessage());
        }
        
        // Always store locally for app tracking and call screening service
        try {
            localBlocked = addToLocalBlockedNumbers(number);
            android.util.Log.d("MainActivity", "Local block result: " + localBlocked);
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "Error with local blocking: " + e.getMessage());
        }
        
        // Return true if local blocking succeeded (we always want this to work)
        boolean finalResult = localBlocked;
        android.util.Log.d("MainActivity", "Final block result for " + number + ": " + finalResult + " (system: " + systemBlocked + ", local: " + localBlocked + ")");
        
        // If system blocking failed but local succeeded, still return true
        return finalResult;
    }

    private boolean unblockNumber(String number) {
        boolean systemUnblocked = false;
        boolean localUnblocked = false;
        
        // Try to unblock from system BlockedNumberContract first
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                boolean canBlock = BlockedNumberContract.canCurrentUserBlockNumbers(this);
                
                if (canBlock) {
                    ContentResolver contentResolver = getContentResolver();
                    
                    int deletedRows = contentResolver.delete(
                        BlockedNumberContract.BlockedNumbers.CONTENT_URI,
                        BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER + " = ?",
                        new String[]{number}
                    );
                    
                    systemUnblocked = deletedRows > 0;
                    android.util.Log.d("MainActivity", "System unblock deleted rows: " + deletedRows);
                }
            }
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "Error unblocking number from system: " + e.getMessage());
        }
        
        // Always try to remove from local storage
        try {
            localUnblocked = removeFromLocalBlockedNumbers(number);
            android.util.Log.d("MainActivity", "Local unblock result: " + localUnblocked);
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "Error unblocking number locally: " + e.getMessage());
        }
        
        // Return true if either system or local unblocking succeeded
        boolean result = systemUnblocked || localUnblocked;
        android.util.Log.d("MainActivity", "Final unblock result for " + number + ": " + result + " (system: " + systemUnblocked + ", local: " + localUnblocked + ")");
        return result;
    }

    private Map<String, Object> canBlockNumbers() {
        Map<String, Object> result = new HashMap<>();
        boolean systemBlocking = false;
        String message = "";
        
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                systemBlocking = BlockedNumberContract.canCurrentUserBlockNumbers(this);
                if (systemBlocking) {
                    message = "System-level call blocking is available";
                } else {
                    message = "System-level call blocking requires this app to be set as the default phone app. Using local blocking instead.";
                }
            } else {
                message = "System-level call blocking requires Android 7.0+. Using local blocking instead.";
            }
        } catch (Exception e) {
            message = "Error checking system blocking capabilities: " + e.getMessage();
        }
        
        result.put("systemBlocking", systemBlocking);
        result.put("localBlocking", true); // We always support local blocking
        result.put("message", message);
        
        android.util.Log.d("MainActivity", "Blocking capabilities - System: " + systemBlocking + ", Message: " + message);
        return result;
    }

    private boolean syncBlockedNumber(String number) {
        // This method adds a number to local storage for tracking
        // Use this when a number is blocked outside our app
        android.util.Log.d("MainActivity", "Syncing blocked number to local storage: " + number);
        return addToLocalBlockedNumbers(number);
    }

    private void requestCallScreeningRole(MethodChannel.Result result) {
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                RoleManager roleManager = (RoleManager) getSystemService(Context.ROLE_SERVICE);
                if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
                    Intent intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING);
                    startActivityForResult(intent, 2);
                    pendingResult = result;
                } else {
                    android.util.Log.e("MainActivity", "Call screening role not available on this device");
                    result.success(false);
                }
            } else {
                android.util.Log.e("MainActivity", "Call screening requires Android 10+, current API: " + android.os.Build.VERSION.SDK_INT);
                result.success(false);
            }
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "Error requesting call screening role: " + e.getMessage());
            result.success(false);
        }
    }
    
    private boolean isCallScreeningRoleHeld() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            RoleManager roleManager = (RoleManager) getSystemService(Context.ROLE_SERVICE);
            return roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING);
        }
        return false;
    }

    private Map<String, Object> testCallBlocking() {
        Map<String, Object> result = new HashMap<>();
        boolean callScreeningHeld = isCallScreeningRoleHeld();
        
        result.put("callScreeningRoleHeld", callScreeningHeld);
        result.put("androidVersion", android.os.Build.VERSION.SDK_INT);
        result.put("supportsCallScreening", android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q);
        
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            RoleManager roleManager = (RoleManager) getSystemService(Context.ROLE_SERVICE);
            if (roleManager != null) {
                result.put("callScreeningRoleAvailable", roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING));
            }
        }
        
        // Check if blocked numbers exist
        Set<String> blockedNumbers = getLocalBlockedNumbers();
        result.put("localBlockedCount", blockedNumbers.size());
        result.put("blockedNumbers", new ArrayList<>(blockedNumbers));
        
        android.util.Log.d("MainActivity", "Call blocking test results: " + result.toString());
        return result;
    }

    private void requestDialerRole(MethodChannel.Result result) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                RoleManager roleManager = (RoleManager) getSystemService(Context.ROLE_SERVICE);
                if (roleManager != null) {
                    boolean isDialerRoleAvailable = roleManager.isRoleAvailable(RoleManager.ROLE_DIALER);
                    boolean isDialerRoleHeld = roleManager.isRoleHeld(RoleManager.ROLE_DIALER);
                    
                    android.util.Log.d("MainActivity", "Dialer role available: " + isDialerRoleAvailable);
                    android.util.Log.d("MainActivity", "Dialer role held: " + isDialerRoleHeld);
                    
                    if (isDialerRoleAvailable && !isDialerRoleHeld) {
                        Intent roleIntent = roleManager.createRequestRoleIntent(RoleManager.ROLE_DIALER);
                        startActivityForResult(roleIntent, 3); // Use different request code
                        
                        // Store the result callback for later use
                        pendingDialerRoleResult = result;
                        android.util.Log.d("MainActivity", "Requesting dialer role...");
                        return;
                    } else if (isDialerRoleHeld) {
                        android.util.Log.d("MainActivity", "Dialer role already held");
                        result.success(true);
                        return;
                    }
                }
            }
            
            android.util.Log.d("MainActivity", "Dialer role not available on this device/API level");
            result.success(false);
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "Error requesting dialer role: " + e.getMessage());
            result.success(false);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        
        if (requestCode == 2 && pendingResult != null) {
            // Call screening role request result
            boolean granted = isCallScreeningRoleHeld();
            android.util.Log.d("MainActivity", "Call screening role result: " + granted);
            pendingResult.success(granted);
            pendingResult = null;
        } else if (requestCode == 3 && pendingDialerRoleResult != null) {
            // Dialer role request result
            boolean granted = false;
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                RoleManager roleManager = (RoleManager) getSystemService(Context.ROLE_SERVICE);
                if (roleManager != null) {
                    granted = roleManager.isRoleHeld(RoleManager.ROLE_DIALER);
                }
            }
            android.util.Log.d("MainActivity", "Dialer role result: " + granted);
            pendingDialerRoleResult.success(granted);
            pendingDialerRoleResult = null;
        }
    }

    // Helper methods for local blocked numbers storage
    private Set<String> getLocalBlockedNumbers() {
        try {
            SharedPreferences prefs = getSharedPreferences(BLOCKED_NUMBERS_PREFS, Context.MODE_PRIVATE);
            Set<String> numbers = prefs.getStringSet(BLOCKED_NUMBERS_KEY, new HashSet<>());
            // Create a new HashSet to avoid UnmodifiableSet issues
            return new HashSet<>(numbers != null ? numbers : new HashSet<>());
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "Error getting local blocked numbers: " + e.getMessage());
            return new HashSet<>();
        }
    }

    private void saveLocalBlockedNumbers(Set<String> blockedNumbers) {
        try {
            SharedPreferences prefs = getSharedPreferences(BLOCKED_NUMBERS_PREFS, Context.MODE_PRIVATE);
            SharedPreferences.Editor editor = prefs.edit();
            editor.putStringSet(BLOCKED_NUMBERS_KEY, new HashSet<>(blockedNumbers)); // Create new set to avoid reference issues
            boolean committed = editor.commit(); // Use commit for immediate save
            android.util.Log.d("MainActivity", "Saved local blocked numbers, commit result: " + committed + ", count: " + blockedNumbers.size());
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "Error saving local blocked numbers: " + e.getMessage());
        }
    }

    private boolean addToLocalBlockedNumbers(String number) {
        try {
            Set<String> blockedNumbers = new HashSet<>(getLocalBlockedNumbers());
            blockedNumbers.add(number); // Add the number (even if it already exists)
            saveLocalBlockedNumbers(blockedNumbers);
            android.util.Log.d("MainActivity", "Successfully added " + number + " to local blocked numbers");
            return true; // Always return true when successfully saved
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "Error adding to local blocked numbers: " + e.getMessage());
            return false;
        }
    }

    private boolean removeFromLocalBlockedNumbers(String number) {
        try {
            Set<String> blockedNumbers = new HashSet<>(getLocalBlockedNumbers());
            boolean removed = blockedNumbers.remove(number);
            saveLocalBlockedNumbers(blockedNumbers); // Save even if nothing was removed to ensure consistency
            android.util.Log.d("MainActivity", "Remove from local result for " + number + ": " + removed);
            return removed;
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "Error removing from local blocked numbers: " + e.getMessage());
            return false;
        }
    }
}
