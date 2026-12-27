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

    /** مزوّدات مجانية جاهزة: الاسم، العنوان، الموديل */
    private static final String[][] PRESETS = {
            {"Gemini — مجاني", "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions", "gemini-2.0-flash"},
            {"Groq — مجاني", "https://api.groq.com/openai/v1/chat/completions", "llama-3.3-70b-versatile"},
            {"OpenRouter — موديلات مجانية", "https://openrouter.ai/api/v1/chat/completions", "meta-llama/llama-3.3-70b-instruct:free"},
            {"Ollama على حاسوبك (بلا مفتاح)", "http://192.168.1.10:11434/v1/chat/completions", "llama3.1"},
            {"مخصص (أي خدمة متوافقة)", "", ""}
    };

    private Spinner spinner, spinnerProvider, spinnerSilence;
    private EditText etWake, etKey, etModel, etBase;
    private CheckBox cbTts, cbAi, cbBoot, cbOffline, cbMoney;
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
        spinnerProvider = (Spinner) findViewById(R.id.spinnerProvider);
        spinnerSilence = (Spinner) findViewById(R.id.spinnerSilence);
        String[] sil = {"ثانيتان", "3 ثوانٍ", "4 ثوانٍ (المستحسن)", "5 ثوانٍ", "6 ثوانٍ"};
        ArrayAdapter<String> sad = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, sil);
        sad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerSilence.setAdapter(sad);
        int cur = Prefs.num("silence_ms", 4000) / 1000;
        int sIdx = cur - 2;
        if (sIdx < 0) sIdx = 0;
        if (sIdx > 4) sIdx = 4;
        spinnerSilence.setSelection(sIdx);
        cbOffline = (CheckBox) findViewById(R.id.cbOffline);
        cbMoney = (CheckBox) findViewById(R.id.cbMoney);

        String[] labels = {getString(R.string.lang_ar), getString(R.string.lang_en), getString(R.string.lang_auto)};
        ArrayAdapter<String> ad = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, labels);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(ad);

        // مزوّدات الذكاء الاصطناعي
        String[] pNames = new String[PRESETS.length];
        for (int i = 0; i < PRESETS.length; i++) pNames[i] = PRESETS[i][0];
        ArrayAdapter<String> pad = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, pNames);
        pad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerProvider.setAdapter(pad);
        spinnerProvider.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            private boolean first = true;

            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int pos, long id) {
                if (first) { first = false; return; }
                if (pos >= 0 && pos < PRESETS.length - 1) {
                    etBase.setText(PRESETS[pos][1]);
                    etModel.setText(PRESETS[pos][2]);
                    if (pos == 0 || pos == 1 || pos == 2) cbAi.setChecked(true);
                }
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) { }
        });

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
        cbOffline.setChecked(Prefs.offline());
        cbMoney.setChecked(Prefs.money());
        sbRate.setProgress(Math.max(0, Math.min(20, Math.round((Prefs.rate() - 0.5f) / 0.05f))));

        findViewById(R.id.btnSave).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save();
            }
        });
    }

    private void save() {
        try {
            Prefs.setNum("silence_ms", (spinnerSilence.getSelectedItemPosition() + 2) * 1000);
        } catch (Throwable ignored) { }
        Prefs.set("lang", LANGS[Math.max(0, Math.min(LANGS.length - 1, spinner.getSelectedItemPosition()))]);
        Prefs.set("wake", etWake.getText().toString().trim());
        Prefs.set("ai_key", etKey.getText().toString().trim());
        Prefs.set("ai_model", etModel.getText().toString().trim());
        Prefs.set("ai_base", etBase.getText().toString().trim());
        Prefs.setBool("tts", cbTts.isChecked());
        Prefs.setBool("ai", cbAi.isChecked());
        Prefs.setBool("boot", cbBoot.isChecked());
        Prefs.setBool("offline", cbOffline.isChecked());
        Prefs.setBool("money", cbMoney.isChecked());
        Prefs.set("provider", String.valueOf(spinnerProvider.getSelectedItemPosition()));
        Prefs.setFlt("rate", 0.5f + sbRate.getProgress() * 0.05f);

        Speaker.stop();
        Speaker.init(this);
        Toast.makeText(this, R.string.saved, Toast.LENGTH_SHORT).show();
        Tracker.log("حُفظت الإعدادات");
        finish();
    }
}
