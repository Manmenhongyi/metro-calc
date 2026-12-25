package com.mmhy.metrocalc;

import android.content.Intent;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.widget.TextViewCompat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private static final String KEY_ENGINE_STATE = "engine_state";

    private final CalculatorEngine engine = new CalculatorEngine();

    private MetroTile displayTile;
    private MetroTile expressionTile;
    private MetroTile equalsTile;
    private HistoryDrawer historyDrawer;
    private ListView historyList;
    private TextView historyEmpty;
    /** Raw (un-styled) history entries in display order, parallel to the adapter. */
    private final List<String> historyRaw = new ArrayList<>();
    private int touchSlop;
    private float pullStartY;
    private boolean trackingPull;
    private float swipeStartY;
    private boolean trackingSwipe;
    private boolean dismissingHistoryByKey;

    @SuppressWarnings("deprecation")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        InsetsHelper.apply(this, findViewById(R.id.root_container));

        if (savedInstanceState != null) {
            CalculatorEngine.State state = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
                    ? savedInstanceState.getSerializable(KEY_ENGINE_STATE, CalculatorEngine.State.class)
                    : (CalculatorEngine.State) savedInstanceState.getSerializable(KEY_ENGINE_STATE);
            engine.setState(state);
        }

        touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();

        displayTile = findViewById(R.id.tile_display);
        expressionTile = findViewById(R.id.tile_expression);
        equalsTile = findViewById(R.id.tile_equals);
        // AllCapsTransformationMethod strips Spans; keep superscript spans intact.
        displayTile.setAllCaps(false);
        expressionTile.setAllCaps(false);
        displayTile.setBreathing(true);
        // Auto-shrink the result font only if an extreme value still exceeds the width.
        int maxSp = Math.round(displayTile.getTextSize() / getResources().getDisplayMetrics().scaledDensity);
        TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(
                displayTile, 22, maxSp, 2, android.util.TypedValue.COMPLEX_UNIT_SP);

        setupHistoryDrawer();
        setupPullDownGesture();
        setupSettingsPage();
        setupHistoryPersistence();
        setupResultCopy();
        applyEqualsColor();

        bindTile(R.id.tile_0, () -> inputDigit("0"));
        bindTile(R.id.tile_1, () -> inputDigit("1"));
        bindTile(R.id.tile_2, () -> inputDigit("2"));
        bindTile(R.id.tile_3, () -> inputDigit("3"));
        bindTile(R.id.tile_4, () -> inputDigit("4"));
        bindTile(R.id.tile_5, () -> inputDigit("5"));
        bindTile(R.id.tile_6, () -> inputDigit("6"));
        bindTile(R.id.tile_7, () -> inputDigit("7"));
        bindTile(R.id.tile_8, () -> inputDigit("8"));
        bindTile(R.id.tile_9, () -> inputDigit("9"));
        bindTile(R.id.tile_dot, () -> {
            engine.inputDecimal();
            refresh(false);
        });

        bindTile(R.id.tile_add, () -> setOperator(CalculatorEngine.OP_ADD));
        bindTile(R.id.tile_sub, () -> setOperator(CalculatorEngine.OP_SUB));
        bindTile(R.id.tile_mul, () -> setOperator(CalculatorEngine.OP_MUL));
        bindTile(R.id.tile_div, () -> setOperator(CalculatorEngine.OP_DIV));
        bindTile(R.id.tile_power, () -> setOperator(CalculatorEngine.OP_POW));

        bindTile(R.id.tile_backspace, () -> {
            engine.backspace();
            refresh(false);
        });
        bindTile(R.id.tile_percent, () -> {
            engine.percent();
            refresh(false);
        });
        bindTile(R.id.tile_clear, () -> {
            engine.clear();
            refresh(true);
        });
        bindTile(R.id.tile_equals, () -> {
            engine.equals();
            refresh(true);
        });

        bindTile(R.id.tile_deg, () -> setAngleMode(CalculatorEngine.AngleMode.DEG));
        bindTile(R.id.tile_rad, () -> setAngleMode(CalculatorEngine.AngleMode.RAD));
        bindTile(R.id.tile_grad, () -> setAngleMode(CalculatorEngine.AngleMode.GRAD));

        bindTile(R.id.tile_sin, () -> unary(engine::sin));
        bindTile(R.id.tile_cos, () -> unary(engine::cos));
        bindTile(R.id.tile_tan, () -> unary(engine::tan));
        bindTile(R.id.tile_ln, () -> unary(engine::ln));
        bindTile(R.id.tile_log, () -> unary(engine::log));
        bindTile(R.id.tile_ten_x, () -> unary(engine::tenToX));
        bindTile(R.id.tile_sqrt, () -> unary(engine::sqrt));
        bindTile(R.id.tile_square, () -> unary(engine::square));
        bindTile(R.id.tile_factorial, () -> unary(engine::factorial));
        bindTile(R.id.tile_pi, () -> {
            engine.inputConstant(CalculatorEngine.CONST_PI);
            refresh(false);
        });
        bindTile(R.id.tile_e, () -> {
            engine.inputConstant(CalculatorEngine.CONST_E);
            refresh(false);
        });

        renderDisplay();
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyEqualsColor();
    }

    /** Loads persisted history on startup and stores new entries as they appear. */
    private void setupHistoryPersistence() {
        HistoryStore store = new HistoryStore(this);
        List<String> saved = store.loadAll();
        if (!saved.isEmpty()) {
            CalculatorEngine.State state = engine.getState();
            state.history = new ArrayList<>(saved);
            engine.setState(state);
        }
        engine.setOnHistoryChangedListener(store::append);
    }

    /** Applies the accent color (wallpaper or classic green) to every accent
     * element: equals key, wallpaper toggle, settings group labels and the
     * developer contact links. */
    private void applyEqualsColor() {
        int accent = ThemeHelper.resolveEqualsColor(this);
        if (equalsTile != null) {
            equalsTile.setBackgroundColor(accent);
        }
        MetroToggle wallpaperSwitch = findViewById(R.id.switch_wallpaper);
        if (wallpaperSwitch != null) {
            wallpaperSwitch.setAccentColor(accent);
        }
        int[] textAccentIds = {
                R.id.label_general, R.id.label_history, R.id.label_about,
                R.id.link_github, R.id.link_qq
        };
        for (int id : textAccentIds) {
            TextView view = findViewById(id);
            if (view != null) {
                view.setTextColor(accent);
            }
        }
    }

    /** WP8 pivot header: tapping a page title switches calc / settings with
     * a color-blend highlight on the titles and a directional page slide. */
    private void setupSettingsPage() {
        TextView pivotCalc = findViewById(R.id.pivot_calc);
        TextView pivotSettings = findViewById(R.id.pivot_settings);
        View pageCalc = findViewById(R.id.page_calc);
        View pageSettings = findViewById(R.id.page_settings);
        if (pivotCalc == null || pivotSettings == null || pageCalc == null || pageSettings == null) {
            return;
        }
        View.OnClickListener switcher = v -> {
            boolean showSettings = v == pivotSettings;
            boolean alreadyThere = showSettings
                    ? pageSettings.getVisibility() == View.VISIBLE
                    : pageSettings.getVisibility() != View.VISIBLE;
            if (alreadyThere) {
                return;
            }
            // Title highlight: colors blend over 160ms instead of snapping.
            int white = getColor(R.color.metro_white);
            int muted = getColor(R.color.metro_muted);
            animateTitleColor(pivotCalc, showSettings ? muted : white);
            animateTitleColor(pivotSettings, showSettings ? white : muted);
            // Directional slide: calc -> settings moves rightward (settings
            // enters from the right), settings -> calc moves back leftward.
            // Both pages stay laid out (hidden with INVISIBLE), so the first
            // switch slides smoothly instead of flashing in.
            View incoming = showSettings ? pageSettings : pageCalc;
            View outgoing = showSettings ? pageCalc : pageSettings;
            int dir = showSettings ? 1 : -1;
            incoming.setVisibility(View.VISIBLE);
            incoming.setTranslationX(dir * incoming.getWidth());
            incoming.animate().translationX(0f).setDuration(280)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator())
                    .start();
            outgoing.animate().translationX(-dir * outgoing.getWidth()).setDuration(280)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator())
                    .withEndAction(() -> {
                        // INVISIBLE keeps the page measured for the next slide.
                        outgoing.setVisibility(View.INVISIBLE);
                        outgoing.setTranslationX(0f);
                    })
                    .start();
        };
        pivotCalc.setOnClickListener(switcher);
        pivotSettings.setOnClickListener(switcher);

        View wallpaperRow = findViewById(R.id.row_wallpaper);
        View aboutRow = findViewById(R.id.row_about);
        MetroToggle wallpaperSwitch = findViewById(R.id.switch_wallpaper);

        // Metro tile press feedback: shrink on touch down, spring back on up.
        // The wallpaper toggle handles its own touches, so events landing on it
        // are passed through untouched instead of being consumed by the row.
        View.OnTouchListener tileTouch = (view, event) -> {
            if (view == wallpaperRow) {
                int[] pos = new int[2];
                wallpaperSwitch.getLocationOnScreen(pos);
                float x = event.getRawX() - pos[0];
                float y = event.getRawY() - pos[1];
                if (x >= 0 && y >= 0 && x < wallpaperSwitch.getWidth()
                        && y < wallpaperSwitch.getHeight()) {
                    wallpaperSwitch.dispatchTouchEvent(event);
                    return true;
                }
            }
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    view.animate().cancel();
                    view.animate().scaleX(0.97f).scaleY(0.97f).setDuration(80)
                            .setInterpolator(new android.view.animation.DecelerateInterpolator())
                            .start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    view.animate().cancel();
                    view.animate().scaleX(1f).scaleY(1f).setDuration(180)
                            .setInterpolator(new android.view.animation.OvershootInterpolator(1.1f))
                            .start();
                    if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                        view.performClick();
                    }
                    break;
            }
            return true;
        };
        wallpaperRow.setOnTouchListener(tileTouch);
        aboutRow.setOnTouchListener(tileTouch);

        wallpaperSwitch.setChecked(ThemeHelper.isWallpaperColorEnabled(this));
        wallpaperSwitch.setAccentColor(ThemeHelper.resolveEqualsColor(this));
        wallpaperSwitch.setOnCheckedChangeListener((toggle, isChecked) -> {
            ThemeHelper.setWallpaperColorEnabled(this, isChecked);
            // Fill color follows the equals key: wallpaper accent when on, classic green when off.
            toggle.setAccentColor(ThemeHelper.resolveEqualsColor(this));
            applyEqualsColor();
        });

        wallpaperRow.setOnClickListener(v -> wallpaperSwitch.toggle());
        aboutRow.setOnClickListener(v ->
                startActivity(new Intent(this, AboutActivity.class)));

        View clearHistoryRow = findViewById(R.id.row_clear_history);
        if (clearHistoryRow != null) {
            clearHistoryRow.setOnTouchListener(tileTouch);
            clearHistoryRow.setOnClickListener(v -> confirmClearHistory());
        }

        View developerRow = findViewById(R.id.row_developer);
        if (developerRow != null) {
            developerRow.setOnTouchListener(tileTouch);
            findViewById(R.id.link_github).setOnClickListener(v -> openUrl(
                    "https://github.com/Manmenhongyi"));
            // mqqapi deep link opens QQ's add-friend card directly; fall back
            // to the browser when QQ is not installed.
            findViewById(R.id.link_qq).setOnClickListener(v -> {
                Intent qq = new Intent(Intent.ACTION_VIEW,
                        android.net.Uri.parse("mqqapi://card/show_pslcard?src_type=internal"
                                + "&version=1&uin=3032531778&card_type=group&source=qrcode"));
                if (qq.resolveActivity(getPackageManager()) != null) {
                    startActivity(qq);
                } else {
                    openUrl("https://qm.qq.com/cgi-bin/qm/qr?uin=3032531778");
                }
            });
        }
    }

    private void openUrl(String url) {
        startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)));
    }

    /** Asks for confirmation, then wipes history from memory and database. */
    private void confirmClearHistory() {
        // The app uses a fixed dark Metro design; build the dialog on a dark
        // theme overlay so it stays dark (and legible) in system light mode.
        android.view.ContextThemeWrapper themedContext =
                new android.view.ContextThemeWrapper(this, R.style.MetroDialog);
        androidx.appcompat.app.AlertDialog dialog = new androidx.appcompat.app.AlertDialog.Builder(themedContext)
                .setTitle(getString(R.string.clear_history_dialog_title))
                .setMessage(getString(R.string.clear_history_dialog_message))
                .setPositiveButton(getString(R.string.clear_history_confirm), (d, which) -> {
                    CalculatorEngine.State state = engine.getState();
                    state.history = new ArrayList<>();
                    engine.setState(state);
                    HistoryStore store = new HistoryStore(this);
                    store.replaceAll(new ArrayList<>());
                })
                .setNegativeButton(getString(R.string.clear_history_cancel), null)
                .show();
        // Cancel in white, destructive Clear in red for the dark Metro theme.
        dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_NEGATIVE)
                .setTextColor(getColor(R.color.metro_white));
        dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                .setTextColor(getColor(R.color.metro_clear_red));
    }

    private void setupHistoryDrawer() {
        historyDrawer = findViewById(R.id.history_panel);
        historyList = findViewById(R.id.history_list);
        historyEmpty = findViewById(R.id.history_empty);
        findViewById(R.id.history_close).setOnClickListener(v -> hideHistory());
        // Tapping an entry restores that calculation on the pad and closes
        // the drawer. Use the raw (un-styled) entry text: MetroText.style()
        // converts superscript exponents to spans, so the adapter's display
        // text differs from the stored entry for scientific-notation results.
        historyList.setOnItemClickListener((parent, view, position, id) -> {
            String entry = position >= 0 && position < historyRaw.size()
                    ? historyRaw.get(position) : null;
            if (entry != null && engine.restoreFromHistory(entry)) {
                hideHistory();
                renderDisplay();
                expressionTile.pulseBreath();
            } else {
                hideHistory();
            }
        });
        historyDrawer.setDismissListener(() -> hideHistory());

        // System Back closes the history drawer instead of exiting the app.
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (historyDrawer.getVisibility() == View.VISIBLE) {
                    hideHistory();
                } else {
                    finish();
                }
            }
        });
    }

    private void setupPullDownGesture() {
        View.OnTouchListener gesture = (v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    pullStartY = event.getY();
                    trackingPull = true;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (trackingPull && event.getY() - pullStartY > touchSlop * 2) {
                        trackingPull = false;
                        showHistory();
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    trackingPull = false;
                    return true;
                default:
                    return true;
            }
        };
        // The entire upper computation area (expression + result + blank space)
        // responds to a downward swipe; pivot titles remain clickable.
        View displayArea = findViewById(R.id.display_area);
        if (displayArea != null) {
            displayArea.setOnTouchListener(gesture);
        } else {
            displayTile.setOnTouchListener(gesture);
            expressionTile.setOnTouchListener(gesture);
        }
    }

    /** Blends a pivot title from its current color to the target color. */
    private void animateTitleColor(TextView title, int targetColor) {
        android.animation.ValueAnimator animator = android.animation.ValueAnimator.ofInt(0, 255);
        final int fromColor = title.getCurrentTextColor();
        animator.setDuration(160);
        animator.addUpdateListener(a -> {
            float fraction = (Integer) a.getAnimatedValue() / 255f;
            title.setTextColor(androidx.core.graphics.ColorUtils.blendARGB(
                    fromColor, targetColor, fraction));
        });
        animator.start();
    }

    private boolean historyHiding = false;

    private void showHistory() {
        historyHiding = false;
        historyDrawer.clearAnimation();
        List<CharSequence> entries = new ArrayList<>();
        List<String> raw = engine.getHistory();
        historyRaw.clear();
        for (int i = raw.size() - 1; i >= 0; i--) {
            historyRaw.add(raw.get(i));
            entries.add(MetroText.style(raw.get(i)));
        }
        ArrayAdapter<CharSequence> adapter = new ArrayAdapter<>(this,
                R.layout.item_history, entries);
        historyList.setAdapter(adapter);
        historyEmpty.setVisibility(entries.isEmpty() ? View.VISIBLE : View.GONE);
        historyList.setVisibility(entries.isEmpty() ? View.GONE : View.VISIBLE);
        historyDrawer.setVisibility(View.VISIBLE);
        Animation slide = AnimationUtils.loadAnimation(this, R.anim.slide_down);
        historyDrawer.startAnimation(slide);
    }

    private void hideHistory() {
        if (historyDrawer.getVisibility() == View.GONE || historyHiding) {
            return;
        }
        historyHiding = true;
        historyDrawer.clearAnimation();
        Animation slide = AnimationUtils.loadAnimation(this, R.anim.slide_up);
        slide.setAnimationListener(new Animation.AnimationListener() {
            @Override
            public void onAnimationStart(Animation animation) {
            }

            @Override
            public void onAnimationEnd(Animation animation) {
                historyDrawer.setVisibility(View.GONE);
                historyHiding = false;
            }

            @Override
            public void onAnimationRepeat(Animation animation) {
            }
        });
        historyDrawer.startAnimation(slide);
    }

    /** 0.95 -> 1.0 press scale feedback on every interactive tile. */
    private void bindTile(int id, final Runnable action) {
        MetroTile tile = findViewById(id);
        if (tile == null) {
            return; // key not present in the current orientation layout
        }
        tile.setOnTouchListener((v, event) -> {
            MetroTile t = (MetroTile) v;
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    // Any calculator key dismisses the history drawer and returns
                    // to the pad; consume this press so no accidental input occurs.
                    dismissingHistoryByKey = historyDrawer.getVisibility() == View.VISIBLE;
                    if (dismissingHistoryByKey) {
                        hideHistory();
                    }
                    t.press();
                    return true;
                case MotionEvent.ACTION_UP:
                    t.release();
                    t.pulseBreath();
                    if (dismissingHistoryByKey) {
                        dismissingHistoryByKey = false;
                    } else if (isInside(t, event.getX(), event.getY())) {
                        action.run();
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    t.release();
                    dismissingHistoryByKey = false;
                    return true;
                default:
                    return true;
            }
        });
    }

    private static boolean isInside(View view, float x, float y) {
        return x >= 0 && x <= view.getWidth() && y >= 0 && y <= view.getHeight();
    }

    private void inputDigit(String digit) {
        engine.inputDigit(digit);
        refresh(false);
    }

    private void setOperator(String operator) {
        engine.setOperator(operator);
        refresh(false);
    }

    private void unary(Runnable operation) {
        operation.run();
        refresh(true);
    }

    private void setAngleMode(CalculatorEngine.AngleMode mode) {
        engine.setAngleMode(mode);
        String displayName = mode.name().charAt(0) + mode.name().substring(1).toLowerCase();
        expressionTile.setText(displayName + " mode");
        expressionTile.pulseBreath();
    }

    /**
     * Live preview values are shown dimmed and silently; pressing "=" commits
     * the confirmed result with the original 3D flip flash-in animation.
     */
    private void refresh(boolean confirmedAction) {
        expressionTile.setText(MetroText.style(engine.getExpression()));
        if (confirmedAction) {
            displayTile.setDimmed(false);
            displayTile.flip(() -> displayTile.setText(MetroText.style(engine.getDisplay())));
        } else {
            displayTile.setDimmed(!engine.isConfirmed());
            displayTile.setText(MetroText.style(engine.getDisplay()));
        }
        expressionTile.pulseBreath();
    }

    private void renderDisplay() {
        displayTile.setDimmed(!engine.isConfirmed());
        displayTile.setText(MetroText.style(engine.getDisplay()));
        String expression = engine.getExpression();
        expressionTile.setText(expression.isEmpty()
                ? getString(R.string.expression_hint) : MetroText.style(expression));
    }

    /** Long-press the result to copy its plain text to the clipboard. */
    private void setupResultCopy() {
        displayTile.setLongClickable(true);
        displayTile.setOnLongClickListener(v -> {
            String text = engine.getDisplay();
            if (text == null || text.isEmpty()) {
                return true;
            }
            android.content.ClipboardManager clipboard =
                    (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            clipboard.setPrimaryClip(android.content.ClipData.newPlainText(
                    getString(R.string.app_name), text));
            android.widget.Toast.makeText(this, R.string.result_copied,
                    android.widget.Toast.LENGTH_SHORT).show();
            return true;
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putSerializable(KEY_ENGINE_STATE, engine.getState());
    }
}
