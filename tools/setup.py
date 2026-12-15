#!/usr/bin/env python3
"""Install HK Map Atlas from an extracted release or start it after a reboot."""
import argparse
import hashlib
import os
from pathlib import Path
import re
import secrets
from shlex import quote
import shutil
import subprocess
import sys
import time

ROOT = Path(__file__).resolve().parent
APP = "dev.hkmap.atlas"
APK = "hk-map-atlas.apk"
RELAY, JOURNAL = "hk-map-relay", "hk-map-journal"
TMP = "/data/local/tmp"
TITLE = "0100633007D48000"
BUILDS = {
    "main": "155C8506C654FB4DB14CC3AA668D029E",
    "rtld": "0923E361F72CAD629BD0149FC54D62255DF7A871",
    "subsdk0": "80D47EC27D36E0FE5B5643C07D7065131F1215DF",
    "sdk": "8BB65519BC6399AB432E0BA7CDB16E2B0C16A6D8",
}
MOD = "HK Map Live"
PATCHES = [f"{MOD}/exefs/{key}.ips" for key in BUILDS.values()]


class SetupError(Exception):
    pass


def release(root):
    manifest = root / "SHA256SUMS"
    if not manifest.is_file():
        raise SetupError("Extract the full Atlas release ZIP and run setup.py from that folder.")
    hashes = {}
    for line in manifest.read_text(encoding="utf-8").splitlines():
        match = re.fullmatch(r"([0-9a-fA-F]{64}) [ *](?:\./)?(.+)", line)
        if not match or match[2] in hashes:
            raise SetupError("Invalid SHA256SUMS. Extract a fresh release ZIP.")
        hashes[match[2]] = match[1].lower()
    for name in [APK, RELAY, JOURNAL, *PATCHES]:
        path = root / name
        if not path.is_file() or hashlib.sha256(path.read_bytes()).hexdigest() != hashes.get(name):
            raise SetupError(f"Missing or damaged {name}. Extract a fresh release ZIP.")
    return hashes


def find_adb(explicit):
    if explicit:
        path = shutil.which(explicit)
    else:
        path = shutil.which("adb")
        sdk_dirs = [os.environ.get("ANDROID_HOME"), os.environ.get("ANDROID_SDK_ROOT"),
                    Path.home() / "Library/Android/sdk", Path.home() / "Android/Sdk",
                    Path.home() / "AppData/Local/Android/Sdk", ROOT]
        for sdk in sdk_dirs:
            if not path and sdk:
                exe = "adb.exe" if os.name == "nt" else "adb"
                path = shutil.which(str(Path(sdk) / "platform-tools" / exe))
    if not path:
        raise SetupError("Install Android SDK Platform-Tools. Add adb to PATH or use --adb PATH.")
    return path


def device(output, serial):
    states = {}
    for line in output.splitlines():
        fields = line.split()
        if len(fields) >= 2 and fields[1] in ("device", "offline", "unauthorized"):
            states[fields[0]] = fields[1]
    online = [key for key, state in states.items() if state == "device"]
    if serial and serial not in states:
        raise SetupError("Device not found. Check adb devices and --serial.")
    if serial:
        states = {serial: states[serial]}
    if "unauthorized" in states.values() and (serial or not online):
        raise SetupError("Unlock Android and accept the USB debugging prompt, then run setup again.")
    if (serial and states[serial] != "device") or not online:
        raise SetupError("No online device. Enable USB debugging and reconnect the USB data cable.")
    if not serial and len(online) != 1:
        raise SetupError("Several devices are connected. Use --serial with one of " + ", ".join(online))
    return serial or online[0]


class Adb:
    def __init__(self, executable, serial):
        self.command = [executable]
        self.command.extend(["-s", device(self.run("devices"), serial)])

    def run(self, *args):
        result = subprocess.run([*self.command, *args], capture_output=True, encoding="utf-8",
                                errors="replace", timeout=120)
        if result.returncode:
            detail = (result.stderr.strip() or result.stdout.strip())[-500:]
            raise SetupError(f"adb {args[0]} failed. {detail}")
        return result.stdout.strip()

    def shell(self, command):
        return self.run("shell", command)


def display(output, requested):
    screens = []
    for line in output.splitlines():
        match = re.match(r"\s*Display id (\d+):", line)
        if match and int(match[1]) and not re.search(r"\bstate OFF\b", line):
            if requested is not None or "type VIRTUAL" not in line:
                screens.append(int(match[1]))
    if requested is not None and requested in screens:
        return requested
    if not screens or requested is not None:
        raise SetupError("Enable the second display and check its ID with adb shell cmd display get-displays.")
    if len(screens) != 1:
        raise SetupError("Choose a screen with --display followed by one of " + ", ".join(map(str, screens)))
    return screens[0]


