package com.example.spy;

import android.content.Context;
import android.content.SharedPreferences;
import android.telecom.Call;
import android.telecom.CallScreeningService;
import android.util.Log;
import java.util.HashSet;
import java.util.Set;

public class SpyCallScreeningService extends CallScreeningService {
    private static final String TAG = "SpyCallScreeningService";
    private static final String BLOCKED_NUMBERS_PREFS = "blocked_numbers";
    private static final String BLOCKED_NUMBERS_KEY = "numbers";

    @Override
    public void onScreenCall(Call.Details callDetails) {
        String incomingNumber = null;
        
        if (callDetails.getHandle() != null) {
            incomingNumber = callDetails.getHandle().getSchemeSpecificPart();
        }
        
        Log.d(TAG, "Screening incoming call from: " + incomingNumber);
        
        if (incomingNumber != null && isNumberBlocked(incomingNumber)) {
            Log.d(TAG, "Blocking call from: " + incomingNumber);
            
            // Block the call
            CallResponse.Builder responseBuilder = new CallResponse.Builder();
            responseBuilder.setDisallowCall(true);
            responseBuilder.setRejectCall(true);
            responseBuilder.setSkipCallLog(false); // Still log the call
            responseBuilder.setSkipNotification(true); // Don't show notification
            
            respondToCall(callDetails, responseBuilder.build());
        } else {
            Log.d(TAG, "Allowing call from: " + incomingNumber);
            
            // Allow the call
            CallResponse.Builder responseBuilder = new CallResponse.Builder();
            responseBuilder.setDisallowCall(false);
            responseBuilder.setRejectCall(false);
            
            respondToCall(callDetails, responseBuilder.build());
        }
    }
    
    private boolean isNumberBlocked(String number) {
        try {
            Set<String> blockedNumbers = getLocalBlockedNumbers();
            
            // Check exact match
            if (blockedNumbers.contains(number)) {
                return true;
            }
            
            // Check if any blocked number is a substring of the incoming number
            // or vice versa (for different formatting)
            for (String blockedNumber : blockedNumbers) {
                if (number.contains(blockedNumber) || blockedNumber.contains(number)) {
                    return true;
                }
                
                // Remove non-digit characters and compare
                String cleanIncoming = number.replaceAll("[^\\d+]", "");
                String cleanBlocked = blockedNumber.replaceAll("[^\\d+]", "");
                
                if (cleanIncoming.equals(cleanBlocked)) {
                    return true;
                }
                
                // Check if the numbers match when ignoring country codes
                if (cleanIncoming.length() >= 10 && cleanBlocked.length() >= 10) {
                    String lastTenIncoming = cleanIncoming.substring(cleanIncoming.length() - 10);
                    String lastTenBlocked = cleanBlocked.substring(cleanBlocked.length() - 10);
                    
                    if (lastTenIncoming.equals(lastTenBlocked)) {
                        return true;
                    }
                }
            }
            
            return false;
        } catch (Exception e) {
            Log.e(TAG, "Error checking if number is blocked: " + e.getMessage());
            return false;
        }
    }
    
    private Set<String> getLocalBlockedNumbers() {
        try {
            SharedPreferences prefs = getSharedPreferences(BLOCKED_NUMBERS_PREFS, Context.MODE_PRIVATE);
            Set<String> numbers = prefs.getStringSet(BLOCKED_NUMBERS_KEY, new HashSet<>());
            return new HashSet<>(numbers != null ? numbers : new HashSet<>());
        } catch (Exception e) {
            Log.e(TAG, "Error getting local blocked numbers: " + e.getMessage());
            return new HashSet<>();
        }
    }
}