#!/usr/bin/env bash
# Builds a small fake audiobook library (tones, not speech) for testing the app's
# folder rules, covers, resume and part lists. Usage: tools/make-sample-library.sh <out-dir>
set -euo pipefail
OUT="${1:?usage: $0 <out-dir>}"
mkdir -p "$OUT"

# tone <file> <seconds> <frequency>: a quiet sine tone, encoder chosen from the extension
tone() {
  local file="$1" secs="$2" freq="$3"
  mkdir -p "$(dirname "$file")"
  local args=(-hide_banner -loglevel error -y -f lavfi -i "sine=frequency=$freq:duration=$secs" -af volume=0.12 -ac 1 -ar 22050)
  case "${file##*.}" in
    mp3) args+=(-c:a libmp3lame -b:a 32k) ;;
    m4a) args+=(-c:a aac -b:a 32k) ;;
    m4b) args+=(-c:a aac -b:a 32k -f mp4) ;;
    flac) args+=(-c:a flac) ;;
    wma) args+=(-c:a wmav2 -b:a 32k) ;;
  esac
  ffmpeg "${args[@]}" "$file"
}

# cover <file> <hex colour>
cover() {
  mkdir -p "$(dirname "$1")"
  ffmpeg -hide_banner -loglevel error -y -f lavfi -i "color=c=0x$2:s=600x600" -frames:v 1 "$1"
}

S="$OUT/Sherlock Holmes"
cover "$S/cover.jpg" 1F4E5A
i=0
for t in "The Science of Deduction" "The Statement of the Case" "In Quest of a Solution" \
         "The Story of the Bald-Headed Man" "The Tragedy of Pondicherry Lodge" \
         "Sherlock Holmes Gives a Demonstration" "The Episode of the Barrel" "The Baker Street Irregulars"; do
  i=$((i + 1))
  tone "$S/The Sign of Four/$(printf %02d $i) $t.mp3" $((120 + i * 15)) $((300 + i * 20))
done
cover "$S/The Sign of Four/cover.jpg" 6B4E1F
tone "$S/A Study in Scarlet/CD1/01 Part One.mp3" 150 440
tone "$S/A Study in Scarlet/CD1/02 Part Two.mp3" 150 460
tone "$S/A Study in Scarlet/CD2/01 Part Three.mp3" 150 480
tone "$S/A Study in Scarlet/CD2/02 Part Four.mp3" 150 500
tone "$S/A Scandal in Bohemia.mp3" 240 520

M="$OUT/Miss Marple"
for n in 1 2 3 4 5; do
  tone "$M/The Murder at the Vicarage/$(printf %02d $n) Chapter $n.m4a" 180 $((350 + n * 25))
done
tone "$M/The Body in the Library/01 Part 1.mp3" 200 600
tone "$M/The Body in the Library/2 Part 2.mp3" 200 620
tone "$M/The Body in the Library/10 Part 10.mp3" 200 640
tone "$M/Old WMA Drama/01 Episode.wma" 90 700

D="$OUT/Sunday Suspense"
cover "$D/cover.jpg" 6B2420
for s in "01 The Haunted House" "02 The Last Train"; do
  for n in 1 2 3; do
    tone "$D/2019/$s/0$n.flac" 100 $((400 + n * 30))
  done
done

tone "$OUT/Single File Story.m4b" 300 330

echo "Sample library written to $OUT"
