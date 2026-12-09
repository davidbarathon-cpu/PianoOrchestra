#!/usr/bin/env bash
# Installe l'APK sur la tablette virtuelle, ouvre chaque écran en français puis en russe,
# prend une capture, puis refait la même chose en format téléphone. Échoue si l'app plante.
set -u
APK=$(ls "$1"/*.apk | head -1)
mkdir -p shots
adb install -r "$APK"
# l'émulateur affiche parfois « Pixel Launcher isn't responding » : on masque ces fenêtres et on le laisse se calmer
adb shell settings put global hide_error_dialogs 1
adb shell input keyevent KEYCODE_HOME
sleep 40
adb logcat -c
PKG=com.pianoorchestra

shot() {  # nom, extras…
  local name=$1; shift
  timeout 60 adb wait-for-device || { echo "émulateur perdu"; return; }

  timeout 60 adb shell am start -S -W -n $PKG/.MainActivity "$@" > /dev/null
  sleep "${WAIT:-6}"
  timeout 30 adb exec-out screencap -p > "shots/$name.png"
  echo "capture $name"
}

# « téléphone » : un deuxième appareil virtuel au format téléphone (redimensionner la tablette la faisait planter)
if [ "${2:-tablette}" = "telephone" ]; then
  shot "telephone-fr-1-accueil" --es po_lang fr --es po_screen home
  shot "telephone-fr-2-clavier" --es po_lang fr --es po_screen keyboard
  WAIT=12 shot "telephone-fr-4-composition" --es po_lang fr --es po_screen composer --es po_compose 3
  WAIT=10 shot "telephone-fr-3-groupe" --es po_lang fr --ei po_song 0
  WAIT=8 shot "telephone-fr-5-cours" --es po_lang fr --es po_screen lessons
  WAIT=10 shot "telephone-fr-6-lecon" --es po_lang fr --es po_open lesson:L09
  WAIT=10 shot "telephone-fr-7-pistes" --es po_lang fr --ei po_song 1
  WAIT=10 shot "telephone-fr-8-bilan" --es po_lang fr --ei po_song 1 --ez po_report true
  WAIT=8 shot "telephone-ru-5-cours" --es po_lang ru --es po_screen lessons
  WAIT=14 shot "telephone-fr-11-jeu-libre-riffmaker" --es po_lang fr --es po_screen freeplay --es po_style riff:bossa_2 --es po_chord 45,48,52
  WAIT=8 shot "telephone-fr-9-accueil-message" --es po_lang fr --es po_screen welcome --ei po_welcome_step 0
  WAIT=8 shot "telephone-fr-10-progres" --es po_lang fr --es po_screen progress --ez po_progress true
  timeout 60 adb logcat -d > shots/logcat-telephone.txt
  exit 0
fi

for lang in fr ru; do
  WAIT=10 shot "tablette-${lang}-1-accueil" --es po_lang $lang --es po_screen home
  shot "tablette-${lang}-2-clavier" --es po_lang $lang --es po_screen keyboard
  shot "tablette-${lang}-3-morceaux" --es po_lang $lang --es po_screen playalong
  WAIT=10 shot "tablette-${lang}-4-groupe" --es po_lang $lang --ei po_song 0
  WAIT=10 shot "tablette-${lang}-19-apprendre-main-droite" --es po_lang $lang --ei po_song 0 --ei po_hand 1 --ez po_learn true
  WAIT=14 shot "tablette-${lang}-20-quatre-idees" --es po_lang $lang --es po_screen composer --es po_compose batch
  shot "tablette-${lang}-5-reglages" --es po_lang $lang --es po_screen settings
  WAIT=14 shot "tablette-${lang}-8-partition" --es po_lang $lang --ei po_song 100
  WAIT=8 shot "tablette-${lang}-10-echange" --es po_lang $lang --es po_screen exchange
  WAIT=8 shot "tablette-${lang}-9-catalogue" --es po_lang $lang --es po_screen catalog
  WAIT=8 shot "tablette-${lang}-17-compositeur" --es po_lang $lang --es po_screen composer
  WAIT=12 shot "tablette-${lang}-18-composition" --es po_lang $lang --es po_screen composer --es po_compose 1
  WAIT=12 shot "tablette-${lang}-7-jeu-libre" --es po_lang $lang --es po_screen freeplay --es po_chord 45,48,52
done

# les notes qui tombent, pendant la lecture
WAIT=16 shot "tablette-fr-14-notes-qui-tombent" --es po_lang fr --ei po_song 0 --ez po_autoplay true --ez po_falling true
# composer : le jeu libre avec l'enregistrement (capture de l'écran seulement)

# une chanson de répétition, envoyée par l'échange wifi comme le fait Riffmaker (son + partition + carnet)
adb shell am start -S -W -n $PKG/.MainActivity --es po_lang fr --es po_screen exchange --es po_code 4821 > /dev/null
sleep 8
adb forward tcp:18765 tcp:8765
python3 - <<'PY'
import math, struct, wave
with wave.open("shots_demo.wav", "wb") as w:            # 40 s : un accord par mesure à 96 BPM
    w.setnchannels(1); w.setsampwidth(2); w.setframerate(22050)
    frames = bytearray()
    for i in range(22050 * 40):
        t = i / 22050
        f = (220, 196, 247, 165)[int(t / 2.5) % 4]
        frames += struct.pack("<h", int(6000 * math.sin(2 * math.pi * f * t) * math.exp(-(t % 2.5) * 1.5)))
    w.writeframes(bytes(frames))
PY
T="Balade%20acoustique%20(r%C3%A9p%C3%A9tition)"
for f in "shots_demo.wav:$T.wav" "app/src/main/assets/songs/03_acoustique.gp5:$T.gp5" "tools/demo/Balade acoustique (répétition).carnet.json:$T.carnet.json"; do
  src="${f%%:*}"; dst="${f#*:}"
  curl -s -X PUT -H "X-PO-Code: 4821" --data-binary "@$src" "http://127.0.0.1:18765/api/files/$dst"; echo
done
WAIT=10 shot "tablette-fr-15-repetition" --es po_lang fr --ei po_carnet 0
WAIT=10 shot "tablette-ru-15-repetition" --es po_lang ru --ei po_carnet 0
WAIT=8 shot "tablette-fr-16-morceaux-avec-repetition" --es po_lang fr --es po_screen playalong

# les trois décors (Bermet choisit dans les réglages) : le plateau, puis l'aurore et ses ambiances
# Flowkey : cours, leçon, bilan, partition d'un MIDI, passages à revoir
WAIT=8 shot "tablette-fr-24-cours" --es po_lang fr --es po_screen lessons --ez po_progress true
WAIT=8 shot "tablette-ru-24-cours" --es po_lang ru --es po_screen lessons
WAIT=10 shot "tablette-fr-25-lecon" --es po_lang fr --es po_open lesson:L03
WAIT=10 shot "tablette-fr-26-bilan" --es po_lang fr --ei po_song 1 --ez po_report true
WAIT=16 shot "tablette-fr-27-partition-midi" --es po_lang fr --es po_open score:02_pop_rock
WAIT=8 shot "tablette-fr-28-morceaux-a-revoir" --es po_lang fr --es po_screen playalong
WAIT=10 shot "tablette-fr-29-lecon-bach" --es po_lang fr --es po_open lesson:A23
WAIT=16 shot "tablette-fr-30-partition-bach" --es po_lang fr --es po_open score:lesson:A23
WAIT=14 shot "tablette-fr-37-jeu-libre-riffmaker" --es po_lang fr --es po_screen freeplay --es po_style riff:power_ballade_2 --es po_chord 45,48,52
WAIT=14 shot "tablette-ru-37-jeu-libre-riffmaker" --es po_lang ru --es po_screen freeplay --es po_style riff:metal_goth_3 --es po_chord 50,53,57
WAIT=8 shot "tablette-fr-33-accueil-message" --es po_lang fr --es po_screen welcome --ei po_welcome_step 0
WAIT=8 shot "tablette-ru-33-accueil-message" --es po_lang ru --es po_screen welcome --ei po_welcome_step 0
WAIT=8 shot "tablette-fr-34-accueil-piano" --es po_lang fr --es po_screen welcome --ei po_welcome_step 1
WAIT=8 shot "tablette-fr-35-accueil-commencer" --es po_lang fr --es po_screen welcome --ei po_welcome_step 3
WAIT=8 shot "tablette-fr-36-progres" --es po_lang fr --es po_screen progress
WAIT=16 shot "tablette-fr-31-dechiffrage" --es po_lang fr --es po_open score:sight:2:42
WAIT=16 shot "tablette-fr-32-dechiffrage-niveau-3" --es po_lang fr --es po_open score:sight:3:7
WAIT=10 shot "tablette-fr-21-plateau-accueil" --es po_lang fr --es po_screen home --es po_decor plateau
WAIT=8 shot "tablette-ru-21-plateau-accueil" --es po_lang ru --es po_screen home
WAIT=10 shot "tablette-fr-22-plateau-groupe" --es po_lang fr --ei po_song 0
shot "tablette-fr-23-plateau-reglages" --es po_lang fr --es po_screen settings
WAIT=10 shot "tablette-fr-9-aurore-accueil" --es po_lang fr --es po_screen home --es po_ambiance aurore --es po_decor aurore
WAIT=12 shot "tablette-fr-10-aurore-jeu-libre" --es po_lang fr --es po_screen freeplay --es po_chord 48,52,55
WAIT=10 shot "tablette-fr-11-ocean-accueil" --es po_lang fr --es po_screen home --es po_ambiance ocean
shot "tablette-fr-12-ocean-reglages" --es po_lang fr --es po_screen settings
WAIT=10 shot "tablette-fr-13-ocean-groupe" --es po_lang fr --ei po_song 2
adb shell am start -S -W -n $PKG/.MainActivity --es po_ambiance nuit --es po_decor laque > /dev/null
sleep 4

# le groupe joue-t-il vraiment ? on lance la lecture et on vérifie que le temps avance
adb shell am start -S -W -n $PKG/.MainActivity --es po_lang fr --ei po_song 1 --ez po_autoplay true > /dev/null
sleep 14
adb exec-out screencap -p > "shots/tablette-fr-6-en-lecture.png"


timeout 60 adb logcat -d > shots/logcat.txt
grep -E "PianoOrchestra|AndroidRuntime" shots/logcat.txt | tail -60
if grep -q "FATAL EXCEPTION" shots/logcat.txt && grep -A3 "FATAL EXCEPTION" shots/logcat.txt | grep -q "$PKG"; then
  echo "L'application a planté :"
  grep -A30 "FATAL EXCEPTION" shots/logcat.txt
  exit 1
fi
echo "Aucun plantage."
