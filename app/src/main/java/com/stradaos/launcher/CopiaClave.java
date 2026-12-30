package com.stradaos.launcher;

import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Fork: la página que pide la contraseña de una copia completa. Va arriba, para que el teclado de Android no la tape. */
final class CopiaClave {
    interface Done { void pass(char[] p); }

    private static final String LEAST = "Contraseña, mínimo 10 letras o números", AGAIN = "Escríbela otra vez";
    private final Main m;
    private final Aviso a;
    private final boolean twice;
    private final TextView[] label = new TextView[2];
    private final EditText[] field = new EditText[2];
    private TextView go;
    private String goName;
    private boolean shown, busy;

    /** twice: al escogerla se escribe dos veces. */
    CopiaClave(Main m, String title, String text, boolean twice) {
        this.m = m;
        this.twice = twice;
        a = new Aviso(m);
        a.say(title, text, true);
        LinearLayout row = new LinearLayout(m);
        box(row, 0, twice ? LEAST : "Contraseña");
        if (twice) box(row, 1, AGAIN);
        a.more(row);
    }

    private void box(LinearLayout row, final int i, String name) {
        LinearLayout c = new LinearLayout(m);
        c.setOrientation(LinearLayout.VERTICAL);
        label[i] = a.text(name, 14, Main.MUTED, false);
        label[i].setPadding(a.px(3), 0, 0, a.px(6));
        label[i].setOnTouchListener(new View.OnTouchListener() { public boolean onTouch(View v, android.view.MotionEvent e) {   // con el dedo; para la perilla basta el cuadro
            if (e.getAction() == android.view.MotionEvent.ACTION_UP && field[i].requestFocus()) keys(i);
            return true;
        } });
        c.addView(label[i]);
        FrameLayout f = new FrameLayout(m);
        final EditText e = field[i] = new EditText(m);
        e.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 18 * a.scale());
        e.setTextColor(Main.TEXT);
        e.setSingleLine(true);
        e.setPadding(a.px(16), 0, i == 0 ? a.px(104) : a.px(16), 0);
        e.setGravity(Gravity.CENTER_VERTICAL);
        e.setSaveEnabled(false);
        e.setContentDescription(I18n.t(name));
        e.setImeOptions((i == 0 && twice ? EditorInfo.IME_ACTION_NEXT : EditorInfo.IME_ACTION_DONE) | EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN);
        if (Main.SDK >= 26) e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        e.setOnFocusChangeListener(new View.OnFocusChangeListener() { public void onFocusChange(View v, boolean on) { edge(e, on); } });
        edge(e, false);
        f.addView(e, new FrameLayout.LayoutParams(-1, a.px(56)));
        c.addView(f);
        if (i == 0) {
            final TextView see = a.text("Mostrar", 15, Main.SOFT, true);
            see.setGravity(Gravity.CENTER);
            see.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { shown = !shown; see.setText(I18n.t(shown ? "Ocultar" : "Mostrar")); mask(); } });
            f.addView(see, new FrameLayout.LayoutParams(a.px(100), a.px(56), Gravity.RIGHT));
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.bottomMargin = a.px(18);
        if (i > 0) lp.leftMargin = a.px(12);
        row.addView(c, lp);
    }

    private void edge(EditText e, boolean on) {
        android.graphics.drawable.GradientDrawable g = m.round(Main.BG, 14);
        g.setStroke(Math.max(2, a.px(1.6f)), on ? Contrast.accentFill() : Main.LIGHT ? 0xFF8A93A1 : 0xFF6A7180);
        e.setBackground(g);
    }

    private void mask() {
        for (EditText e : field) if (e != null) {
            int at = e.getSelectionStart();
            e.setInputType(InputType.TYPE_CLASS_TEXT | (shown ? InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD : InputType.TYPE_TEXT_VARIATION_PASSWORD));
            e.setTypeface(android.graphics.Typeface.DEFAULT);
            e.setSelection(Math.max(0, Math.min(at, e.length())));
        }
    }

    void buttons(String name, final Done done, final Runnable cancel) {
        goName = name;
        go = a.button(name, true, new Runnable() { public void run() { send(done); } });
        a.button("Cancelar", false, new Runnable() { public void run() { keys(-1); wipe(); cancel.run(); } });
        for (int i = 0; i < 2; i++) if (field[i] != null && (i == 1 || !twice))
            field[i].setOnEditorActionListener(new TextView.OnEditorActionListener() { public boolean onEditorAction(TextView v, int act, android.view.KeyEvent k) {
                if (act != EditorInfo.IME_ACTION_DONE) return false;
                send(done);
                return true;
            } });
    }

    void show() {
        PrestadoPage.page(m, a, CopiaPage.WIDE, Main.C_SYS);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) a.getLayoutParams();
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lp.topMargin = a.px(12);
        a.setLayoutParams(lp);
        mask();
        field[0].requestFocus();
        keys(0);
    }

    boolean alive() { return !m.isFinishing() && a.getParent() != null && m.settingsView == a.getParent(); }

    private char[] typed(int i) {
        char[] c = new char[field[i].length()];
        TextUtils.getChars(field[i].getText(), 0, c.length, c, 0);
        return c;
    }

    private void send(Done done) {
        if (busy || !m.carLinks.copia.still()) return;
        char[] p = typed(0);
        if (twice) {
            say(0, LEAST, false);
            say(1, AGAIN, false);
            if (!CopiaCifra.longEnough(p)) { say(0, LEAST, true); field[0].requestFocus(); return; }
            if (!java.util.Arrays.equals(p, typed(1))) { say(1, "No coincide con la primera", true); field[1].requestFocus(); return; }
        } else if (p.length == 0) return;
        keys(-1);
        wipe();
        done.pass(p);
    }

    private void say(int i, String s, boolean bad) {
        label[i].setText(I18n.t(s));
        label[i].setTextColor(bad ? Contrast.amber() : Main.MUTED);
    }

    private void wipe() { for (EditText e : field) if (e != null) e.setText(""); }

    /** Los botones no se mueven: solo cambia lo que dice el primero. */
    void busy(String s) { busy = true; go.setText(I18n.t(s)); }

    void again(String why) {
        busy = false;
        go.setText(I18n.t(goName));
        say(0, why, true);
        field[0].requestFocus();
        keys(0);
    }

    /** Muestra el teclado para ese cuadro; con -1 lo esconde. */
    private void keys(final int i) {
        final InputMethodManager im = (InputMethodManager) m.getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
        if (im == null) return;
        if (i < 0) im.hideSoftInputFromWindow(a.getWindowToken(), 0);
        else a.postDelayed(new Runnable() { public void run() { if (alive()) im.showSoftInput(field[i], 0); } }, 250);
    }
}
