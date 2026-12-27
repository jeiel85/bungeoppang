"""Keeps the stall by touch on a 1080x2400 phone emulator and keeps screenshots.

python tools/play.py <debug apk> <re-signed release apk> <output folder> [play | shell]
Two parts that do not need each other (CI runs them side by side): "play" is the stall itself, opened at once and without ads (--ez play true --ez ads false);
"shell" is what is around it (see tools/shell.py): the title and its pages, the pause, the ads, the release build. Without a part named, both.
Everything is read from what the screen tells a screen reader ("틀 1: 팥, 뒤집을 때", "손님 2: 팥 2개, 건넬 수 있음", "선반: 팥 3개, 슈크림 0개, 자리 6")
and, in the debug build, from the app's own save. Baking takes real time (a side is done after 6 seconds, burnt after 17), so the script waits for the screen to say so.
"""
import re, subprocess, sys, time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent)); import shell

DEBUG, RELEASE, OUT = sys.argv[1], sys.argv[2], Path(sys.argv[3]); PART = sys.argv[4] if len(sys.argv) > 4 else ""
PKG = "com.jeiel85.bungeoppang.debug"
OUT.mkdir(parents=True, exist_ok=True)

def adb(*a, raw=False, wait=240):
    # A command the emulator never answers is named at once, instead of holding the whole run until its time is up.
    try: r = subprocess.run(["adb", *a], capture_output=True, check=True, timeout=wait).stdout
    except subprocess.TimeoutExpired: print(f"FAILED adb {' '.join(a)[:90]} gave no answer in {wait} s", flush=True); raise
    return r if raw else r.decode("utf-8", "replace")
