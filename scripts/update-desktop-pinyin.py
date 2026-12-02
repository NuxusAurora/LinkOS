"""Rebuild the compact keyboard dictionary from the pinned AOSP PinyinIME files."""

import argparse
from collections import defaultdict
from pathlib import Path
import re


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("pinyin_ime", type=Path, help="Local checkout of AOSP PinyinIME")
    args = parser.parse_args()
    source = args.pinyin_ime / "jni/data/rawdict_utf16_65105_freq.txt"
    raw = Path(__file__).resolve().parents[1] / "android/app/src/main/res/raw"
    raw.mkdir(exist_ok=True)
    entries = defaultdict(dict)
    for line in source.read_text(encoding="utf-16").splitlines():
        if not line.strip():
            continue
        word, frequency, _, *syllables = line.split()
        reading = "".join(syllables)
        if re.fullmatch(r"[a-z]{1,24}", reading):
            weights = entries[reading]
            weights[word] = max(weights.get(word, 0), float(frequency))

    with (raw / "desktop_pinyin.tsv").open("w", encoding="utf-8", newline="\n") as output:
        output.write("# AOSP PinyinIME word list reformatted by LinkOS. See desktop_pinyin_notice.txt.\n")
        for reading, weights in sorted(entries.items()):
            words = sorted(weights, key=lambda word: (-weights[word], word))
            output.write("\t".join((reading, *words)) + "\n")
    (raw / "desktop_pinyin_notice.txt").write_bytes((args.pinyin_ime / "NOTICE").read_bytes())


if __name__ == "__main__":
    main()
