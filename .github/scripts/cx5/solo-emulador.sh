# Se carga con «.» antes de tocar nada: estos guiones borran la app o la llenan de datos de ejemplo, y el carro también se conecta por adb.
case "$(adb shell getprop ro.hardware 2>/dev/null | tr -d '\r')" in ranchu|goldfish) ;; *) echo "Esto borra o cambia la app: solo en un emulador"; exit 1;; esac
