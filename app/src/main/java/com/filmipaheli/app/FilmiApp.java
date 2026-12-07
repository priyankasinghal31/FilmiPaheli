package com.filmipaheli.app;

import android.app.Application;

public class FilmiApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        Prefs.get(this).applyTheme();
        Reminder.ensureChannel(this);
        if (Prefs.get(this).reminderOn()) Reminder.schedule(this);
        RemoteContent.refreshInBackground(this);
        CloudSave.init(this);
        AdManager.get(this).init();
    }
}
