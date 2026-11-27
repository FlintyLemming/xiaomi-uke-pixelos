/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.uke.keyboardbacklight;

import android.app.Activity;
import android.app.Fragment;
import android.graphics.Insets;
import android.hardware.input.InputManager;
import android.os.Bundle;
import android.os.UserHandle;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public final class BacklightSettingsActivity extends Activity {
    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        if (getActionBar() != null) getActionBar().setDisplayHomeAsUpEnabled(true);
        if (state == null) {
            getFragmentManager().beginTransaction()
                    .replace(android.R.id.content, new BacklightFragment()).commit();
        }
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    public static final class BacklightFragment extends Fragment
            implements InputManager.InputDeviceListener {
        private static final int[] LEVELS = {0, 20, 60, 100};

        private InputManager mInput;
        private RadioGroup mChoices;
        private RadioButton[] mLevelButtons;
        private TextView mConnection;
        private final Runnable mLevelChanged = this::refresh;

        @Override
        public void onCreate(Bundle state) {
            super.onCreate(state);
            mInput = getActivity().getSystemService(InputManager.class);
        }

        @Override
        public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle state) {
            ScrollView scroll = new ScrollView(getActivity());
            scroll.setFillViewport(true);
            // The platform ActionBar forwards its height as a system inset in
            // edge-to-edge windows, including embedded Settings activities.
            scroll.setOnApplyWindowInsetsListener((view, insets) -> {
                Insets safe = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout());
                view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
                return WindowInsets.CONSUMED;
            });
            scroll.post(scroll::requestApplyInsets);
            LinearLayout content = new LinearLayout(getActivity());
            content.setOrientation(LinearLayout.VERTICAL);
            int padding = dp(24);
            content.setPadding(padding, padding, padding, padding);
            scroll.addView(content, new ScrollView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            TextView title = new TextView(getActivity());
            title.setText(R.string.brightness);
            title.setTextSize(20);
            title.setAccessibilityHeading(true);
            content.addView(title);

            // Keep all four choices in the view hierarchy, even when disabled.
            mChoices = new RadioGroup(getActivity());
            mChoices.setOrientation(RadioGroup.VERTICAL);
            mChoices.setSaveEnabled(false);
            mLevelButtons = new RadioButton[LEVELS.length];
            for (int i = 0; i < LEVELS.length; i++) {
                final int level = LEVELS[i];
                RadioButton button = new RadioButton(getActivity());
                button.setId(View.generateViewId());
                button.setText(BacklightController.levelLabel(getActivity(), level));
                button.setMinHeight(dp(48));
                button.setSaveEnabled(false);
                button.setOnClickListener(view -> selectLevel(level));
                mLevelButtons[i] = button;
                mChoices.addView(button, new RadioGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            content.addView(mChoices, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            mConnection = new TextView(getActivity());
            mConnection.setPadding(0, padding, 0, 0);
            content.addView(mConnection);
            TextView help = new TextView(getActivity());
            help.setText(R.string.help_text);
            help.setPadding(0, padding, 0, 0);
            content.addView(help);
            return scroll;
        }

        private int dp(int value) {
            return Math.round(value * getResources().getDisplayMetrics().density);
        }

        private void selectLevel(int level) {
            // Recheck at click time in case the keyboard was just disconnected.
            if (BacklightController.canControl(getActivity())) {
                try {
                    BacklightController.setLevel(getActivity(), level);
                } catch (RuntimeException error) {
                    Toast.makeText(getActivity(), R.string.change_failed, Toast.LENGTH_LONG).show();
                }
            }
            // Read back the saved value; restore the old choice if saving failed.
            refresh();
        }

        @Override
        public void onResume() {
            super.onResume();
            ((BacklightApplication) getActivity().getApplication()).publishCurrentAwake();
            BacklightController.addListener(mLevelChanged);
            if (mInput != null) mInput.registerInputDeviceListener(this, null);
            refresh();
        }

        @Override
        public void onPause() {
            BacklightController.removeListener(mLevelChanged);
            if (mInput != null) mInput.unregisterInputDeviceListener(this);
            super.onPause();
        }

        @Override
        public void onDestroyView() {
            mChoices = null;
            mLevelButtons = null;
            mConnection = null;
            super.onDestroyView();
        }

        private boolean keyboardPresent() {
            return BacklightController.keyboardPresent(getActivity());
        }

        private void refresh() {
            if (mChoices == null || mLevelButtons == null || mConnection == null) return;
            boolean owner = UserHandle.myUserId() == UserHandle.USER_SYSTEM;
            boolean connected = keyboardPresent();
            int savedLevel = BacklightController.getLevel();
            for (int i = 0; i < LEVELS.length; i++) {
                mLevelButtons[i].setEnabled(owner && connected);
                if (LEVELS[i] == savedLevel) mChoices.check(mLevelButtons[i].getId());
            }
            mConnection.setText(!owner ? R.string.owner_only
                    : connected ? R.string.connected : R.string.disconnected);
        }

        @Override public void onInputDeviceAdded(int id) { refresh(); }
        @Override public void onInputDeviceRemoved(int id) { refresh(); }
        @Override public void onInputDeviceChanged(int id) { refresh(); }
    }
}
