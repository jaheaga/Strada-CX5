package com.stradaos.launcher;

import android.graphics.Bitmap;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Fork: la tarjeta del carro del tema Aauto con la foto y el velocímetro; con los datos del CX-5 va CarCardData. Parte del tema de vickoc911 (PR #142). */
final class AautoCar {
    private final Main m;

    AautoCar(Main m) { this.m = m; }

    /**
     * Tarjeta del carro: la foto de Ajustes → Tu vehículo a la izquierda (como en el tema clásico: marcador con el
     * ícono del carro si no hay foto, toca para ponerla, presión larga para el menú) y la velocidad a la derecha,
     * con el velocímetro que se elige en Ajustes → Tarjetas (digital, analógico o mixto).
     */
    void buildAautoCar(float x, float y, float w, float hh) {
        FrameLayout card = AautoCard.aautoCard(m, x, y, w, hh);
        // Fondo de la tarjeta: foto a todo lo ancho (tema oscuro: fondo_carro_b, claro: fondo_carro)
        Bitmap bgCar = m.asset(Main.LIGHT ? "aauto/fondo_carro.jpg" : "aauto/fondo_carro_b.jpg");
        if (bgCar != null && bgCar.getWidth() > 1) {
            ImageView bg = new ImageView(m);
            bg.setImageBitmap(bgCar);
            bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
            m.place(card, bg, 0, 0, w, hh);
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
                card.setClipToOutline(true);
            }
        }
        float p = 14;
        float gap = 8; // Separación entre el velocímetro y el auto
        int speedo = m.carSpeed ? m.prefs.getInt("speedo", 0) : 0;   // 0 digital, 1 analógico, 2 mixto
        m.carTv = m.tv(m.prefs.getString("car_name", "Mi vehículo"), 12, Main.MUTED, true);

        // ── Proporciones configurables del widget (40% velocímetro / 60% auto) ──
        float speedoRatio = 0.40f; // Cambia este valor para ajustar el porcentaje (ej: 0.40f = 40%)
        float innerW = w - 2 * p - (m.carSpeed ? gap : 0);

        float zw = m.carSpeed ? innerW * speedoRatio : 0;
        float pw = m.carSpeed ? innerW * (1f - speedoRatio) : (w - 2 * p);

        // Velocímetro a la izquierda (p) y foto del auto a la derecha (p + zw + gap)
        float zx = p, zy = p, zh = hh - 2 * p;
        float px = m.carSpeed ? (p + zw + gap) : p, py = p, ph = hh - 2 * p;

        Bitmap photo = CarPhoto.load(m);
        if (photo != null) {
            ImageView car = new ImageView(m);
            boolean cutout = false;
            try { cutout = CarPhoto.hasTransparency(photo); } catch (Throwable ignored) { }
            if (cutout) car.setImageBitmap(photo);
            else car.setImageBitmap(CarPhoto.cardCrop(photo, (int) (pw * m.s), (int) (ph * m.s), 12 * m.s));
            car.setScaleType(ImageView.ScaleType.FIT_CENTER);
            m.place(card, car, px, py, pw, ph);
            car.setOnLongClickListener(new View.OnLongClickListener() { public boolean onLongClick(View v) { m.carPhotoMenu(); return true; } });
        } else {
            LinearLayout ph2 = new LinearLayout(m);
            ph2.setOrientation(LinearLayout.VERTICAL);
            ph2.setGravity(Gravity.CENTER);
            ph2.setBackground(m.round(Aauto.soft(Main.LIGHT), 12));
            ImageView ic = m.icon("directions_car", 44);
            ic.setAlpha(0.35f);
            ph2.addView(ic, new LinearLayout.LayoutParams((int) (44 * m.s), (int) (44 * m.s)));
            if (pw > 110) {
                TextView t = m.tv("Toca para poner la foto de tu vehículo", 11, Main.MUTED, false);
                t.setSingleLine(false);
                t.setMaxLines(2);
                t.setGravity(Gravity.CENTER);
                t.setPadding((int) (8 * m.s), (int) (4 * m.s), (int) (8 * m.s), 0);
                ph2.addView(t, new LinearLayout.LayoutParams(-1, -2));
            }
            m.place(card, ph2, px, py, pw, ph);
            ph2.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { m.carPhotoPick(); } });
            ph2.setOnLongClickListener(new View.OnLongClickListener() { public boolean onLongClick(View v) { m.carPhotoMenu(); return true; } });
        }

        if (m.carSpeed) {
            m.gpsDot = new View(m);
            m.gpsDot.setBackground(m.round(Main.MUTED, 4));
            m.gpsTv = m.tv("GPS", 10, Main.MUTED, false);
            m.gpsTv.setPadding((int) (5 * m.s), 0, 0, 0);
            m.speedTv = m.tv("0", zw >= 105 ? 56 : 46, Main.TEXT, true);
            // Barra de mantenimiento de aceite abajo de la card (la misma barrita del inicio/Aurora), en
            // los tres modos (digital, analógico y mixto); se reserva su altura para que no choque con
            // el número ni con el aro
            float oilH = 34;
            float freeH = m.oilHome ? Math.max(20, zh + p - oilH) : zh;
            if (speedo > 0) {
                m.carGauge = new Gauge(m, m.s);
                m.carGauge.setColors(Main.RED, Main.TEXT, Main.SOFT);
                m.carGauge.setUnit(m.useMph());
                m.carGauge.setNumber(speedo == 2);
                m.carGauge.setCompact(true);
                float gr = zw / 2f * 0.97f, gh = Math.min(1.56f * gr + 2, freeH);
                m.place(card, m.carGauge, zx, zy + Math.max(0, (freeH - gh) / 2), zw, gh);
                LinearLayout g = new LinearLayout(m);
                g.setGravity(Gravity.CENTER);
                g.addView(m.gpsDot, new LinearLayout.LayoutParams((int) (7 * m.s), (int) (7 * m.s)));
                g.addView(m.gpsTv);
                m.gpsTv.setVisibility(View.GONE);
                m.place(card, g, zx, zy, 14, 14);
            } else {
                // digital: el punto y la etiqueta GPS van arriba a la izquierda del card; el número de
                // velocidad (más grande) y la unidad (km/h o mph) con el color de acento van centrados
                LinearLayout g = new LinearLayout(m);
                g.setGravity(Gravity.CENTER_VERTICAL);
                g.addView(m.gpsDot, new LinearLayout.LayoutParams((int) (7 * m.s), (int) (7 * m.s)));
                g.addView(m.gpsTv);
                m.placeWrap(card, g, zx, zy);
                LinearLayout zc = new LinearLayout(m);
                zc.setOrientation(LinearLayout.VERTICAL);
                zc.setGravity(Gravity.CENTER);
                zc.addView(m.speedTv, new LinearLayout.LayoutParams(-2, -2));
                TextView unit = m.tv(m.useMph() ? "mph" : "km/h", 12, Main.RED, true);
                unit.setPadding(0, (int) (3 * m.s), 0, 0);
                zc.addView(unit, new LinearLayout.LayoutParams(-2, -2));
                m.place(card, zc, zx, zy, zw, freeH);
            }
            if (m.oilHome) m.oilStrip(card, zx, hh - oilH, zw, oilH);
        }
    }
}
