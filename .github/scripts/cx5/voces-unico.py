#!/usr/bin/env python3
"""Nada puede hablar ni pitar sin pasar por Sonidos.java, y nadie más que la página «Alertas con sonido» enciende el general.
Uso: voces-unico.py [carpeta del repositorio]. Lo que sigue es todo lo que hoy puede sonar; para agregar algo, que pase por Sonidos."""
import pathlib, re, sys
src = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else '.') / 'app/src'
# qué se busca y cuántas veces se permite en cada archivo
RULES = [
    ('una voz', r'(?<!CarAlerts)(?<!Sonidos)\.\s*speak\s*\(\s*[^)\s]', {'Sonidos.java': 1}),
    ('un tono', r'\bstartTone\s*\(', {'Sonidos.java': 1}),
    ('un motor de voz', r'(?:\bnew\s+|(?<![\w.])(?<!import ))(?:[\w.]+\.)?TextToSpeech\s*\(', {'CarAlerts.java': 1, 'Nav.java': 1, 'Obd.java': 1, 'Welcome.java': 1}),
    ('un generador de tonos', r'(?:\bnew\s+|(?<![\w.])(?<!import ))(?:[\w.]+\.)?ToneGenerator\s*\(', {'Beep.java': 1, 'Obd.java': 1}),
    ('un sonido propio', r'(?:\bnew\s+|(?<![\w.])(?<!import ))(?:[\w.]+\.)?AudioTrack\s*\(|\bAudioTrack\.Builder\b', {'Beep.java': 1, 'BeepModern.java': 1}),
    ('un reproductor', r'(?:\bnew\s+|(?<![\w.])(?<!import ))(?:[\w.]+\.)?MediaPlayer\s*\(|\bMediaPlayer\.create\s*\(', {'VideoCard.java': 1}),   # los videos
    ('un silencio del motor de voz', r'\bplaySil(?:ence|entUtterance)\s*\(', {'Welcome.java': 2}),
    ('otro sonido', r'\b(?:SoundPool|RingtoneManager|AsyncPlayer|JetPlayer|ExoPlayer|playEarcon|synthesizeToFile|playSoundEffect|playTone|DEFAULT_SOUND|DEFAULT_ALL|Vibrator)\b|\.\s*setSound\s*\(|\bIMPORTANCE_(?:DEFAULT|HIGH|MAX)\b', {}),
    ('una prueba que suena siempre', r'\bSonidos\.TEST\b|"probar"', {'Main.java': 1, 'VocesPage.java': 2, 'Sonidos.java': 1}),
    ('encender el general', r'"voces_on"', {'Sonidos.java': 1, 'VocesPage.java': 1, 'Backup.java': 1}),
]
bad = []
files = sorted(src.rglob('*.java')) + sorted(src.rglob('*.kt'))
if len(files) < 50: bad.append(f'solo se encontraron {len(files)} archivos')
for f in files:
    t = f.read_text(encoding='utf-8')
    # se quitan los comentarios sin tocar los textos entre comillas
    t = re.sub(r'"(?:\\.|[^"\\\n])*"|\'(?:\\.|[^\'\\\n])+\'|/\*.*?\*/|//[^\n]*', lambda m: ' ' if m[0][0] == '/' else m[0], t, flags=re.S)
    for name, rx, ok in RULES:
        n, want = len(re.findall(rx, t)), ok.get(f.name, 0)
        if n != want: bad.append(f'{f.name}: {name} aparece {n} veces y se esperaban {want}')
print('\n'.join('FALLA ' + b for b in bad) or f'BIEN {len(files)} archivos: todo lo que suena pasa por Sonidos')
sys.exit(bool(bad))
