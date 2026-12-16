/*
 * GraphiumOS: a small dialog to type a new clipboard item. It is an activity, because the
 * keyboard cannot type into its own panel.
 */
package com.android.inputmethod.latin.panel;

import android.app.Activity;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;

public final class ClipEditActivity extends Activity {

    @Override
    protected void onCreate(final Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle("New clipboard item");
        final int pad = Math.round(16 * getResources().getDisplayMetrics().density);

        final EditText text = new EditText(this);
        text.setId(android.R.id.edit);
        text.setHint("Text to keep");
        text.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        text.setMinLines(2);
        text.setMaxLines(6);
        text.setGravity(Gravity.TOP | Gravity.START);

        final Button cancel = new Button(this, null, android.R.attr.borderlessButtonStyle);
        cancel.setText(android.R.string.cancel);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(final View v) { finish(); }
        });
        final Button save = new Button(this, null, android.R.attr.borderlessButtonStyle);
        save.setText(android.R.string.ok);
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(final View v) {
                // Added items are pinned, so they stay until deleted.
                ClipboardHistory.getInstance(ClipEditActivity.this)
                        .add(text.getText().toString(), true);
                finish();
            }
        });

        final LinearLayout buttons = new LinearLayout(this);
        buttons.setGravity(Gravity.END);
        buttons.addView(cancel);
        buttons.addView(save);

        final LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        root.addView(text, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        root.addView(buttons);
        setContentView(root);

        getWindow().setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
                | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        text.requestFocus();
    }
}
