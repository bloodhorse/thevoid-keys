#!/usr/bin/env python3
"""his thumb's arc, fitted: the line between every two neighbouring letters on the eight-way keys, put
between where his own flicks for each actually land.

  python3 tools/fit.py pull     # the flick log off his phone into app/build/fit/, the reader over it
                                # (ArcDumpTest: GestureReader at his phone's numbers) into angles.tsv
  python3 tools/fit.py          # the report per key, and utils/Fitted.kt written
  python3 tools/fit.py replay   # every logged flick the new cut reads differently, with his text around it

labels: a flick he kept is the letter it typed; one he corrected (backspace within 2.5 s, then the same
key again typing something else) is the letter he went back for; one deleted and not redone says nothing.
angles are the reader's, in Slices' degrees (0 down, 90 right, 180 up, 270 left).

the line between two held neighbours: where the fewest of his labelled flicks fall on the wrong side, the
middle of the best stretch. (splitting the gap between the two clouds' medians by their spreads was tried
first and drew `g|d` on `o` at -19°, deep in his d's: the counting rule finds the real gap, -27 to -24.)
under MIN_SIDE flicks for either letter the edge keeps Slices' 60/30; a line never leaves a slice under
MIN_ARC degrees.
"""
import datetime
import json
import os
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FIT = os.path.join(ROOT, "app/build/fit")
OUT = os.path.join(ROOT, "app/src/main/java/com/dessalines/thumbkey/utils/Fitted.kt")
PKG = "com.bekh.thevoid.keys.debug"
MIN_SIDE = 20
MIN_ARC = 15.0
CORRECT_MS = 2500

RING = ["BOTTOM", "BOTTOM_RIGHT", "RIGHT", "TOP_RIGHT", "TOP", "TOP_LEFT", "LEFT", "BOTTOM_LEFT"]
# layout 15's eight-way keys (keyboards/ENMessagEase.kt, the lowercase main)
KEYS = {
    "o": {"TOP_LEFT": "q", "TOP": "u", "TOP_RIGHT": "p", "RIGHT": "b", "BOTTOM_RIGHT": "j", "BOTTOM": "d", "BOTTOM_LEFT": "g", "LEFT": "c"},
    "e": {"TOP": "w", "TOP_RIGHT": "'", "RIGHT": "z", "BOTTOM_RIGHT": ":", "BOTTOM": ".", "BOTTOM_LEFT": ","},
    "n": {"BOTTOM": "l", "RIGHT": "!", "LEFT": "+", "BOTTOM_LEFT": "/"},
    "i": {"BOTTOM_LEFT": "x", "LEFT": "?"},
    "a": {"BOTTOM_RIGHT": "v", "RIGHT": "-"},
}


def centre(d):
    return RING.index(d) * 45.0


def norm(a):
    return a % 360.0


def off(a, c):
    """a's signed distance from c, -180..180"""
    return norm(a - c + 180) - 180


def pull():
    os.makedirs(FIT, exist_ok=True)
    serial = subprocess.run(["sh", os.path.expanduser("~/tower/forge/thevoid/tools/serial.sh")],
                            capture_output=True, text=True).stdout.strip()
    with open(os.path.join(FIT, "flicks.jsonl"), "wb") as f:
        f.write(subprocess.run(["adb", "-s", serial, "shell", f"run-as {PKG} cat files/flicks.jsonl"],
                               capture_output=True).stdout)
    env = dict(os.environ, JAVA_HOME="/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home",
               ANDROID_HOME="/opt/homebrew/share/android-commandlinetools")
    subprocess.run(["./gradlew", "-q", "testDebugUnitTest", "--tests", "*ArcDumpTest*", "-x", "lint", "--rerun-tasks"],
                   cwd=ROOT, env=env, check=True)


