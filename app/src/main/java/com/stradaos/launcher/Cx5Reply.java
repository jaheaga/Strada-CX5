package com.stradaos.launcher;

/** Una respuesta ELM sin cabeceras. Nunca usar texto de error ni relleno como datos. */
final class Cx5Reply {
    private Cx5Reply() { }

    static String payload(String reply) {
        if (reply == null) return null;
        StringBuilder data = new StringBuilder();
        int size = -1, next = 0;
        for (String row : reply.split("[\\r\\n]+")) {
            String s = row.trim().replace(" ", "");
            if (s.length() == 0) continue;
            // «7F xx 78» = «espera, ya te contesto»: la respuesta viene en los renglones de abajo (el 737 de este carro, 28 dic. 2026)
            if (size < 0 && data.length() == 0 && s.matches("7F[0-9A-F]{2}78")) continue;
            if (size < 0 && data.length() == 0 && s.matches("[0-9A-F]{3}")) {
                size = Integer.parseInt(s, 16) * 2;
                continue;
            }
            if (size >= 0) {
                if (s.length() < 3 || s.charAt(1) != ':' || Character.digit(s.charAt(0), 16) != (next & 15)
                        || data.length() >= size) return null;
                s = s.substring(2);
                int capacity = next++ == 0 ? 12 : 14;
                if (s.length() > capacity || (s.length() < capacity && data.length() + s.length() < size)) return null;
            } else if (data.length() != 0) return null;
            if ((s.length() & 1) != 0 || !s.matches("[0-9A-F]+")) return null;
            data.append(s);
        }
        if (data.length() == 0 || data.length() < size) return null;
        return size < 0 ? data.toString() : data.substring(0, size);
    }
}
