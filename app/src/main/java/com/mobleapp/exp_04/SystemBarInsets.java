package com.mobleapp.exp_04;

import android.content.res.Configuration;
import android.view.View;
import android.view.Window;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

final class SystemBarInsets {
    private SystemBarInsets() {
    }

    static void apply(Window window, View content) {
        WindowCompat.enableEdgeToEdge(window);
        int nightMode = content.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        WindowCompat.getInsetsController(window, window.getDecorView())
                .setAppearanceLightStatusBars(nightMode != Configuration.UI_MODE_NIGHT_YES);

        ViewCompat.setOnApplyWindowInsetsListener(content, (view, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
    }
}
