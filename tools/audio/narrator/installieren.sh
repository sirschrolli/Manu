#!/usr/bin/env bash
# Richtet auf dem Rechner von GitHub ein, was die Erzählerstimme braucht (siehe .github/workflows/stimmen.yml):
#
#   bash tools/audio/narrator/installieren.sh sprechen   → /tmp/vox  mit VoxCPM2 (entwerfen, sprechen)
#   bash tools/audio/narrator/installieren.sh messen     → /tmp/mess mit Whisper und DNSMOS (bewerten, wählen)
#
# PyTorch ist festgelegt: VoxCPM 2.0.3 braucht torch.jit.script, das es in den neuesten Fassungen nicht mehr gibt. Klappt eine
# Fassung nicht, wird die nächste versucht.
set -uo pipefail
what="${1:?sprechen oder messen}"
sudo apt-get update -q > /dev/null
sudo apt-get install -y -q ffmpeg > /dev/null
if [ "$what" = sprechen ]; then
  dir=/tmp/vox
  packages="voxcpm==2.0.3 soundfile"
  check="import torch; torch.jit.script; from voxcpm import VoxCPM; import soundfile; print('VoxCPM bereit, PyTorch', torch.__version__)"
else
  dir=/tmp/mess
  packages="faster-whisper jiwer torchmetrics onnxruntime librosa requests praat-parselmouth numpy"
  check="import torch, faster_whisper, jiwer, parselmouth, librosa, onnxruntime; from torchmetrics.audio import DeepNoiseSuppressionMeanOpinionScore; print('Messwerkzeuge bereit, PyTorch', torch.__version__)"
fi
for version in 2.9.1 2.8.0 2.7.1; do
  echo "== Versuch mit PyTorch $version"
  rm -rf "$dir"
  python -m venv "$dir"
  printf 'torch==%s\ntorchaudio==%s\n' "$version" "$version" > /tmp/fest.txt
  "$dir/bin/pip" install --no-cache-dir "torch==$version" "torchaudio==$version" --index-url https://download.pytorch.org/whl/cpu 2>&1 | tail -1
  # shellcheck disable=SC2086
  "$dir/bin/pip" install --no-cache-dir -c /tmp/fest.txt --extra-index-url https://download.pytorch.org/whl/cpu $packages 2>&1 | tail -2
  if "$dir/bin/python" -c "$check"; then
    exit 0
  fi
done
echo "Keine Fassung von PyTorch passt."
exit 1
