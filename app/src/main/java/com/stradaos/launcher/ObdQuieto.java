package com.stradaos.launcher;

import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;

/**
 * Fork: el escáner sigue contestando, pero repite lo de antes. Visto en el CX-5 el 29 dic. 2026: 14 minutos después de apagar el
 * motor seguía diciendo 603 rpm, 13,5 V y 29 % de carga, y avisaba de un aire de admisión que ya no se medía. Lo repite el
 * escáner o el carro, no StradaAuto: con la app recién instalada y el escáner reconectado volvió a decir lo mismo.
 *
 * Con el motor en marcha, las revoluciones (de a 0,25), la carga, el flujo de aire, el avance o el tiempo de marcha nunca se quedan
 * todos iguales, byte por byte, ni en el mínimo más parejo: basta que uno cambie. Solo se juzga si las respuestas dicen que el
 * motor anda: con el contacto puesto y el motor apagado (0 rpm) lo normal es que nada cambie.
 */
final class ObdQuieto {
    /** Los que se miran: mientras el motor anda, cualquiera que cambie basta para saber que son de verdad. */
    private static final int[] WATCH = {0x04, 0x05, 0x06, 0x0B, 0x0C, 0x0D, 0x0E, 0x0F, 0x10, 0x11, 0x14, 0x15, 0x1F, 0x42, 0x43, 0x5E};
    /** Los que no se quedan quietos con el motor en marcha: tienen que repetirse por lo menos tres, contando las revoluciones. */
    private static final int[] LIVELY = {0x04, 0x0B, 0x0C, 0x0E, 0x10, 0x14, 0x1F, 0x43, 0x5E};
    private static final int RPM = 0x0C, RPM_TIMES = 12, OTHER_TIMES = 3, KINDS = 3;
    static final long FOR = 30000;
    /** Una sola reconexión, por si es un escáner trabado. En el CX-5 no sirvió: reiniciado y todo, volvió a decir lo mismo. */
    private static final long RETRY = 30000;

    private static final class Seen {
        byte[] raw;
        int times;       // veces seguidas con la misma respuesta
        long at;
    }
    private final Map<Integer, Seen> seen = new TreeMap<Integer, Seen>();
    /** Congelado: cuándo cambió cada uno por última vez. */
    private final Map<Integer, Long> woke = new TreeMap<Integer, Long>();
    /** Congelado: cuántas veces ha cambiado cada uno. */
    private final Map<Integer, Integer> turns = new TreeMap<Integer, Integer>();
    /** Los cambios tienen que venir juntos: con el escáner congelado hay una vuelta cada 2 s. */
    private static final long TOGETHER = 10000;
    private long changedAt, since;
    private boolean retried;
    private volatile boolean on;

    boolean on() { return on; }

    private static boolean in(int[] list, int pid) { for (int p : list) if (p == pid) return true; return false; }

    /** Una respuesta del carro, tal como llegó. */
    synchronized void feed(int pid, byte[] raw, long now) {
        if (raw == null || !in(WATCH, pid)) return;
        Seen s = seen.get(pid);
        if (s == null) { seen.put(pid, s = new Seen()); if (changedAt == 0) changedAt = now; }
        // un rato sin respuestas no es lo mismo que respuestas repetidas
        else if (!on && now - s.at > FOR) { restart(now); seen.put(pid, s = new Seen()); }
        s.at = now;
        if (s.raw != null && Arrays.equals(s.raw, raw)) { s.times++; return; }
        boolean first = s.raw == null;
        s.raw = raw.clone();
        s.times = 1;
        if (first) return;
        if (on) {
            Integer n = turns.get(pid);
            turns.put(pid, n == null ? 1 : n + 1);
            woke.put(pid, now);
            return;
        }
        changedAt = now;
        for (Seen x : seen.values()) x.times = Math.min(x.times, 1);
    }

    /** true si acaba de cambiar: quedó congelado o volvió a andar. */
    synchronized boolean check(long now) {
        if (on) {
            // uno solo distinto puede ser una respuesta dañada: las revoluciones y algo más, casi a la vez
            Long r = woke.get(RPM);
            boolean other = false;
            for (Map.Entry<Integer, Long> e : woke.entrySet()) if (e.getKey() != RPM && r != null && Math.abs(e.getValue() - r) <= TOGETHER) other = true;
            if (!other && !withoutRpm(now)) return false;
            restart(now);
            return true;
        }
        Seen r = seen.get(RPM);
        if (r == null || changedAt == 0 || now - changedAt < FOR || r.times < RPM_TIMES || r.raw.length < 2) return false;
        if (((r.raw[0] & 0xFF) * 256 + (r.raw[1] & 0xFF)) / 4 <= 400) return false;
        int kinds = 0;
        for (int pid : LIVELY) { Seen s = seen.get(pid); if (s != null && s.times >= (pid == RPM ? RPM_TIMES : OTHER_TIMES)) kinds++; }
        if (kinds < KINDS) return false;
        on = true;
        since = now;
        retried = false;
        woke.clear();
        turns.clear();
        return true;
    }

    /**
     * El escáner volvió, pero sin las revoluciones: si ya no las contesta, esperarlas sería quedarse así para siempre. Hacen falta tres
     * datos distintos, cada uno con tres cambios (una respuesta dañada ya son dos: la ida y la vuelta), y casi a la vez. Si las sigue repitiendo, todavía está congelado.
     */
    private boolean withoutRpm(long now) {
        Seen r = seen.get(RPM);
        if (r != null && now - r.at < FOR) return false;
        int n = 0;
        for (Map.Entry<Integer, Long> e : woke.entrySet()) if (now - e.getValue() <= TOGETHER && turns.get(e.getKey()) >= 3) n++;
        return n >= KINDS;
    }

    private void restart(long now) {
        on = false;
        seen.clear();
        woke.clear();
        turns.clear();
        changedAt = now;
    }

    /** Desde cuándo se repite todo (el último cambio de verdad). */
    synchronized long from() { return changedAt; }

    /** ¿Toca reconectar el escáner? Una vez; lo que lo saca de aquí es que los datos cambien. */
    synchronized boolean retry(long now) {
        if (!on || retried || now - since < RETRY) return false;
        retried = true;
        return true;
    }

    synchronized void reset() { restart(0); }

    /** Las respuestas repetidas, para el registro («0C=096C x40»). Aquí nunca entra el número de chasis. */
    synchronized String raws() {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<Integer, Seen> e : seen.entrySet()) {
            if (b.length() > 0) b.append(' ');
            b.append(String.format(java.util.Locale.US, "%02X=", e.getKey()));
            for (byte x : e.getValue().raw) b.append(String.format(java.util.Locale.US, "%02X", x & 0xFF));
            b.append(" x").append(e.getValue().times);
        }
        return b.toString();
    }
}
