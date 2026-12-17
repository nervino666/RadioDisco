package it.tvbox.radiodisco;

import android.view.ActionMode;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.SearchEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

/**
 * Passa tutto alla finestra come prima, ma avvisa a ogni tasto o tocco: serve alle finestre (Generi,
 * Impostazioni, Equalizzatore…) per far ripartire il conto alla rovescia del ritorno alla radio in onda.
 */
final class InputWatcher implements Window.Callback {

    private final Window.Callback in;
    private final Runnable onInput;

    InputWatcher(Window.Callback in, Runnable onInput) {
        this.in = in;
        this.onInput = onInput;
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getAction() == KeyEvent.ACTION_DOWN) onInput.run();
        return in.dispatchKeyEvent(e);
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN || e.getActionMasked() == MotionEvent.ACTION_MOVE) onInput.run();
        return in.dispatchTouchEvent(e);
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e) { onInput.run(); return in.dispatchGenericMotionEvent(e); }
    @Override public boolean dispatchKeyShortcutEvent(KeyEvent e) { return in.dispatchKeyShortcutEvent(e); }
    @Override public boolean dispatchTrackballEvent(MotionEvent e) { return in.dispatchTrackballEvent(e); }
    @Override public boolean dispatchPopulateAccessibilityEvent(AccessibilityEvent e) { return in.dispatchPopulateAccessibilityEvent(e); }
    @Override public View onCreatePanelView(int f) { return in.onCreatePanelView(f); }
    @Override public boolean onCreatePanelMenu(int f, Menu m) { return in.onCreatePanelMenu(f, m); }
    @Override public boolean onPreparePanel(int f, View v, Menu m) { return in.onPreparePanel(f, v, m); }
    @Override public boolean onMenuOpened(int f, Menu m) { return in.onMenuOpened(f, m); }
    @Override public boolean onMenuItemSelected(int f, MenuItem i) { return in.onMenuItemSelected(f, i); }
    @Override public void onWindowAttributesChanged(WindowManager.LayoutParams a) { in.onWindowAttributesChanged(a); }
    @Override public void onContentChanged() { in.onContentChanged(); }
    @Override public void onWindowFocusChanged(boolean h) { in.onWindowFocusChanged(h); }
    @Override public void onAttachedToWindow() { in.onAttachedToWindow(); }
    @Override public void onDetachedFromWindow() { in.onDetachedFromWindow(); }
    @Override public void onPanelClosed(int f, Menu m) { in.onPanelClosed(f, m); }
    @Override public boolean onSearchRequested() { return in.onSearchRequested(); }
    @Override public boolean onSearchRequested(SearchEvent e) { return in.onSearchRequested(e); }
    @Override public ActionMode onWindowStartingActionMode(ActionMode.Callback c) { return in.onWindowStartingActionMode(c); }
    @Override public ActionMode onWindowStartingActionMode(ActionMode.Callback c, int t) { return in.onWindowStartingActionMode(c, t); }
    @Override public void onActionModeStarted(ActionMode m) { in.onActionModeStarted(m); }
    @Override public void onActionModeFinished(ActionMode m) { in.onActionModeFinished(m); }
}