def eden_package(output, requested):
    packages = re.findall(r"^package:([A-Za-z][\w.]*)$", output, re.M | re.ASCII)
    if requested:
        if requested not in packages:
            raise SetupError("The --eden-package value does not match an installed package.")
        return requested
    found = [name for name in packages if re.search(r"(^|\.)eden([_.]|$)", name, re.I)]
    if len(found) != 1:
        names = " Found " + ", ".join(found) + "." if found else ""
        raise SetupError("Install Eden or choose its package with --eden-package." + names)
    return found[0]


def check_game(log):
    # Keep the latest launch separate. A prior game can share some of the modules.
    launches = re.split(r"Patching ExeFS for title_id=([^\s,]*)", log, flags=re.I)
    tip = "Set GPU Mode to Accurate for Hollow Knight 1.3.2.9, launch it in Eden, then exit the game."
    if len(launches) < 3 or launches[-2].upper() != TITLE:
        raise SetupError("The latest launch in Eden's log is missing or is a different game. " + tip)
    modules = {}
    for line in launches[-1].splitlines():
        name = re.search(r"\bname=(\w+)", line)
        build = re.search(r"\bbuild_id=([0-9a-f]+)", line, re.I)
        if name and build:
            modules[name[1]] = build[1].upper()
    missing = [name for name, key in BUILDS.items() if modules.get(name) != key]
    if missing:
        raise SetupError("Missing or incompatible game modules " + ", ".join(missing) + ". " + tip)
    accuracy = re.findall(r"Renderer\.gpu_accuracy:\s*(\w+)", launches[-3])
    if not accuracy or accuracy[-1] != "High":
        print("Warning: Set GPU Mode to Accurate for Hollow Knight in Eden to keep map labels aligned.")
    print("Hollow Knight and all four game modules match.")


def save_directory(adb, files, user):
    root = files + "/nand/user/save"
    paths = adb.shell(f"ls -d {quote(root)}/*/*/{TITLE}/user[1-4].dat 2>/dev/null || :")
    options = {}
    pattern = re.escape(root) + r"/[a-fA-F0-9]+/([a-fA-F0-9]+)/" + TITLE + r"/user[1-4]\.dat"
    for path in paths.splitlines():
        match = re.fullmatch(pattern, path)
        if match and (not user or user.lower() == match[1].lower()):
            options[path.rsplit("/", 1)[0]] = match[1]
    if len(options) == 1:
        return next(iter(options))
    if user:
        raise SetupError("No unique save for --eden-user. Check the Eden user folder or use --no-journal.")
    if options:
        print("Saved journal skipped. Choose one Eden user with --eden-user " + " or ".join(options.values()))
    else:
        print("No save found. After saving in the game, run setup.py start for the saved journal.")
    return None


def matches(adb, remote, expected):
    lines = adb.shell(f"sha256sum {quote(remote)}").split()
    return bool(lines and lines[0].lower() == expected)


def mod_status(adb, load, hashes):
    target = quote(load + "/" + MOD)
    listing = adb.shell(f"if [ -e {target} ]; then cd {target} && find .; fi")
    if not listing:
        return "new"
    expected = {".", "./exefs", *("./exefs/" + Path(name).name for name in PATCHES)}
    if set(listing.splitlines()) != expected:
        raise SetupError("Existing HK Map Live folder has unexpected files. Back it up and move it out of Eden's load folder.")
    if all(matches(adb, load + "/" + name, hashes[name]) for name in PATCHES):
        return "current"
    return "update"


def install_mod(adb, root, load, files, hashes, status, token):
    # Stage on the same filesystem, outside Eden's active add-ons.
    stage = files + "/hk-map-stage-" + token
    backup = files + "/hk-map-backup-" + token
    target = load + "/" + MOD
    adb.shell(f"mkdir -p {quote(load)} && mkdir {quote(stage)} && mkdir {quote(stage + '/exefs')}")
    for name in PATCHES:
        dest = stage + "/exefs/" + Path(name).name
        adb.run("push", str(root / name), dest)
        if not matches(adb, dest, hashes[name]):
            raise SetupError("A transferred patch did not match. Existing add-ons were preserved.")
    if status == "update":
        adb.shell(f"mv {quote(target)} {quote(backup)} && "
                  f"(mv {quote(stage)} {quote(target)} || {{ mv {quote(backup)} {quote(target)}; exit 1; }})")
        print("Previous add-on saved at " + backup)
    else:
        adb.shell(f"mv {quote(stage)} {quote(target)}")


