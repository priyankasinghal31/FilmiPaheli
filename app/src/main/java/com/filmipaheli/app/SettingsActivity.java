package com.filmipaheli.app;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.os.LocaleListCompat;

/** Language (English or Hindi) and theme (system, light or dark). */
public class SettingsActivity extends AppCompatActivity {

    private SwitchCompat reminderSwitch;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        BottomNav.attach(this, BottomNav.SETTINGS);
        Edge.apply(this);
        Prefs prefs = Prefs.get(this);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        // ---- language ----
        RadioGroup lang = findViewById(R.id.langGroup);
        boolean hindi = "hi".equals(getResources().getConfiguration().getLocales().get(0).getLanguage());
        lang.check(hindi ? R.id.langHi : R.id.langEn);
        lang.setOnCheckedChangeListener((group, id) -> {
            String tag = id == R.id.langHi ? "hi" : "en";
            prefs.setLanguage(tag); // also used for background notification text
            // Saves the choice and restarts open screens in the new language.
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag));
        });

        // ---- sound, vibration, reminder ----
        SwitchCompat sound = findViewById(R.id.switchSound);
        sound.setChecked(prefs.soundOn());
        sound.setOnCheckedChangeListener((b, on) -> {
            prefs.setSoundOn(on);
            if (on) Feedback.get(this).tap();
        });

        SwitchCompat vibration = findViewById(R.id.switchVibration);
        vibration.setChecked(prefs.vibrateOn());
        vibration.setOnCheckedChangeListener((b, on) -> prefs.setVibrateOn(on));

        reminderSwitch = findViewById(R.id.switchReminder);
        // Shows ON only if reminders can really be shown, so it never says ON while Android blocks them.
        reminderSwitch.setChecked(prefs.reminderOn() && Reminder.permissionGranted(this));
        reminderSwitch.setOnCheckedChangeListener((b, on) -> {
            if (!on) {
                prefs.setReminderOn(false);
                Reminder.cancel(this);
            } else if (Reminder.permissionGranted(this)) {
                prefs.setReminderOn(true);
                Reminder.schedule(this);
            } else {
                askNotificationPermission(); // the answer arrives in onRequestPermissionsResult
            }
        });

        // ---- cloud save (Google Play Games) ----
        View cloud = findViewById(R.id.cloudSection);
        if (CloudSave.enabled(this)) {
            cloud.setVisibility(View.VISIBLE);
            TextView status = findViewById(R.id.cloudStatus);
            Button signIn = findViewById(R.id.btnCloud);
            Runnable show = () -> CloudSave.checkSignedIn(this, ok -> {
                status.setText(ok ? R.string.cloud_signed_in : R.string.cloud_signed_out);
                signIn.setVisibility(ok ? View.GONE : View.VISIBLE);
            });
            show.run();
            signIn.setOnClickListener(v -> CloudSave.signIn(this, ok -> {
                if (ok) {
                    CloudSave.sync(this, null);
                } else {
                    Toast.makeText(this, R.string.cloud_failed, Toast.LENGTH_SHORT).show();
                }
                show.run();
            }));
        }

        // ---- privacy policy ----
        findViewById(R.id.privacyLink).setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(getString(R.string.privacy_url))));
            } catch (ActivityNotFoundException ignored) {
                // No browser installed.
            }
        });

        // ---- theme ----
        RadioGroup theme = findViewById(R.id.themeGroup);
        switch (prefs.theme()) {
            case "light":
                theme.check(R.id.themeLight);
                break;
            case "dark":
                theme.check(R.id.themeDark);
                break;
            default:
                theme.check(R.id.themeSystem);
        }
        theme.setOnCheckedChangeListener((group, id) -> {
            prefs.setTheme(id == R.id.themeLight ? "light" : id == R.id.themeDark ? "dark" : "system");
            prefs.applyTheme(); // restarts open screens in the new theme
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (reminderSwitch == null) return;
        if (Reminder.permissionGranted(this)) {
            Prefs.get(this).setReminderOn(true);
            Reminder.schedule(this);
            reminderSwitch.setChecked(true);
        } else {
            reminderSwitch.setChecked(false);
            Toast.makeText(this, R.string.reminder_blocked, Toast.LENGTH_LONG).show();
        }
    }

    /** Android 13 and newer ask the player before showing notifications. */
    private void askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }
}