def load():
    angles = {}
    for line in open(os.path.join(FIT, "angles.tsv")):
        t, a, dp, circ = line.rstrip("\n").split("\t")
        angles[int(t)] = (float(a), float(dp), circ == "1")
    rows = []
    for line in open(os.path.join(FIT, "flicks.jsonl")):
        try:
            d = json.loads(line)
        except ValueError:
            continue
        d["key"] = str(d.get("key", "")).lower()
        d["out"] = str(d.get("out", "")).lower()
        rows.append(d)
    rows.sort(key=lambda d: d["t"])
    return rows, angles


def labelled(rows, angles):
    """{key: [(angle, label)]} for every drag on an eight-way key whose intent can be named"""
    out = {k: [] for k in KEYS}
    for i, d in enumerate(rows):
        k = d["key"]
        if k not in KEYS or d.get("path") != "drag" or d["t"] not in angles:
            continue
        a, dp, circ = angles[d["t"]]
        held = set(KEYS[k].values()) | {k}
        if circ or d["out"] not in held:
            continue
        nxt = rows[i + 1] if i + 1 < len(rows) else None
        if nxt and nxt["key"] == "deletekeyaction" and nxt["t"] - d["t"] < CORRECT_MS:
            j = i + 1
            while j < len(rows) and rows[j]["key"] == "deletekeyaction":
                j += 1
            redo = rows[j] if j < len(rows) else None
            if redo and redo["key"] == k and redo["out"] != d["out"] and redo["out"] in held \
                    and redo["t"] - rows[j - 1]["t"] < CORRECT_MS:
                out[k].append((a, redo["out"]))
            continue
        out[k].append((a, d["out"]))
    return out