def installed(adb, hashes):
    path = adb.shell(f"pm path {APP} || :")
    return path.startswith("package:/") and matches(adb, path[len("package:"):], hashes[APK])


def atlas_uid(adb):
    package = adb.shell(f"pm list packages -U {APP}")
    uid = re.search(r"^package:" + re.escape(APP) + r"\s+uid:(\d+)$", package, re.M)
    if not uid or int(uid[1]) < 10000:
        raise SetupError("Could not verify the Atlas user ID. Run setup.py install.")
    return uid[1]


def running(adb, name):
    pid = adb.shell(f"pidof {name} || :")
    if not pid:
        return None
    if not re.fullmatch(r"[1-9][0-9]+", pid):
        raise SetupError(f"Multiple {name} processes found. Reboot and run setup.py start.")
    command = adb.shell(f"tr '\\000' '\\n' < /proc/{pid}/cmdline").splitlines()
    if len(command) != (1 if name == RELAY else 3) or command[0] != f"{TMP}/{name}":
        raise SetupError(f"Unknown process named {name}. Leaving it alone. Reboot and retry.")
    return pid, command[1:]


def helper(adb, root, name, hashes, install, token, arguments, env="", uid=None):
    path = f"{TMP}/{name}"
    active = running(adb, name)
    if active and name == JOURNAL and active[1][-1] != uid:
        print("A journal reader for another app is running. Reboot and run setup.py install to switch.")
        return
    if not active and arguments is None and not install:
        return
    exists = adb.shell(f"if [ -f {path} ]; then echo yes; fi")
    replace = not exists or not matches(adb, path, hashes[name])
    if replace:
        if not install:
            raise SetupError(f"{name} is missing or outdated. Run setup.py install.")
        stage = f"{path}.new-{token}"
        adb.run("push", str(root / name), stage)
        if not matches(adb, stage, hashes[name]):
            raise SetupError(f"Could not verify the new {name}. Existing helper preserved.")
        adb.shell(f"chmod 755 {stage}")
    restart = active and (replace or active[1] != arguments)
    if active and name == RELAY and not restart:
        settings = adb.shell(f"tr '\\000' '\\n' < /proc/{active[0]}/environ | "
                             "grep -E '^HK_MAP_(CONTROLLER|EDEN_IMAGE_LOG)=' || :")
        current = set(settings.splitlines())
        if not any(entry.startswith("HK_MAP_CONTROLLER=") for entry in current):
            current.add("HK_MAP_CONTROLLER=auto")
        restart = current != set(env.split())
    if restart:
        if running(adb, name) != active:
            raise SetupError(f"{name} changed during setup. Retry.")
        pid = active[0]
        adb.shell(f"kill {pid}")
        for _ in range(30):
            time.sleep(.1)
            if not adb.shell(f"pidof {name} || :"):
                break
        else:
            raise SetupError(f"{name} is still running. Reboot and retry.")
    if replace:
        if exists:
            backup = f"{path}.backup-{token}"
            adb.shell(f"mv {path} {backup} && (mv {stage} {path} || {{ mv {backup} {path}; exit 1; }})")
            print("Previous helper saved at " + backup)
        else:
            adb.shell(f"mv {stage} {path}")
    if arguments is None or (active and not restart):
        return
    args = " ".join(map(quote, arguments))
    adb.shell(f"{env} nohup {path} {args} </dev/null >>{path}.log 2>&1 &")
    time.sleep(.5)
    if not running(adb, name):
        raise SetupError(f"{name} did not start. Check {path}.log on Android.")
    if name == JOURNAL:
        print("The journal follows the active save slot in the selected Eden user folder.")


