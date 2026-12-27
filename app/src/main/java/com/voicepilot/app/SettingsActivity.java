package com.voicepilot.app;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

public class SettingsActivity extends Activity {

    private static final String[] LANGS = {"ar", "en", "auto"};

    private Spinner spinner;
    private EditText etWake, etKey, etModel, etBase;
    private CheckBox cbTts, cbAi, cbBoot;
    private SeekBar sbRate;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_settings);

        spinner = (Spinner) findViewById(R.id.spinnerLang);
        etWake = (EditText) findViewById(R.id.etWake);
        etKey = (EditText) findViewById(R.id.etKey);
        etModel = (EditText) findViewById(R.id.etModel);
        etBase = (EditText) findViewById(R.id.etBase);
        cbTts = (CheckBox) findViewById(R.id.cbTts);
        cbAi = (CheckBox) findViewById(R.id.cbAi);
        cbBoot = (CheckBox) findViewById(R.id.cbBoot);
        sbRate = (SeekBar) findViewById(R.id.sbRate);

        String[] labels = {getString(R.string.lang_ar), getString(R.string.lang_en), getString(R.string.lang_auto)};
        ArrayAdapter<String> ad = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, labels);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(ad);

        String lang = Prefs.lang();
        int idx = 2;
        for (int i = 0; i < LANGS.length; i++) if (LANGS[i].equals(lang)) idx = i;
        spinner.setSelection(idx);

        etWake.setText(Prefs.wake());
        etKey.setText(Prefs.aiKey());
        etModel.setText(Prefs.aiModel());
        etBase.setText(Prefs.aiBase());
        cbTts.setChecked(Prefs.tts());
        cbAi.setChecked(Prefs.ai());
        cbBoot.setChecked(Prefs.boot());
        sbRate.setProgress(Math.max(0, Math.min(20, Math.round((Prefs.rate() - 0.5f) / 0.05f))));

        findViewById(R.id.btnSave).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save();
            }
        });
    }

    private void save() {
        Prefs.set("lang", LANGS[Math.max(0, Math.min(LANGS.length - 1, spinner.getSelectedItemPosition()))]);
        Prefs.set("wake", etWake.getText().toString().trim());
        Prefs.set("ai_key", etKey.getText().toString().trim());
        Prefs.set("ai_model", etModel.getText().toString().trim());
        Prefs.set("ai_base", etBase.getText().toString().trim());
        Prefs.setBool("tts", cbTts.isChecked());
        Prefs.setBool("ai", cbAi.isChecked());
        Prefs.setBool("boot", cbBoot.isChecked());
        Prefs.setFlt("rate", 0.5f + sbRate.getProgress() * 0.05f);

        Speaker.stop();
        Speaker.init(this);
        Toast.makeText(this, R.string.saved, Toast.LENGTH_SHORT).show();
        Tracker.log("حُفظت الإعدادات");
        finish();
    }
}