def cloud(pts, letter, c):
    xs = sorted(off(a, c) for a, lab in pts if lab == letter)
    if not xs:
        return None
    n = len(xs)
    return {"n": n, "med": c + xs[n // 2], "spread": max(xs[n * 9 // 10] - xs[n // 10], 4.0)}


def count_line(pts, l0, l1, c0):
    """the line between l0 (centred at c0) and l1 (at c0 + 45) that leaves the fewest of his labelled flicks
    on the wrong side, the middle of the best stretch, never closer than MIN_ARC to either centre. honest
    despite today's cut: the weeks the word was on let labels cross today's lines both ways"""
    xs = [(norm(a - c0 + 30) - 30, lab) for a, lab in pts if lab in (l0, l1)]
    xs = [(x, lab) for x, lab in xs if -30 <= x <= 75]
    best, cands = None, []
    s = MIN_ARC
    while s <= 45.0 - MIN_ARC + 1e-9:
        wrong = sum(1 for x, lab in xs if (lab == l0 and x >= s) or (lab == l1 and x < s))
        if best is None or wrong < best:
            best, cands = wrong, [s]
        elif wrong == best:
            cands.append(s)
        s += 0.5
    run = [cands[0]]
    for v in cands[1:]:
        if v - run[-1] > 0.51:
            break
        run.append(v)
    return norm(c0 + (run[0] + run[-1]) / 2)


def arcs(held, fitm, fold):
    """Slices.eightWay in python, for the replay"""
    out = []
    for i in range(0, 8, 2):
        s, b, a = RING[i], RING[(i + 7) % 8], RING[i + 1]
        c = i * 45.0
        folded = fold and s not in held
        half = 0 if folded else 30
        st = fitm.get(s, norm(c - (half if b in held else 45)))
        if not (folded and b in held and a in held):
            out.append((st, s))
        if a in held:
            out.append((fitm.get(a, norm(c + half)), a))
    return sorted(out)


def read_arc(ar, ang):
    k = [i for i, (s, _) in enumerate(ar) if s <= ang]
    return ar[k[-1] if k else -1][1]


def replay():
    """every logged flick the fitted cut reads differently from 60/30, with what he typed around it, so a
    refit is judged by his own words before it ships (the first fit's: 33 changed, ~31 his own misses)"""
    import re
    rows, angles = load()
    src = open(OUT).read()
    fitted = {k: {d: float(v) for d, v in re.findall(r"SwipeDirection\.(\w+) to ([\d.]+)", body)}
              for k, body in re.findall(r'"(\w)" to mapOf\((.*?)\),\n', src)}
    ch = lambda r: r["out"] if len(r["out"]) == 1 else ("⌫" if r["key"] == "deletekeyaction" else "·")
    n = 0
    for i, d in enumerate(rows):
        k = d["key"]
        if k not in KEYS or d.get("path") != "drag" or d["t"] not in angles:
            continue
        a, dp, circ = angles[d["t"]]
        if circ:
            continue
        held = KEYS[k]
        name = lambda dr: held.get(dr, k)
        old = name(read_arc(arcs(set(held), {}, False), a))
        new = name(read_arc(arcs(set(held), fitted.get(k, {}), dp >= 16), a))
        if old == new or d["out"] != old:
            continue
        n += 1
        before = "".join(ch(r) for r in rows[max(0, i - 6):i])
        after = "".join(ch(r) for r in rows[i + 1:i + 9])
        print(f"{old}->{new}  {before:>7}[{old}]{after}")
    print(f"{n} flicks read differently")


def main():
    if len(sys.argv) > 1 and sys.argv[1] == "replay":
        replay()
        return
    if len(sys.argv) > 1 and sys.argv[1] == "pull":
        pull()
    rows, angles = load()
    data = labelled(rows, angles)
    total = sum(len(v) for v in data.values())
    print(f"{total} labelled flicks on the eight-way keys")
    fitted = {}
    for k, held in KEYS.items():
        pts = data[k]
        print(f"\n== {k}  ({len(pts)} flicks)")
        clouds = {d: cloud(pts, held[d], centre(d)) for d in held}
        for d in sorted(held, key=centre):
            cl = clouds[d]
            if cl:
                print(f"   {held[d]:>2} {d:<13} n={cl['n']:4d}  median {off(cl['med'], centre(d)):+6.1f}° off its centre, spread {cl['spread']:5.1f}°")
            else:
                print(f"   {held[d]:>2} {d:<13} n=   0")
        starts = {}
        for d in held:
            # the line at the start of d's arc: between d and the direction just before it, if that one's held
            prev = RING[(RING.index(d) + 7) % 8]
            if prev not in held:
                continue
            cp, cd = clouds[prev], clouds[d]
            straight = d if RING.index(d) % 2 == 0 else prev
            today = norm(centre(straight) - 30.0) if straight == d else norm(centre(straight) + 30.0)
            if not cp or not cd or cp["n"] < MIN_SIDE or cd["n"] < MIN_SIDE:
                print(f"   {held[prev]}|{held[d]}: kept at {off(today, centre(prev)):+.1f}° from {held[prev]}  (too few: {cp['n'] if cp else 0}/{cd['n'] if cd else 0})")
                continue
            line = count_line(pts, held[prev], held[d], centre(prev))
            starts[d] = line
            print(f"   {held[prev]}|{held[d]}: {off(line, centre(prev)):+5.1f}° from {held[prev]}'s centre (today {off(today, centre(prev)):+.1f}°)  {cp['n']}/{cd['n']} flicks")
        fitted[k] = starts
    write(fitted, total)


def write(fitted, total):
    day = datetime.date.today().isoformat()
    body = []
    for k, starts in fitted.items():
        if not starts:
            continue
        inner = ", ".join(f"SwipeDirection.{d} to {s:.1f}" for d, s in sorted(starts.items(), key=lambda x: centre(x[0])))
        body.append(f'            "{k}" to mapOf({inner}),')
    src = f"""package com.dessalines.thumbkey.utils

// written by tools/fit.py from his flick log ({day}, {total} labelled flicks): for each eight-way key of
// layout 15, by its letter, where an arc starts when the line before it is his and not Slices' 60/30.
// a direction missing here keeps 60/30. don't edit by hand: pull and fit again
object Fitted {{
    val starts: Map<String, Map<SwipeDirection, Double>> =
        mapOf(
{chr(10).join(body)}
        )
}}
"""
    open(OUT, "w").write(src)
    print(f"\nwrote {os.path.relpath(OUT, ROOT)}")


if __name__ == "__main__":
    main()