def sh(c): return adb("shell", c)
def shot(name): (OUT / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p", raw=True)); print("shot", name, flush=True)
def save(): return sh(f"run-as {PKG} cat shared_prefs/play.xml 2>/dev/null || true") if PKG.endswith(".debug") else ""
def screen(tries=4):
    xml = sh("uiautomator dump /data/local/tmp/u.xml >/dev/null 2>&1; cat /data/local/tmp/u.xml 2>/dev/null; rm -f /data/local/tmp/u.xml")
    # Another app of the emulator that hangs puts its dialog over the stall: it is told to wait. A screen that could not be read (it never stood still long enough) is read again.
    m = re.search(r'text="Wait"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)
    if m and tries: x0, y0, x1, y1 = map(int, m.groups()); sh(f"input tap {(x0 + x1) // 2} {(y0 + y1) // 2}"); time.sleep(1); return screen(tries - 1)
    if "<node" not in xml and tries: time.sleep(.5); return screen(tries - 1)
    return xml
def tap(p, rest=.25): sh(f"input tap {int(p[0])} {int(p[1])}"); time.sleep(rest)
def check(ok, what, seconds=8):
    """ok may be a function: it is then asked again for a few seconds."""
    if callable(ok):
        end = time.time() + seconds; good = ok()
        while not good and time.time() < end: time.sleep(.4); good = ok()
        ok = good
    print("ok" if ok else "FAILED", what, flush=True)
    if not ok:
        shot("failed"); xml = screen(); (OUT / "failed.xml").write_text(xml, "utf-8")
        print("on the screen:", said(xml)[:60], "| saved:", kept(), flush=True)
        raise SystemExit(what)
def said(xml=None): return re.findall(r'(?:text|content-desc)="([^"]+)"', xml or screen())
def box(words, xml=None, starts=False):
    """Where the thing is that says exactly these words (or begins with them), or None."""
    more = '[^"]*' if starts else ''
    m = re.search(rf'(?:text|content-desc)="{re.escape(words)}{more}"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml or screen())
    return tuple(int(m[k]) for k in (1, 2, 3, 4)) if m else None
def find(words, xml=None, starts=False):
    b = box(words, xml, starts); return ((b[0] + b[2]) / 2, (b[1] + b[3]) / 2) if b else None
def named(words, xml=None): return box(words, xml) is not None
def stall(xml=None):
    """The stall as the screen tells it: the day, guests served and due, money, each mold, each guest, and the shelf."""
    xml = xml or screen(); all_ = said(xml)
    day = next((int(m[1]) for w in all_ if (m := re.fullmatch(r"(\d+)일째", w))), None); line = next((m for w in all_ if (m := re.fullmatch(r"손님 (\d+)/(\d+)", w))), None)
    money = next((int(m[1].replace(",", "")) for w in all_ if (m := re.fullmatch(r"가진 돈 ([\d,]+)원", w))), None)
    shelf = next((m for w in all_ if (m := re.fullmatch(r"선반: 팥 (\d+)개, 슈크림 (\d+)개, 자리 (\d+)", w))), None)
    if day is None or line is None or shelf is None: return None
    molds = {int(m[1]): m[2] for w in all_ if (m := re.fullmatch(r"틀 (\d+): (.+)", w))}
    guests = {int(m[1]): m[2] for w in all_ if (m := re.fullmatch(r"손님 (\d+): (.+)", w))}
    return {"day": day, "served": int(line[1]), "due": int(line[2]), "money": money, "molds": molds, "guests": guests, "red": int(shelf[1]), "cream": int(shelf[2]), "room": int(shelf[3]), "xml": xml}
def kept():
    """What is written down (the debug build only): day, money, shelf room, guests come and served, breads sold, won earned and breads burnt today, the molds and the shelf."""
    m = re.search(r'name="stall">([^<]*)<', save())
    if not m or not m[1].startswith("1;"): return None
    p = m[1].split(";"); n = [int(v) for v in p[1:12]]
    return {"day": n[1], "money": n[2], "room": n[3], "arrived": n[4], "served": n[5], "sold": n[7], "earned": n[8], "burnt": n[9], "molds": [tuple(int(v) for v in part.split(".")) for part in p[12].split(",")], "tray": p[13], "raw": m[1]}
def home(): sh("input keyevent 3"); time.sleep(1)
OPEN = "--ez play true --ez ads false"
def back(): sh(f"am start -W -n {PKG}/com.jeiel85.bungeoppang.ui.MainActivity {OPEN}"); time.sleep(1)
def held(xml=None): x = xml or screen(); return all(named(w, x) for w in ("계속하기", "놀이 방법", "소리", "처음 화면으로"))
def go_on(what):
    """계속하기 is touched: three numbers are counted, and then the stall is as it was, with time going by."""
    check(held, f"{what}: the stall is stopped"); tap(find("계속하기")); check(lambda: stall() is not None, f"{what}: and goes on"); time.sleep(2)
def written():
    """What is written down now. The stall writes itself down when it goes out of sight (and when a guest pays, something is bought or a day ends), so it is sent out of sight and fetched back."""
    home(); k = kept(); back(); go_on("away and back"); return k
def start(fresh=False):
    """Opens the stall: as it was left, or `fresh` with nothing written down at all (the debug build only). Gives the stall as it came up."""
    # (Stopped by force, an app is not told: it is sent out of sight first, so that it writes itself down as it would when left.)
    home(); sh(f"am force-stop {PKG}")
    if fresh: subprocess.run(["adb", "shell", f"run-as {PKG} sh -c 'rm -f shared_prefs/play.xml'"], check=True)
    sh(f"am start -W -n {PKG}/com.jeiel85.bungeoppang.ui.MainActivity {OPEN}"); began = time.time(); s = stall()
    while not s:
        if time.time() - began > 40: check(False, "the stall came up")
        time.sleep(1); s = stall()
    return s
def mold(n, xml=None): return (stall(xml) or {"molds": {}})["molds"].get(n)
def until(n, state, seconds):
    """Waits until mold `n` says `state`; gives whether it did."""
    end = time.time() + seconds
    while time.time() < end:
        if mold(n) == state: return True
        time.sleep(.3)
    return False
def keep(until_over=True, most=420, serve=True, pour=True):
    """Keeps the stall the plain way until the day is over (or for `most` seconds): pours into empty molds, turns and takes out what is done, throws away what is burnt, and hands guests their order when the shelf holds it."""
    end = time.time() + most
    while time.time() < end:
        s = stall()
        # (Under the day's end the stall is not there to be read.)
        if named("다음 날", s["xml"] if s else None): return True
        if s is None: continue
        if serve:
            handed = [seat for seat, wants in s["guests"].items() if "건넬 수 있음" in wants]
            for seat in handed: tap(find(f"손님 {seat}: ", s["xml"], starts=True), .1)
            # After handing over, the screen is read anew: the last guest's end of the day may lie over the molds now.
            if handed: continue
        for n, state in s["molds"].items():
            if state == "빈 틀" and not pour: continue
            if state == "빈 틀" or state.endswith("뒤집을 때") or state.endswith("꺼낼 때") or state.endswith("탐"): tap(find(f"틀 {n}: ", s["xml"], starts=True), .1)
        if not until_over: return False
    return False

if PART in ("", "play"):
    adb("install", "-r", DEBUG); sh("logcat -c")
    sh("settings put global hide_error_dialogs 1")  # dialogs about other apps of the emulator would cover the stall
    sh("cmd overlay enable com.android.internal.systemui.navbar.gestural || true"); time.sleep(3); shell.settle()
    # The first day begins: nobody yet, four empty molds, an empty shelf, and a word on what to do.
    s = start(fresh=True); shot("1-first")
    check(s["day"] == 1 and s["served"] == 0 and s["due"] == 8 and s["money"] == 0, f"the first day begins: {s['day']}, {s['served']}/{s['due']}, {s['money']}")
    check(s["molds"] == {1: "빈 틀", 2: "빈 틀", 3: "빈 틀", 4: "빈 틀"} and s["red"] == 0 and s["room"] == 6, f"four empty molds and an empty shelf with six places: {s['molds']}")
    check(named("빈 틀을 눌러 반죽을 부으세요", s["xml"]) and named("잠깐 멈춤", s["xml"]), "it says what to do, and the button that stops the stall is there")
    check(not named("슈크림", s["xml"]), "there is no cream to choose on the first day")

    # One bread: poured, turned when the side underneath is done, taken out when the other is.
    spot = find("틀 1: ", s["xml"], starts=True); tap(spot); check(lambda: mold(1) == "팥, 굽는 중", "a touch pours batter")
    tap(spot); check(mold(1) == "팥, 굽는 중", "too early, a touch does nothing")
    check(until(1, "팥, 뒤집을 때", 12), "after a while the side underneath is done"); shot("2-ready"); tap(spot); check(lambda: mold(1) == "팥, 뒤집음, 굽는 중", "a touch turns it")
    check(until(1, "팥, 뒤집음, 꺼낼 때", 12), "and after a while the other side is done"); tap(spot)
    check(lambda: (stall() or {}).get("red") == 1 and mold(1) == "빈 틀" and named("선반 1: 팥"), "a touch takes it out onto the shelf")
    check(lambda: bool((stall() or {"guests": {}})["guests"]), "a guest has come by now", 12)

    # The shelf fills, and no further: nobody is served, so breads pile up. A bread is eaten to make room.
    end = time.time() + 150
    while (stall() or {"red": 0})["red"] < 6 and time.time() < end: keep(until_over=False, serve=False)
    s = stall(); check(s["red"] == 6 and s["served"] == 0, f"six breads on the shelf, nobody served yet: {s['red']}, {s['served']}"); shot("3-full")
    # (A bread that has only just become done is taken for this: one that was done long ago might burn before the script has finished looking at it.)
    end = time.time() + 90; ready = None; before = {}
    while ready is None and time.time() < end:
        s = stall()
        if s is None: continue
        for n, w in s["molds"].items():
            if w.endswith("꺼낼 때") and before.get(n, "").endswith("뒤집음, 굽는 중"): ready = n; break
            if w == "빈 틀" or w.endswith("뒤집을 때") or w.endswith("탐"): tap(find(f"틀 {n}: ", s["xml"], starts=True), .1)
        before = s["molds"]
    check(ready is not None, "another bread is done while the shelf is full"); spot = find(f"틀 {ready}: ", s["xml"], starts=True); tap(spot)
    s = stall(); check(s["molds"][ready].endswith("꺼낼 때") and s["red"] == 6, f"it stays in its mold: the shelf has no room: {s['molds'][ready]}")
    tap(find("선반 1: 팥", s["xml"])); tap(spot); check(lambda: (stall() or {}).get("red") == 6 and mold(ready) != "팥, 뒤집음, 꺼낼 때", "a touch on a bread on the shelf eats it, and now the bread comes out")
    k = written(); check(k is not None and len(k["tray"]) == 12 and k["served"] == 0, f"the shelf as written down: {k and k['tray']}")

    # Guests are handed their order and pay; the day is over when the last has been served.
    check(keep(), "the day can be kept to its end"); xml = screen(); shot("4-day-over")
    check(named("1일째 끝", xml) and named("다음 날", xml), "the end of the day is told")
    def told(what, unit): return next((int(m[1].replace(",", "")) for w in said(xml) if (m := re.fullmatch(rf"{what} ([\d,]+){unit}", w))), None)
    sold, earned, money = told("판 붕어빵", "개"), told("번 돈", "원"), told("가진 돈", "원"); check(None not in (sold, earned, money), f"what was sold and earned is told: {sold}, {earned}, {money}")
    check(sold >= 8 and 400 * sold <= earned <= 700 * sold and money == earned, f"each bread sold for 700 won, a dark one for 400: {sold} breads, {earned} won")
    if kept(): check(kept()["served"] == 8 and kept()["sold"] == sold and kept()["money"] == money, f"and it is written down: {kept()['raw'][:60]}")

    # Money buys a longer shelf (the first day earns enough for it), and the next day begins clean with more guests.
    if money >= 4000:
        tap(find("선반 넓히기 4,000원", xml)); check(lambda: named("지금 8자리") and named(f"가진 돈 {money - 4000:,}원"), "a longer shelf can be bought"); money -= 4000
    check(box("틀 하나 더 6,000원") is not None or money >= 6000, "a mold costs more than is left"); shot("5-bought")
    tap(find("다음 날")); s = None
    check(lambda: (stall() or {}).get("day") == 2, "the next day begins"); s = stall()
    check(s["served"] == 0 and s["due"] == 10 and s["money"] == money and s["red"] == 0 and all(w == "빈 틀" for w in s["molds"].values()), f"clean, with more guests to come and the money kept: {s['due']}, {s['money']}")

    # Left on the fire, a bread burns and is thrown away. Time only goes on while the stall is on the screen.
    spot = find("틀 2: ", s["xml"], starts=True); tap(spot); time.sleep(3); home(); time.sleep(21); back(); check(stall() is None, "come back to, the stall is stopped, and nothing of it can be touched"); go_on("away for a while")
    check(mold(2) in ("팥, 굽는 중", "팥, 뒤집을 때"), f"away for longer than a bread takes to burn, it has not burnt: {mold(2)}")
    check(until(2, "팥, 탐", 30), "left on the fire in sight, it burns"); shot("6-burnt"); tap(spot); check(lambda: mold(2) == "빈 틀", "a touch throws it away")
    k = written(); check(k is not None and k["burnt"] == 1, f"and it is counted: {k and k['burnt']}")

    # Kept: closed and opened again in the middle of a day, the stall is as it was, breads in the molds and all.
    tap(find("틀 3: ", starts=True)); time.sleep(1); before = stall(); s = start()
    check(s["day"] == 2 and s["money"] == money and s["room"] == before["room"] and s["molds"].get(3, "").startswith("팥") and s["served"] == before["served"], f"the stall is kept as it was: {s['molds']}")

    # Stopped by its button, by back, and by the shade of the system: nothing bakes meanwhile. How to play and the sound are there; back closes one slip after the other.
    tap(find("잠깐 멈춤")); check(held, "the button stops the stall"); shot("7-paused")
    tap(find("놀이 방법")); check(lambda: "빈 틀을 누르면" in screen() and named("닫기") and not held(), "how to play opens"); sh("input keyevent 4"); check(held, "and the back key closes it")
    def sound(): m = re.search(r'name="sound" value="(true|false)"', save()); return m and m[1]
    tap(find("소리")); check(lambda: sound() == "false", "the sound can be turned off, and that is written down"); tap(find("소리")); check(lambda: sound() == "true", "and on again")
    was = kept(); time.sleep(4); check(kept()["raw"] == was["raw"], "stopped, nothing goes on"); sh("input keyevent 4"); check(lambda: stall() is not None, "back goes on with it"); time.sleep(2)
    sh("input keyevent 4"); check(held, "and back stops it"); go_on("stopped by back")
    sh("cmd statusbar expand-notifications"); time.sleep(2); sh("cmd statusbar collapse"); check(held, "the shade of the system stops it", 12); go_on("stopped by the shade")
    # Left for the title and gone on with, it is the same stall.
    sh("input keyevent 4"); check(held, "stopped to be left"); was = kept(); tap(find("처음 화면으로")); check(lambda: named("이어 하기") and named("새로 하기"), "the title offers to go on, and a new stall"); time.sleep(1.2); shot("7-title")
    check(kept()["raw"] == was["raw"], "what is written down is as it was"); tap(find("이어 하기")); check(lambda: (stall() or {}).get("day") == 2, "it is the same stall"); time.sleep(2.5); s = stall()
    check(s["money"] == was["money"] and s["served"] == was["served"] and s["room"] == was["room"], f"with its money and its shelf: {s['money']}, {s['room']}")

    # Other shapes of screen: on its side, a short window, a narrow one, and large letters. Everything stays on the screen and a mold can still be touched.
    def fits(what, width, height):
        s = start(); xml = s["xml"]
        names = [f"틀 {n}: " for n in s["molds"]] + ["선반: ", "잠깐 멈춤"] + [w for w in said(xml) if re.match(r"(손님|빈 자리) \d", w)]
        spots = [box(w, xml, starts=True) for w in names]
        for w, b in zip(names, spots): check(b and 0 <= b[0] < b[2] <= width and 0 <= b[1] < b[3] <= height and b[2] - b[0] >= 80 and b[3] - b[1] >= 60, f"{what}: {w} is on the screen and large enough to touch: {b}")
        molds = spots[:len(s["molds"])]; over = [(i, j) for i, a in enumerate(molds) for j, b in enumerate(molds) if i < j and a[0] < b[2] - 2 and b[0] < a[2] - 2 and a[1] < b[3] - 2 and b[1] < a[3] - 2]
        check(not over, f"{what}: no mold lies on another: {over}")
        n = next((n for n, w in s["molds"].items() if w == "빈 틀"), None)
        if n: tap(find(f"틀 {n}: ", xml, starts=True)); check(lambda: mold(n) == "팥, 굽는 중", f"{what}: batter can still be poured")
        shot(what.replace(" ", "-")); keep(until_over=False)
        sh("input keyevent 4"); check(held, f"{what}: it can be stopped"); xml = screen()
        for w in ("계속하기", "처음 화면으로"): b = box(w, xml); check(b and 0 <= b[0] < b[2] <= width and 0 <= b[1] < b[3] <= height, f"{what}: {w} is on the screen: {b}")
    shell.turn(1); time.sleep(2); fits("on its side", 2400, 1080)
    shell.turn(0); time.sleep(2)
    sh("wm size 1080x1300"); time.sleep(2); fits("short window", 1080, 1300)
    sh("wm size 720x1600"); time.sleep(2); fits("narrow window", 720, 1600)
    sh("wm size reset; settings put system font_scale 1.3"); time.sleep(2); fits("large letters", 1080, 2400)
    sh("settings put system font_scale 1.0")

    crashes = adb("logcat", "-b", "crash", "-d"); (OUT / "crashes.txt").write_text(crashes, "utf-8")
    check("com.jeiel85.bungeoppang" not in crashes, "the stall never crashed")

if PART in ("", "shell"):
    # A new stall begins one guest from the end of its first day here: they stand at the second seat, and what they want lies on the shelf.
    LAST = "1;7;1;6300;6;8;7;0;9;6300;0;9;0.0.0.0,0.0.0.0,0.0.0.0,0.0.0.0;0g0g;1.1.2.0"
    def begin():
        p = shell.wait(lambda: find("틀 1: ", starts=True), 10); shell.check(p is not None, "the first mold is there"); tap(p); shell.check(lambda: mold(1) == "팥, 굽는 중", "batter is poured")
    def finish():
        p = shell.wait(lambda: find("손님 2: 팥 2개, 건넬 수 있음"), 10); shell.check(p is not None, "the last guest of the day stands there"); tap(p); shell.check(lambda: named("1일째 끝"), "served, and the day is over")
    def released():
        # (Nothing is written down for this one: a bread is baked and sold from the very beginning.)
        end = time.time() + 120
        while (stall() or {"served": 0})["served"] < 1 and time.time() < end: keep(until_over=False)
        s = stall(); shell.check(s is not None and s["served"] >= 1 and s["money"] >= 400, f"the release build bakes and sells: {s and (s['served'], s['money'])}")
    shell.run(shell.Game(tag="bungeoppang", name="붕어빵", out=OUT, debug=DEBUG, release=RELEASE, how=["빈 틀을 누르면", "초록 칸에 오면", "손님을 눌러 건네요"], rules="빈 틀을 누르면 반죽을 부어요.", begin=begin, finish=finish, again="다음 날",
                         own=f"--es from '{LAST}'", asks=("새로 시작할까요?", "새로 시작"), lasts=True, playing=lambda xml: shell.named("틀 1: ", xml, starts=True), released=released))
print("all good", flush=True)
