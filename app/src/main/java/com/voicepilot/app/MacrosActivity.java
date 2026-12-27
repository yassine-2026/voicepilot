package com.voicepilot.app;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;

public class MacrosActivity extends Activity {

    private EditText etName, etSteps;
    private LinearLayout list;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_macros);
        etName = (EditText) findViewById(R.id.etName);
        etSteps = (EditText) findViewById(R.id.etSteps);
        list = (LinearLayout) findViewById(R.id.macroList);

        findViewById(R.id.btnAdd).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                addMacro();
            }
        });
        render();
    }

    private void addMacro() {
        String name = etName.getText().toString().trim();
        String stepsRaw = etSteps.getText().toString().trim();
        if (name.isEmpty()) {
            Toast.makeText(this, R.string.macro_name, Toast.LENGTH_SHORT).show();
            return;
        }
        if (stepsRaw.isEmpty()) {
            Toast.makeText(this, R.string.macro_steps, Toast.LENGTH_SHORT).show();
            return;
        }
        List<String> steps = new ArrayList<String>(Arrays.asList(stepsRaw.split("\\n")));
        Macros.save(name, steps);
        etName.setText("");
        etSteps.setText("");
        Toast.makeText(this, R.string.saved, Toast.LENGTH_SHORT).show();
        Tracker.log("حُفظ ماكرو: " + name);
        render();
    }

    private void render() {
        list.removeAllViews();
        LinkedHashMap<String, String> all = Macros.load();
        if (all.isEmpty()) {
            TextView t = new TextView(this);
            t.setText(R.string.no_macros);
            t.setTextColor(getColor(R.color.muted));
            t.setPadding(0, 12, 0, 12);
            list.addView(t);
            return;
        }
        for (final String name : all.keySet()) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundResource(R.drawable.bg_card);
            card.setPadding(dp(14), dp(12), dp(14), dp(12));
            LinearLayout.LayoutParams cpd = new LinearLayout.LayoutParams(-1, -2);
            cpd.topMargin = dp(8);
            card.setLayoutParams(cpd);

            TextView title = new TextView(this);
            title.setText(name);
            title.setTextColor(getColor(R.color.text));
            title.setTextSize(15f);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            card.addView(title);

            TextView steps = new TextView(this);
            List<String> st = Macros.steps(name);
            StringBuilder sb = new StringBuilder();
            for (String s : st) {
                if (sb.length() > 0) sb.append(" ← ");
                sb.append(s);
            }
            steps.setText(sb.toString());
            steps.setTextColor(getColor(R.color.muted));
            steps.setTextSize(12f);
            card.addView(steps);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
            rlp.topMargin = dp(8);
            row.setLayoutParams(rlp);

            TextView run = button(getString(R.string.run_macro), R.drawable.bg_btn_primary, 0xFF06121C);
            run.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    List<String> st2 = Macros.steps(name);
                    List<Cmd> cmds = new ArrayList<Cmd>();
                    for (String s : st2) cmds.addAll(Parser.parse(s));
                    Runner.submit(cmds, null);
                    Toast.makeText(MacrosActivity.this, "تشغيل: " + name, Toast.LENGTH_SHORT).show();
                }
            });
            row.addView(run);

            TextView del = button(getString(R.string.delete), R.drawable.bg_btn_ghost, 0xFFF0506E);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, dp(44));
            dlp.leftMargin = dp(8);
            dlp.weight = 1;
            del.setLayoutParams(dlp);
            del.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Macros.delete(name);
                    render();
                }
            });
            row.addView(del);
            card.addView(row);

            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    etName.setText(name);
                    List<String> st3 = Macros.steps(name);
                    StringBuilder sb2 = new StringBuilder();
                    for (String s : st3) {
                        if (sb2.length() > 0) sb2.append("\n");
                        sb2.append(s);
                    }
                    etSteps.setText(sb2.toString());
                }
            });

            list.addView(card);
        }
    }

    private TextView button(String label, int bg, int color) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(color);
        t.setTextSize(13f);
        t.setBackgroundResource(bg);
        t.setClickable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(44));
        lp.weight = 1;
        t.setLayoutParams(lp);
        return t;
    }

    private int dp(int v) {
        return Math.round(getResources().getDisplayMetrics().density * v);
    }
}
