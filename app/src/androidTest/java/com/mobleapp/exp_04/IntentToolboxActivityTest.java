package com.mobleapp.exp_04;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.MailTo;
import android.provider.Settings;

import androidx.annotation.IdRes;
import androidx.annotation.StringRes;
import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class IntentToolboxActivityTest {
    private final Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
    private ActivityScenario<IntentToolboxActivity> scenario;

    @Before
    public void openToolbox() {
        scenario = ActivityScenario.launch(IntentToolboxActivity.class);
    }

    @After
    public void closeToolbox() {
        if (scenario != null) {
            scenario.close();
        }
    }

    @Test
    public void webAndMapOpenTheirDataWithTheViewAction() {
        Intent web = captureIntent(R.id.toolbox_open_web);
        assertEquals(Intent.ACTION_VIEW, web.getAction());
        assertTrue(web.hasCategory(Intent.CATEGORY_BROWSABLE));
        assertEquals("https://developer.android.com/guide/components/intents-common", web.getDataString());

        Intent map = captureIntent(R.id.toolbox_open_map);
        assertEquals(Intent.ACTION_VIEW, map.getAction());
        assertEquals("geo", map.getScheme());
        assertEquals("0,0?q=" + appString(R.string.toolbox_demo_map_query),
                map.getData().getSchemeSpecificPart());
    }

    @Test
    public void dialerAndSmsOpenEditableScreensWithTheSampleNumber() {
        Intent dial = captureIntent(R.id.toolbox_open_dialer);
        assertEquals(Intent.ACTION_DIAL, dial.getAction());
        assertEquals("tel", dial.getScheme());
        assertEquals("+12025550123", dial.getData().getSchemeSpecificPart());

        Intent sms = captureIntent(R.id.toolbox_compose_sms);
        assertEquals(Intent.ACTION_SENDTO, sms.getAction());
        assertEquals("smsto", sms.getScheme());
        assertEquals("+12025550123", sms.getData().getSchemeSpecificPart());
        assertEquals(appString(R.string.toolbox_demo_sms), sms.getStringExtra("sms_body"));
    }

    @Test
    public void emailOpensAComposerWithRecipientSubjectAndBody() {
        Intent email = captureIntent(R.id.toolbox_compose_email);
        assertEquals(Intent.ACTION_SENDTO, email.getAction());
        MailTo mail = MailTo.parse(email.getDataString());
        assertEquals("android-intent@example.com", mail.getTo());
        assertEquals(appString(R.string.toolbox_demo_email_subject), mail.getSubject());
        assertEquals(appString(R.string.toolbox_demo_email_body), mail.getBody());
    }

    @Test
    public void sharingUsesTheSystemChooserAndSettingsUsesItsMainAction() {
        Intent chooser = captureIntent(R.id.toolbox_share_text);
        assertEquals(Intent.ACTION_CHOOSER, chooser.getAction());
        Intent share = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent.class);
        assertNotNull(share);
        assertEquals(Intent.ACTION_SEND, share.getAction());
        assertEquals("text/plain", share.getType());
        assertEquals(appString(R.string.toolbox_demo_share_text), share.getStringExtra(Intent.EXTRA_TEXT));

        Intent settings = captureIntent(R.id.toolbox_open_settings);
        assertEquals(Settings.ACTION_SETTINGS, settings.getAction());
    }

    @Test
    public void missingHandlerLeavesTheToolboxUsable() {
        Instrumentation.ActivityMonitor unavailable = new Instrumentation.ActivityMonitor() {
            @Override
            public Instrumentation.ActivityResult onStartActivity(Intent intent) {
                assertEquals("geo", intent.getScheme());
                throw new ActivityNotFoundException();
            }
        };

        clickWithMonitor(R.id.toolbox_open_map, unavailable);
        assertEquals(Lifecycle.State.RESUMED, scenario.getState());
        assertEquals(Settings.ACTION_SETTINGS, captureIntent(R.id.toolbox_open_settings).getAction());
    }

    private Intent captureIntent(@IdRes int buttonId) {
        AtomicReference<Intent> captured = new AtomicReference<>();
        Instrumentation.ActivityMonitor monitor = new Instrumentation.ActivityMonitor() {
            @Override
            public Instrumentation.ActivityResult onStartActivity(Intent intent) {
                captured.set(new Intent(intent));
                return new Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null);
            }
        };

        clickWithMonitor(buttonId, monitor);
        Intent intent = captured.get();
        assertNotNull("The toolbox button did not launch an intent", intent);
        return intent;
    }

    private void clickWithMonitor(@IdRes int buttonId, Instrumentation.ActivityMonitor monitor) {
        instrumentation.addMonitor(monitor);
        try {
            scenario.onActivity(activity -> assertTrue(activity.findViewById(buttonId).performClick()));
        } finally {
            instrumentation.removeMonitor(monitor);
        }
    }

    private String appString(@StringRes int stringId) {
        return instrumentation.getTargetContext().getString(stringId);
    }
}
