#!/usr/bin/env bash
# Builds the demo library used for README screenshots: public-domain titles, generated covers,
# quiet tones instead of narration. Nothing in it belongs to anyone else.
#   tools/make-demo-library.sh <out-dir>
set -euo pipefail
OUT="${1:?usage: $0 <out-dir>}"
SERIF=/usr/share/fonts/google-noto/NotoSerif-SemiBold.ttf
ITALIC=/usr/share/fonts/google-noto/NotoSerif-Italic.ttf
mkdir -p "$OUT"

# tone <file> <seconds> <frequency>
tone() {
  mkdir -p "$(dirname "$1")"
  ffmpeg -hide_banner -loglevel error -y -f lavfi -i "sine=frequency=$3:duration=$2" \
    -af volume=0.08 -ac 1 -ar 22050 -c:a libmp3lame -b:a 32k "$1"
}

# cover <file> <background hex> <text hex> <title line 1> <title line 2> <author>
cover() {
  mkdir -p "$(dirname "$1")"
  local esc1 esc2 esc3
  esc1=$(printf '%s' "$4" | sed "s/'/\\\\\\\\'/g; s/:/\\\\:/g")
  esc2=$(printf '%s' "$5" | sed "s/'/\\\\\\\\'/g; s/:/\\\\:/g")
  esc3=$(printf '%s' "$6" | sed "s/'/\\\\\\\\'/g; s/:/\\\\:/g")
  ffmpeg -hide_banner -loglevel error -y -f lavfi -i "color=c=0x$2:s=600x600" -frames:v 1 -vf "\
drawbox=x=36:y=36:w=528:h=528:color=0x$3@0.55:t=3,\
drawtext=fontfile=$SERIF:text='$esc1':fontcolor=0x$3:fontsize=50:x=(w-text_w)/2:y=200,\
drawtext=fontfile=$SERIF:text='$esc2':fontcolor=0x$3:fontsize=50:x=(w-text_w)/2:y=265,\
drawbox=x=250:y=355:w=100:h=2:color=0x$3@0.8:t=fill,\
drawtext=fontfile=$ITALIC:text='$esc3':fontcolor=0x$3:fontsize=28:x=(w-text_w)/2:y=385" "$1"
}

# parts <story dir> <first frequency> <title>... (numbered 01, 02, …)
parts() {
  local dir="$1" f="$2" n=0
  shift 2
  for t in "$@"; do
    n=$((n + 1))
    tone "$dir/$(printf %02d $n) $t.mp3" $((180 + (n * 37) % 240)) $((f + n * 15))
  done
}

S="$OUT/Sherlock Holmes"
cover "$S/cover.jpg" 1F3B33 E8DCC4 "SHERLOCK" "HOLMES" "Arthur Conan Doyle"
parts "$S/A Study in Scarlet" 300 "Mr. Sherlock Holmes" "The Science of Deduction" "The Lauriston Garden Mystery" "What John Rance Had to Tell"
cover "$S/A Study in Scarlet/cover.jpg" 6B1E1E F3E6D0 "A Study" "in Scarlet" "Arthur Conan Doyle"
parts "$S/The Sign of Four" 320 "The Science of Deduction" "The Statement of the Case" "In Quest of a Solution" \
  "The Story of the Bald-Headed Man" "The Tragedy of Pondicherry Lodge" "Sherlock Holmes Gives a Demonstration" \
  "The Episode of the Barrel" "The Baker Street Irregulars"
cover "$S/The Sign of Four/cover.jpg" 1F4E5A E8DCC4 "The Sign" "of Four" "Arthur Conan Doyle"
parts "$S/The Hound of the Baskervilles" 340 "Mr. Sherlock Holmes" "The Curse of the Baskervilles" "The Problem" \
  "Sir Henry Baskerville" "Three Broken Threads"
cover "$S/The Hound of the Baskervilles/cover.jpg" 2B2B3A E3DDF0 "The Hound of" "the Baskervilles" "Arthur Conan Doyle"
tone "$S/A Scandal in Bohemia/A Scandal in Bohemia.mp3" 260 360
tone "$S/The Red-Headed League/The Red-Headed League.mp3" 290 380

W="$OUT/H. G. Wells"
parts "$W/The Time Machine" 400 "The Time Traveller" "The Machine" "The Eloi" "The Morlocks"
cover "$W/The Time Machine/cover.jpg" 3A2E1F F2E3C4 "The Time" "Machine" "H. G. Wells"
parts "$W/The War of the Worlds" 420 "The Eve of the War" "The Falling Star" "On Horsell Common" "The Cylinder Opens" \
  "The Heat-Ray" "The Fighting Begins"
cover "$W/The War of the Worlds/cover.jpg" 4A1F12 F6DCC8 "The War of" "the Worlds" "H. G. Wells"

T="$OUT/Rabindranath Tagore"
tone "$T/Kabuliwala/Kabuliwala.mp3" 240 440
tone "$T/The Postmaster/The Postmaster.mp3" 220 460
parts "$T/দেনা পাওনা" 480 "প্রথম পর্ব" "দ্বিতীয় পর্ব" "তৃতীয় পর্ব"

V="$OUT/Jules Verne"
parts "$V/Around the World in Eighty Days" 500 "Phileas Fogg" "Passepartout" "The Wager" "Suez" "Bombay"
cover "$V/Around the World in Eighty Days/cover.jpg" 1E3A5F DCE8F5 "Around the World" "in Eighty Days" "Jules Verne"
parts "$V/Twenty Thousand Leagues Under the Sea" 520 "A Shifting Reef" "Pro and Con" "As Master Wishes" "Ned Land"

echo "Demo library written to $OUT"
