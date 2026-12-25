package com.mmhy.metrocalc;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

public class AboutActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_about);
        InsetsHelper.apply(this, findViewById(R.id.root_container));
        findViewById(R.id.button_back).setOnClickListener(v -> finish());
        // Version banner follows the same accent as the equals key / labels.
        findViewById(R.id.about_version_tile)
                .setBackgroundColor(ThemeHelper.resolveEqualsColor(this));
    }
}
