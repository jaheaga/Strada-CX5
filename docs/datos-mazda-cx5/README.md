# Datos del Mazda CX-5 para «Datos propios»

Dos listas para importar en StradaAuto (desde la unión con StradaOS 2.61). Son dos porque lee hasta 12 datos a la vez.

## Importarlas (carro parqueado, con freno de mano)
1. Copia los dos archivos `.csv` a la carpeta **Download** de la pantalla o a una USB.
2. Prende el motor y espera a que el escáner diga «En vivo».
3. Toca **Strada → Tu vehículo**, baja hasta **Escáner OBD-II** y toca la fila que se llama igual. Si no sale, prende antes «Monitor del motor».
4. Toca **Datos propios → Importar una lista de Torque Pro** y escoge `1-bateria-motor-caja.csv`. Debe decir «Datos agregados: 12».
5. Espera un minuto y mira cuáles muestran número. Los que siguen en «—» no los contestó este carro.
6. Si quieres la segunda, impórtala igual: «Datos agregados: 9», y quedan apagados.

**Encender o apagar uno:** tócalo, baja dentro del cuadro hasta **Leerlo**, tócalo y luego **Guardar**. Para encender uno de la segunda lista, apaga antes uno de la primera.

**Quitarlas:** al final de la página, **Eliminar todos**. Se borran de la pantalla; en el carro no cambia nada.

**Si algo se ve raro** (el motor deja de mostrar datos o sale «En pausa»), usa **Eliminar todos** y anota la hora.

## Qué traen

- **Solo lectura:** todo es servicio 22 (leer por identificador). No abre sesiones ni escribe nada.
- **Sin probar en este carro:** según el catálogo los contestan otros CX-5 de 2019. Un dato que el carro no tenga se queda en «—».
- **Marcha:** 1 a 10 son las marchas; 50 neutro, 60 reversa, 70 parqueo. **Freno de parqueo:** 1 es puesto.
- **Límites:** los de cada gráfica se ajustaron para que se lea; las fórmulas y las unidades son las del catálogo.

## Crédito
Datos de [OBDb/Mazda-CX-5](https://github.com/OBDb/Mazda-CX-5), con licencia [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/deed.es).
Cambios: se escogieron 21 señales, se tradujeron los nombres y se pasaron las fórmulas a la forma de Torque Pro. Estas dos listas se comparten con la misma licencia.
