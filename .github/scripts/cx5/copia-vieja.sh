# Lo usa copia.sh: la versión vieja encuentra la copia nueva, se intenta restaurar y la tiene que rechazar sin cambiar nada.
hook ajustes:9 5; for i in 1 2 3; do donde "Restaurar una copia" >/dev/null && break; adb shell input swipe 1100 600 1100 250 400; sleep 1; done
antes=$(quieto); toca "Restaurar una copia" 6; toca "StradaOS 1." 4 || toca "StradaOS-backup" 4; foto "vieja-$VIEJO-${BUSCA%%-*}-1"; toca Restaurar 5; foto "vieja-$VIEJO-${BUSCA%%-*}-2"
hay "versión más nueva" 3 && [ "$antes" = "$(quieto)" ]; mira $? "$VIEJO rechaza la ${BUSCA%%-*} y no cambia nada"
toca OK 1