def setup(adb, args, hashes, root):
    api = adb.shell("getprop ro.build.version.sdk")
    abis = adb.shell("getprop ro.product.cpu.abilist")
    if not api.isdigit() or int(api) < 33 or "arm64-v8a" not in abis.split(","):
        raise SetupError("Atlas requires Android 13 or newer with 64-bit ARM support.")
    screen = display(adb.shell("cmd display get-displays"), args.display)
    package = eden_package(adb.shell("pm list packages"), args.eden_package)
    files = f"/sdcard/Android/data/{package}/files"
    load = files + "/load/" + TITLE
    log = files + "/log/eden_log.txt"
    print(f"Using {package} and display {screen}.")
    if args.action != "start":
        check_game(adb.shell("grep -Ei 'Patching ExeFS for title_id=|build_id=|Renderer.gpu_accuracy:' "
                             f"{quote(log)} | tail -n 128"))
    status = mod_status(adb, load, hashes)
    save = None if args.no_journal else save_directory(adb, files, args.eden_user)
    if args.action == "check":
        print(f"Compatibility checks passed. Add-on status: {status}. No device changes.")
        return
    install = args.action == "install"
    token = secrets.token_hex(6)
    if install and status != "current":
        # Android retains the last paused activity after Eden exits emulation.
        # Live foreground and background tasks still have an ActivityRecord.
        records = adb.shell(f"dumpsys activity activities | grep -F {quote(package + '/')} "
                            "| grep EmulationActivity || :")
        # A display can also retain the closed game's orientation source.
        if any("ActivityRecord{" in row and " t-1 " not in row and "mLastPausedActivity" not in row
               and not (row.lstrip().startswith("source=ActivityRecord{") and " SCREEN_ORIENTATION_" in row)
               for row in records.splitlines()):
            raise SetupError("Exit the game in Eden before changing add-ons. Run setup.py again.")
    if not installed(adb, hashes):
        if not install:
            raise SetupError("Atlas is missing or differs from this release. Run setup.py install.")
        print("Installing Atlas. Existing app data will be kept.")
        try:
            result = adb.run("install", "-r", str(root / APK))
            if "Success" not in result:
                raise SetupError(result)
        except SetupError as error:
            raise SetupError(f"Android could not install Atlas. Check the signing key and version. {error}") from error
        if not installed(adb, hashes):
            raise SetupError("Could not verify the installed APK.")
    uid = atlas_uid(adb)
    if status != "current":
        if not install:
            raise SetupError("The game add-on is missing or outdated. Run setup.py install.")
        install_mod(adb, root, load, files, hashes, status, token)
    print("Checking Atlas helpers.")
    helper(adb, root, RELAY, hashes, install, token, [],
           f"HK_MAP_EDEN_IMAGE_LOG={log} HK_MAP_CONTROLLER={args.controller}")
    helper(adb, root, JOURNAL, hashes, install, token, [save, uid] if save else None, uid=uid)
    try:
        adb.shell(f"appops set {APP} SYSTEM_ALERT_WINDOW allow")
    except SetupError:
        print("Allow Display over other apps for HK Map Atlas if Android asks.")
    if adb.shell(f"dumpsys activity services {APP} | grep ServiceRecord | grep MapService || :"):
        print("Atlas is running. To change screens, turn off the map in Atlas and run setup.py start --display ID.")
    else:
        result = adb.shell(f"am start --display {screen} --ei display_id {screen} "
                           f"-n {APP}/dev.hkmap.companion.SetupActivity")
        if "Error" in result or "Exception" in result:
            raise SetupError("Could not open Atlas on the second display. Open HK Map Atlas there manually.")
        print("On the second screen, enable the map and tap Open on bottom screen.")
    print("In Eden, enable HK Map Live for Hollow Knight, then launch the game.")
    print("After a reboot, run setup.py start before launching the game.")


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action", choices=["install", "check", "start"], nargs="?", default="install",
                        help="Install and open Atlas (default), check compatibility, or start after a reboot")
    parser.add_argument("-s", "--serial", default=os.environ.get("ANDROID_SERIAL"), help="ADB device serial")
    parser.add_argument("--adb", help="Path to the adb executable")
    parser.add_argument("--eden-package", help="Android package name if more than one Eden is installed")
    parser.add_argument("--display", type=int, help="Secondary Android display ID")
    journal = parser.add_mutually_exclusive_group()
    journal.add_argument("--eden-user", help="Eden user directory name if several users have saves")
    journal.add_argument("--no-journal", action="store_true", help="Skip the optional save reader")
    parser.add_argument("--controller", default="auto", help="auto (default), off or eventN")
    args = parser.parse_args(argv)
    if not re.fullmatch(r"auto|off|event[0-9]+", args.controller):
        parser.error("--controller must be auto, off or eventN (for example event3)")
    try:
        hashes = release(ROOT)
        adb = Adb(find_adb(args.adb), args.serial)
        setup(adb, args, hashes, ROOT)
    except (SetupError, OSError, UnicodeError, subprocess.TimeoutExpired) as error:
        print(f"Setup stopped. {error}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
