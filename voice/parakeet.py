#!/usr/bin/env python3
"""parakeet.py <model folder> <wav>...: myCar's Italian ear (Parakeet TDT 0.6B v3 int8, with sherpa-onnx) on the runner: how
long it takes to load, how much memory it holds, what it writes and how long each phrase takes. The runner is faster than a
phone: the times are a floor, not what a phone does."""
import os
import resource
import sys
import time
import wave

import numpy as np
import sherpa_onnx


def rss():
    with open("/proc/self/status") as status:
        for line in status:
            if line.startswith("VmRSS"):
                return int(line.split()[1]) // 1024
    return 0


def main():
    folder, wavs = sys.argv[1], sys.argv[2:]
    for threads in (4, 2):
        began, before = time.monotonic(), rss()
        recognizer = sherpa_onnx.OfflineRecognizer.from_transducer(
            encoder=f"{folder}/encoder.int8.onnx", decoder=f"{folder}/decoder.int8.onnx", joiner=f"{folder}/joiner.int8.onnx",
            tokens=f"{folder}/tokens.txt", num_threads=threads, model_type="nemo_transducer")
        print(f"{threads} threads: loaded in {time.monotonic() - began:.1f} s, memory {before} → {rss()} MB")
        for path in wavs:
            with wave.open(path) as file:
                rate = file.getframerate()
                samples = np.frombuffer(file.readframes(file.getnframes()), dtype=np.int16).astype(np.float32) / 32768
            stream = recognizer.create_stream()
            stream.accept_waveform(rate, samples)
            began = time.monotonic()
            recognizer.decode_stream(stream)
            took = time.monotonic() - began
            print(f"  {os.path.basename(path)}: «{stream.result.text.strip()}» in {took:.2f} s for {len(samples) / rate:.1f} s of audio")
        print(f"  peak memory {resource.getrusage(resource.RUSAGE_SELF).ru_maxrss // 1024} MB")
        del recognizer


if __name__ == "__main__":
    main()
