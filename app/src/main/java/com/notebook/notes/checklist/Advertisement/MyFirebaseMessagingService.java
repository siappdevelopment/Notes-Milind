package com.notebook.notes.checklist.Advertisement;

import android.content.Context;
import android.content.Intent;
import android.util.Log;

import androidx.annotation.NonNull;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import com.notebook.notes.checklist.R;
import com.notebook.notes.checklist.di.GlobalApp;


import java.util.Map;

public class MyFirebaseMessagingService extends FirebaseMessagingService {

    @Override
    public void onMessageReceived(@NonNull RemoteMessage remoteMessage) {
        Log.d("MyFCMService", "onMessageReceived: from " + remoteMessage.getFrom());
        // Message handling is moved to handleIntent.
    }

    @Override
    public void onNewToken(@NonNull String token) {
        Log.d("MyFCMService", "onNewToken: " + token);
        sendRegistrationToServer(token);
    }

    private void sendRegistrationToServer(String token) {
        Log.d("MyFCMService", "sendRegistrationToServer: " + token);
    }
}
