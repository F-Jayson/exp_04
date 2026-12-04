package com.mobleapp.exp_04;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;

public class IntentToolboxActivity extends AppCompatActivity {
    private static final String WEB_ADDRESS = "https://developer.android.com/guide/components/intents-common";
    private static final String PHONE_NUMBER = "+12025550123";
    private static final String EMAIL_ADDRESS = "android-intent@example.com";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_intent_toolbox);
        SystemBarInsets.apply(getWindow(), findViewById(R.id.intent_toolbox));

        MaterialToolbar toolbar = findViewById(R.id.toolbox_toolbar);
        toolbar.setNavigationOnClickListener(view -> finish());
        findViewById(R.id.toolbox_open_web).setOnClickListener(view -> openWebPage());
        findViewById(R.id.toolbox_open_dialer).setOnClickListener(view -> openDialer());
        findViewById(R.id.toolbox_compose_sms).setOnClickListener(view -> composeSms());
        findViewById(R.id.toolbox_open_map).setOnClickListener(view -> openMap());
        findViewById(R.id.toolbox_compose_email).setOnClickListener(view -> composeEmail());
    }

    private void openWebPage() {
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(WEB_ADDRESS))
                .addCategory(Intent.CATEGORY_BROWSABLE);
        launch(intent);
    }

    private void openDialer() {
        launch(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", PHONE_NUMBER, null)));
    }

    private void composeSms() {
        Intent intent = new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", PHONE_NUMBER, null))
                .putExtra("sms_body", getString(R.string.toolbox_demo_sms));
        launch(intent);
    }

    private void openMap() {
        String query = Uri.encode(getString(R.string.toolbox_demo_map_query));
        launch(new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + query)));
    }

    private void composeEmail() {
        String subject = Uri.encode(getString(R.string.toolbox_demo_email_subject));
        String body = Uri.encode(getString(R.string.toolbox_demo_email_body));
        Uri mail = Uri.parse("mailto:" + EMAIL_ADDRESS + "?subject=" + subject + "&body=" + body);
        launch(new Intent(Intent.ACTION_SENDTO, mail));
    }

    private void launch(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException exception) {
            Toast.makeText(this, R.string.toolbox_action_unavailable, Toast.LENGTH_SHORT).show();
        }
    }
}
