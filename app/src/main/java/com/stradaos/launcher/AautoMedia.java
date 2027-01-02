package com.stradaos.launcher;

import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Fork: la tarjeta de música del tema Aauto, con sus dos estilos («aa_media_style»). Encima van la radio (RadioCard) y la fuente (SourcePicker). Viene del tema de vickoc911 (PR #142). */
final class AautoMedia {
    private final Main m;

    AautoMedia(Main m) { this.m = m; }

    /**
     * Tarjeta de música: la carátula ocupa toda la tarjeta (al fondo), la hora arriba a la izquierda, la canción y
     * el artista en grande sobre la parte oscurecida y, a todo el ancho, los botones anterior / reproducir / siguiente (pedido del
     * dueño, 1 ene. 2027). El avance va en la barra ondulada, entre el tiempo que lleva y lo que dura.
     * Deslizar a los lados cambia de canción; presión larga = diagnóstico.
     */
    void buildAautoMedia(float x, float y, float w, float hh) {
        final FrameLayout card = AautoCard.aautoCard(m, x, y, w, hh);
        final int style = m.prefs.getInt("aa_media_style", 0);
        final boolean full = style == 0;
        // con el disco y en modo claro, lo de encima se lee sobre el cristal de la tarjeta y no sobre la carátula: va con los colores del tema
        final boolean onGlass = !full && Main.LIGHT;
        // Asegura que el cover y el degradado respeten las esquinas redondeadas de la tarjeta (Aauto.R)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
            card.setClipToOutline(true);
        }

        // Estilo 2 + modo claro: la tarjeta usa el fondo del tema (sin cristal ni borde) para integrarse con el resto
        if (Main.LIGHT && style == 1) {
            card.setBackground(m.round(Aauto.base(Main.LIGHT), Aauto.R));
        }

        float p = 16;
        // ── Medidas y posiciones verticales desde abajo ──
        final float in = w - 2 * p, bh = 64, gap = 10, playW = in * 0.385f, sideW = (in - playW - 2 * gap) / 2f;   // botones a todo el ancho
        float by = hh - p - bh;
        float seekY = by - 27;
        float big = Math.max(1, Main.FONT), artistH = 22 * big, trackH = 28 * big;
        float artistY = seekY - 5 - artistH;
        float trackY = artistY - trackH;

        m.playerArt = new PlayerArt(m, m.s, m.asset("ic/music_note.png"));
        if (full) {
            // ── Estilo actual: carátula a todo lo ancho de la tarjeta ──
            m.playerArt.setFill(Main.LIGHT ? 0xFF3A3F47 : 0x26FFFFFF, Aauto.R * m.s);   // en claro iba de gris claro a negro de golpe
            m.place(card, m.playerArt, 0, 0, w, hh);
            View scrim = new View(m);
            scrim.setBackground(VeloCaratula.of(Aauto.R * m.s, trackY * m.s, m.s));
            m.place(card, scrim, 0, 0, w, hh);
            m.aautoVacio.build(card, scrim, w, trackY);
        } else {
            // ── Estilo 2: carátula en disco (como Sport Cockpit). Anclado abajo a la línea de los textos, crece hacia arriba y hacia los
            // lados (no hacia abajo); el borde superior se detiene justo debajo del botón de clima, casi tocándolo. Se añade antes que el
            // clima y el botón de estilo para que esos queden sobre él ──
            float d = Math.max(0, Math.min(w - 16, trackY - (m.noDock ? 8 : 8 + 48 + 8)));
            m.playerArt.setDisc(Main.LIGHT ? 0xFFE3E5E9 : 0xFF2A2B32, Main.RED);
            m.place(card, m.playerArt, (w - d) / 2f, trackY - d, d, d);
        }

        if (!m.noDock) weatherBtn(card, p);

        // ── Textos de canción y artista ──
        m.trackTv = m.tv("Nada sonando", 22, onGlass ? Main.TEXT : 0xFFF2F3F5, true);
        if (!onGlass) m.trackTv.setShadowLayer(3 * m.s, 0, 1 * m.s, 0xCC000000);
        m.trackTv.setSingleLine(true);
        m.trackTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        m.place(card, m.trackTv, p, trackY, in, trackH);

        m.artistTv = m.tv("Radio, Bluetooth o USB", 17.5f, full ? 0xFFE6E8EC : onGlass ? Main.MUTED : 0xFFB0B5BC, false);
        if (!onGlass) m.artistTv.setShadowLayer(3 * m.s, 0, 1 * m.s, 0xCC000000);
        m.artistTv.setSingleLine(true);
        m.artistTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        m.place(card, m.artistTv, p, artistY, in, artistH);

        m.sourceTv = m.tv("", 10, Main.MUTED, true);

        // ── Barra de progreso ondulada con el color de acento (RED) ──
        final float[] progressRef = new float[]{0f};
        final View squigglyBar = new View(m) {
            private final android.graphics.Paint pActive = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            private final android.graphics.Paint pTrack = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            private final android.graphics.Paint pThumb = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            private final android.graphics.Path wavePath = new android.graphics.Path();
            private float phase = 0f;

            {
                pActive.setStyle(android.graphics.Paint.Style.STROKE);
                pActive.setStrokeWidth(3.2f * m.s);
                pActive.setStrokeCap(android.graphics.Paint.Cap.ROUND);
                pActive.setColor(Main.RED); // Usa el color de acento dinámico

                pTrack.setStyle(android.graphics.Paint.Style.STROKE);
                pTrack.setStrokeWidth(2.5f * m.s);
                pTrack.setStrokeCap(android.graphics.Paint.Cap.ROUND);
                pTrack.setColor(onGlass ? 0x55000000 : 0x55FFFFFF);

                pThumb.setStyle(android.graphics.Paint.Style.FILL);
                pThumb.setColor(Main.RED); // Punto indicador con el color de acento dinámico
            }

            @Override
            protected void onDraw(android.graphics.Canvas canvas) {
                super.onDraw(canvas);
                float pad = 6 * m.s;
                float left = pad, right = getWidth() - pad;
                float cy = getHeight() / 2f;
                float splitX = left + (right - left) * Math.max(0f, Math.min(1f, progressRef[0]));

                if (splitX < right) {
                    canvas.drawLine(splitX, cy, right, cy, pTrack);
                }

                wavePath.reset();
                float amp = 3.2f * m.s;
                float freq = (float) (2 * Math.PI / (26f * m.s));
                for (float xx = left; xx <= splitX; xx += 2f) {
                    float yy = cy + (float) Math.sin((xx - left) * freq + phase) * amp;
                    if (xx == left) wavePath.moveTo(xx, yy);
                    else wavePath.lineTo(xx, yy);
                }
                canvas.drawPath(wavePath, pActive);
                canvas.drawCircle(splitX, cy, 4.8f * m.s, pThumb);

                if (m.playIc != null && m.playIc.getTag() != null && "pause".equals(m.playIc.getTag())) {
                    // fork: andando se queda quieta, para no llamar la atención
                    if (!(m.currentKmh() >= 5)) { phase -= 0.12f; postInvalidateDelayed(40); } else postInvalidateDelayed(1000);
                }
            }
        };
        m.place(card, squigglyBar, p - 6, seekY, in + 12, 16);

        if (full) m.radioCard.aaRadioBuild(card, w, hh, p);   // fork: encima de la carátula y debajo de los botones

        // El tiempo que lleva y lo que dura, a los lados de la barra
        m.timePosTv = m.tv("", 12, onGlass ? Main.MUTED : 0xFFD5D8DD, false);
        m.timePosTv.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        m.place(card, m.timePosTv, p, seekY - 4, in, 24);

        final TextView timeDurTv = m.tv("", 12, onGlass ? Main.MUTED : 0xFFD5D8DD, false);
        timeDurTv.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        m.place(card, timeDurTv, p, seekY - 4, in, 24);

        m.timePosTv.addTextChangedListener(new android.text.TextWatcher() {
            private boolean self = false;
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(android.text.Editable e) {
                if (self) return;
                String txt = e.toString().trim();
                boolean known = txt.contains("/");
                squigglyBar.setVisibility(known ? View.VISIBLE : View.INVISIBLE);   // fork: sin tiempo (la radio) no se dibuja un avance inventado
                if (!known) timeDurTv.setText("");
                if (known) {
                    String[] parts = txt.split("/");
                    String curStr = parts[0].trim();
                    String durStr = parts[1].trim();
                    timeDurTv.setText(durStr);
                    self = true;
                    e.replace(0, e.length(), curStr);
                    self = false;
                    between(squigglyBar, m.timePosTv, timeDurTv, p, in);

                    long curSec = parseSec(curStr), durSec = parseSec(durStr);
                    if (durSec > 0) progressRef[0] = (float) curSec / durSec;
                    squigglyBar.invalidate();
                }
            }
            private long parseSec(String t) {
                try {
                    String[] p = t.split(":");
                    return p.length == 2 ? Long.parseLong(p[0]) * 60 + Long.parseLong(p[1]) : 0;
                } catch (Exception ex) { return 0; }
            }
        });

        // ── Controles inferiores semitransparentes ──
        // 1. Botón Anterior
        FrameLayout prev = new FrameLayout(m);
        GradientDrawable prevBg = m.round(0x70808896, 16);
        prevBg.setStroke(Math.max(1, (int) m.s), 0x3AFFFFFF);
        prev.setBackground(prevBg);
        ImageView prevIv = m.icon("skip_previous", 36);
        prevIv.setColorFilter(onGlass ? Main.ICON : 0xFFE0E2E6);
        FrameLayout.LayoutParams prevLp = new FrameLayout.LayoutParams((int) (36 * m.s), (int) (36 * m.s));
        prevLp.gravity = Gravity.CENTER;
        prev.addView(prevIv, prevLp);
        m.place(card, prev, p, by, sideW, bh);

        // 2. Botón Play/Pause, sólido y el más ancho: lo que más resalta de la tarjeta
        int playBg = Main.LIGHT && style == 1 ? 0xFF14161B : 0xFFFFFFFF;
        FrameLayout play = new FrameLayout(m);
        play.setBackground(m.round(playBg, bh / 2f));
        m.playIc = m.icon("play_arrow", 45);
        m.playIc.setColorFilter(playBg == 0xFFFFFFFF ? 0xFF14161B : 0xFFFFFFFF);
        play.addView(m.playIc, BarraColor.center((int) (45 * m.s)));
        m.place(card, play, p + sideW + gap, by, playW, bh);

        // 3. Botón Siguiente
        FrameLayout next = new FrameLayout(m);
        GradientDrawable nextBg = m.round(0x70808896, 16);
        nextBg.setStroke(Math.max(1, (int) m.s), 0x3AFFFFFF);
        next.setBackground(nextBg);
        ImageView nextIv = m.icon("skip_next", 36);
        nextIv.setColorFilter(onGlass ? Main.ICON : 0xFFE0E2E6);
        FrameLayout.LayoutParams nextLp = new FrameLayout.LayoutParams((int) (36 * m.s), (int) (36 * m.s));
        nextLp.gravity = Gravity.CENTER;
        next.addView(nextIv, nextLp);
        m.place(card, next, w - p - sideW, by, sideW, bh);

        // ── Eventos de clic y gestos ──
        final View.OnClickListener goPrev = m.mediaClick(KeyEvent.KEYCODE_MEDIA_PREVIOUS);
        final View.OnClickListener goNext = m.mediaClick(KeyEvent.KEYCODE_MEDIA_NEXT);
        prev.setContentDescription(I18n.t("Anterior"));
        play.setContentDescription(I18n.t("Reproducir o pausar"));
        next.setContentDescription(I18n.t("Siguiente"));
        prev.setOnClickListener(goPrev);
        play.setOnClickListener(m.mediaClick(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE));
        next.setOnClickListener(goNext);

        card.setOnTouchListener(new View.OnTouchListener() {
            float x0t, y0t;
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { x0t = e.getX(); y0t = e.getY(); return false; }
                if (e.getActionMasked() != MotionEvent.ACTION_UP) return false;
                float dx = e.getX() - x0t, dy = e.getY() - y0t;
                if (Math.abs(dx) < 50 * m.s || Math.abs(dx) < 2 * Math.abs(dy)) return false;
                MotionEvent c = MotionEvent.obtain(e);
                c.setAction(MotionEvent.ACTION_CANCEL);
                v.onTouchEvent(c);
                c.recycle();
                (dx < 0 ? goNext : goPrev).onClick(v);
                return true;
            }
        });
        card.setOnLongClickListener(new View.OnLongClickListener() { public boolean onLongClick(View v) { m.showPlayerDiag(); return true; } });
        card.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { m.openMusicApp(); } });
        m.sourcePicker.aaSrcBuild(card, p);
        m.aautoVacio.buttons(full, prev, prevIv, play, next, nextIv);
        m.renderTrack();
    }

    /** La barra del avance, entre los dos tiempos: con letra grande o una canción de más de una hora ocupan más. Solo se mueve si no cabe o si sobra mucho. */
    private void between(View bar, TextView pos, TextView dur, float p, float in) {
        float wide = Math.max(pos.getPaint().measureText(pos.getText().toString()), dur.getPaint().measureText(dur.getText().toString()));
        int at = (int) (p * m.s) + (int) (Math.ceil(wide / (10 * m.s)) * 10 * m.s) + (int) (4 * m.s);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) bar.getLayoutParams();
        if (lp.leftMargin == at) return;
        lp.leftMargin = at;
        lp.width = Math.max(0, (int) ((2 * p + in) * m.s) - 2 * at);
        bar.setLayoutParams(lp);
    }

    /**
     * Clima en la esquina superior izquierda (sustituye a la hora): mismo estilo que el botón play
     * (aro exterior + interior con degradado) pero sin el glow de acento y como botón normal con las
     * esquinas redondeadas al máximo (radio = mitad de la altura, NO elipse). El ícono, la temperatura
     * y el estado van en horizontal y el botón crece según los datos. Al tocarlo, todo el clima
     * (como en Sport Cockpit)
     */
    private void weatherBtn(FrameLayout card, float p) {
        m.timeTv = m.tv("", 15, 0xFFF2F3F5, true);   // no se muestra: updateClock la necesita no-null (la hora la sustituye el clima)
        float wxH = 48;
        int wxInset = 2;   // grosor del aro exterior: 2 px
        FrameLayout wxBtn = new FrameLayout(m);
        GradientDrawable wxBg = m.round(0x66181A1E, wxH / 2f);
        wxBtn.setBackground(wxBg);
        FrameLayout wxIn = new FrameLayout(m);
        GradientDrawable wxInBg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            Main.LIGHT ? new int[]{0xE64A505A, 0xE63A3E44} : new int[]{0xAA767e8f, 0x883A3E44});
        wxInBg.setCornerRadius((wxH * m.s) / 2f - wxInset);
        wxInBg.setStroke(Math.max(1, (int) m.s), 0x33FFFFFF);
        wxIn.setBackground(wxInBg);
        LinearLayout wxc = new LinearLayout(m);
        wxc.setOrientation(LinearLayout.HORIZONTAL);
        wxc.setGravity(Gravity.CENTER_VERTICAL);
        wxc.setPadding((int) (14 * m.s), 0, (int) (14 * m.s), 0);
        m.aautoWx.aaWxIc = m.icon("cloud", 22);
        m.aautoWx.aaWxIc.clearColorFilter();   // siempre con su aspecto de tema oscuro (sin el tint del tema claro)
        wxc.addView(m.aautoWx.aaWxIc, new LinearLayout.LayoutParams((int) (22 * m.s), (int) (22 * m.s)));
        m.aautoWx.aaWxTemp = m.tv("--°", 15, 0xFFF2F3F5, true);
        m.aautoWx.aaWxTemp.setSingleLine(true);
        LinearLayout.LayoutParams wxtLp = new LinearLayout.LayoutParams(-2, -2);
        wxtLp.leftMargin = (int) (8 * m.s);
        wxc.addView(m.aautoWx.aaWxTemp, wxtLp);
        m.aautoWx.aaWxDesc = m.tv(I18n.t("Clima"), 12, 0xFFE6E8EC, false);
        m.aautoWx.aaWxDesc.setSingleLine(true);
        m.aautoWx.aaWxDesc.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams wxdLp = new LinearLayout.LayoutParams(-2, -2);
        wxdLp.leftMargin = (int) (8 * m.s);
        wxc.addView(m.aautoWx.aaWxDesc, wxdLp);
        FrameLayout.LayoutParams wxInLp = new FrameLayout.LayoutParams(-2, (int) (wxH * m.s) - wxInset * 2);
        wxInLp.gravity = Gravity.CENTER;
        wxInLp.setMargins(wxInset, wxInset, wxInset, wxInset);   // deja ver el aro oscuro (como el play)
        wxBtn.addView(wxIn, wxInLp);
        FrameLayout.LayoutParams wxcLp = new FrameLayout.LayoutParams(-2, -2);
        wxcLp.gravity = Gravity.CENTER;
        wxIn.addView(wxc, wxcLp);
        m.placeWrap(card, wxBtn, p, 8);
        m.aautoWx.aaWxBtn = wxBtn;
        if (m.winShown) wxBtn.setVisibility(View.GONE);
        wxBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { m.showWeatherDetail(); } });
        m.renderAautoWx();
    }
}
