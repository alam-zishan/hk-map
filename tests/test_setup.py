"""Release installer checks. No connected device, game files or real adb needed."""
import argparse
import hashlib
import importlib.util
import io
from contextlib import redirect_stdout
from pathlib import Path
import shlex
import tempfile
import unittest
from unittest.mock import patch


spec = importlib.util.spec_from_file_location("atlas_setup", Path(__file__).resolve().parents[1] / "tools/setup.py")
app = importlib.util.module_from_spec(spec)
spec.loader.exec_module(app)
PACKAGE = "dev.eden.eden_emulator"
FILES = f"/sdcard/Android/data/{PACKAGE}/files"
SAVE = f"{FILES}/nand/user/save/0001/AABB/{app.TITLE}"
SCREENS = 'Display id 0: DisplayInfo{"Main"}\n  Display id 7: DisplayInfo{"Second", state ON}'
LOG = (f"MC Renderer.gpu_accuracy: High\nPatchExeFS: Patching ExeFS for title_id={app.TITLE}\n" +
       "\n".join(f"HasNSOPatch: Querying NSO patch existence for build_id={build}, name={name}"
                 for name, build in app.BUILDS.items()))
NAMES = [app.APK, app.RELAY, app.JOURNAL, *app.PATCHES]
HASHES = {name: hashlib.sha256(name.encode()).hexdigest() for name in NAMES}


class Android:
    def __init__(self, status="current"):
        self.status = status
        self.commands = []
        self.saves = SAVE + "/user2.dat"
        self.apk = status != "new"
        self.processes = {}
        self.service = False

    def run(self, *args):
        self.commands.append(args)
        if args[0] == "install":
            self.apk = True
            return "Success"
        if args[0] != "push":
            raise AssertionError(args)

    def shell(self, command):
        self.commands.append(command)
        if command.startswith("getprop ro.build"): return "33"
        if command.startswith("getprop ro.product"): return "arm64-v8a,armeabi-v7a"
        if command == "cmd display get-displays": return SCREENS
        if command == "pm list packages": return f"package:{PACKAGE}"
        if command.startswith("pm list packages -U"): return f"package:{app.APP} uid:10345"
        if command.startswith("pm path"): return "package:/data/app/atlas/base.apk" if self.apk else ""
        if command.startswith("grep -Ei"): return LOG
        if command.startswith("ls -d"): return self.saves
        if command.startswith("if [ -e "):
            if self.status == "new": return ""
            files = [".", "./exefs", *("./exefs/" + Path(name).name for name in app.PATCHES)]
            if self.status == "conflict": files.append("./exefs/unknown.ips")
            return "\n".join(files)
        if command.startswith("sha256sum "):
            path = shlex.split(command)[1]
            if path.endswith(".apk"): return HASHES[app.APK]
            if self.status == "update" and ".new-" not in path and "hk-map-stage-" not in path:
                return "old"
            return next(value for name, value in HASHES.items() if Path(name).name in path)
        if command.startswith("if [ -f "): return "yes" if self.status != "new" else ""
        if command.startswith("pidof "):
            name = command.split()[1]
            return self.processes.get(name, [""])[0]
        if command.startswith("tr ") and "/cmdline" in command:
            return next("\n".join(argv) for pid, *argv in self.processes.values() if f"/{pid}/" in command)
        if command.startswith("tr ") and "/environ" in command:
            return f"HK_MAP_EDEN_IMAGE_LOG={FILES}/log/eden_log.txt\nHK_MAP_CONTROLLER=auto"
        if command.startswith("kill "):
            name = next(key for key, row in self.processes.items() if row[0] == command.split()[1])
            del self.processes[name]
            return ""
        if "nohup " in command:
            argv = shlex.split(command.split("nohup ")[1].split(" </dev/null")[0])
            self.processes[Path(argv[0]).name] = [str(200 + len(self.processes)), *argv]
            return ""
        if command.startswith("dumpsys activity services"): return "ServiceRecord MapService" if self.service else ""
        if command.startswith(("mkdir ", "mv ", "chmod ", "dumpsys activity activities", "appops ", "am start ")):
            return ""
        raise AssertionError(command)


class SetupTest(unittest.TestCase):
    def run_setup(self, phone, action="install", **options):
        args = argparse.Namespace(action=action, controller="auto", display=None, eden_user=None,
                                  no_journal=False, eden_package=None)
        vars(args).update(options)
        with redirect_stdout(io.StringIO()), patch.object(app.time, "sleep"):
            app.setup(phone, args, HASHES, Path("Extracted Atlas"))
        return "\n".join(map(str, phone.commands))

    def test_bundle(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            for name in NAMES:
                path = root / name
                path.parent.mkdir(exist_ok=True, parents=True)
                path.write_text(name, encoding="utf-8")
            (root / "SHA256SUMS").write_text("".join(f"{HASHES[k]}  {k}\n" for k in NAMES))
            self.assertEqual(app.release(root), HASHES)
            (root / app.PATCHES[2]).write_bytes(b"changed")
            with self.assertRaisesRegex(app.SetupError, "damaged"):
                app.release(root)

    def test_devices(self):
        devices = "List of devices attached\nabc\tdevice\n"
        self.assertEqual(app.device(devices, None), "abc")
        devices += "localhost:5555\tdevice\n"
        with self.assertRaisesRegex(app.SetupError, "serial"):
            app.device(devices, None)
        self.assertEqual(app.device(devices, "localhost:5555"), "localhost:5555")
        with self.assertRaisesRegex(app.SetupError, "USB debugging"):
            app.device("abc\tunauthorized", None)

    def test_screens_and_packages(self):
        displays = SCREENS + "\nDisplay id 3: DisplayInfo{state ON}"
        with self.assertRaises(app.SetupError): app.display(displays, None)
        with self.assertRaises(app.SetupError): app.display(displays, 0)
        self.assertEqual(app.display(displays, 3), 3)
        self.assertEqual(app.display(displays.replace("3: DisplayInfo{state ON", "3: DisplayInfo{state OFF"), None), 7)
        packages = f"package:{PACKAGE}\npackage:dev.eden.debug"
        with self.assertRaises(app.SetupError): app.eden_package(packages, None)
        self.assertEqual(app.eden_package(packages, "dev.eden.debug"), "dev.eden.debug")
        with self.assertRaises(app.SetupError): app.eden_package(packages, "dev.eden.debug; echo")

    def test_latest_game_only(self):
        for bad in (LOG.replace(app.TITLE, "OTHER"), LOG.replace(app.BUILDS["sdk"], "abcd"),
                    LOG.replace(app.BUILDS["main"], "abcd")):
            with self.assertRaises(app.SetupError):
                app.check_game(LOG + "\n" + bad)

    def test_read_only(self):
        commands = self.run_setup(Android(), "check")
        for word in ("push", "install", "nohup", "appops", "am start", "kill ", "mv "):
            self.assertNotIn(word, commands)

    def test_closed_game_history(self):
        phone = Android("new")
        original = phone.shell
        last = "mLastPausedActivity: ActivityRecord{old u0 eden/.EmulationActivity} t-1 f}}"
        last += "\n    source=ActivityRecord{old u0 eden/.EmulationActivity} t94} SCREEN_ORIENTATION_SENSOR_LANDSCAPE"
        current = last + "\n* Hist #0: ActivityRecord{live u0 eden/.EmulationActivity} t94}"
        phone.shell = lambda command: current if command.startswith("dumpsys activity activities") else original(command)
        with self.assertRaisesRegex(app.SetupError, "Exit the game"):
            self.run_setup(phone)
        phone.shell = lambda command: last if command.startswith("dumpsys activity activities") else original(command)
        self.run_setup(phone)

    def test_first_install_and_reboot(self):
        phone = Android("new")
        commands = self.run_setup(phone, controller="event9")
        self.assertIn("('install', '-r',", commands)
        self.assertEqual(commands.count("('push'"), 6)
        self.assertIn("HK_MAP_CONTROLLER=event9", commands)
        self.assertIn("am start --display 7 --ei display_id 7", commands)
        self.assertEqual(phone.processes[app.JOURNAL][2:], [SAVE, "10345"])
        commands = self.run_setup(Android(), "start", controller="off")
        self.assertIn("HK_MAP_CONTROLLER=off", commands)
        self.assertNotIn("('push'", commands)
        self.assertNotIn("('install'", commands)
        self.assertNotIn("Patching ExeFS", commands)

    def test_other_users(self):
        phone = Android()
        phone.saves += "\n" + SAVE + "/user1.dat\n" + SAVE.replace("AABB", "CCCC") + "/user1.dat"
        self.run_setup(phone, "start")
        self.assertNotIn(app.JOURNAL, phone.processes)
        self.run_setup(phone, "start", eden_user="aabb")
        self.assertEqual(phone.processes[app.JOURNAL][2:], [SAVE, "10345"])

    def test_optional_journal(self):
        phone = Android()
        self.run_setup(phone)
        phone.commands.clear()
        commands = self.run_setup(phone, "start", no_journal=True)
        self.assertNotIn("/nand/user/save", commands)
        self.assertNotIn(app.JOURNAL, phone.processes)
        self.assertIn(app.RELAY, phone.processes)
        phone.processes[app.JOURNAL] = ["88", f"{app.TMP}/{app.JOURNAL}", SAVE, "10456"]
        self.run_setup(phone, "start")
        self.assertNotIn("kill 88", phone.commands)
        self.assertEqual(phone.processes[app.JOURNAL][-1], "10456")

    def test_platform_and_signature(self):
        for outputs in (["32", "arm64-v8a"], ["33", "x86_64"]):
            phone = Android()
            with patch.object(phone, "shell", side_effect=outputs):
                with self.assertRaisesRegex(app.SetupError, "Android 13"):
                    self.run_setup(phone)
        phone = Android("new")
        with patch.object(phone, "run", return_value="Failure [INSTALL_FAILED_UPDATE_INCOMPATIBLE]") as run:
            with self.assertRaisesRegex(app.SetupError, "signing key"):
                self.run_setup(phone)
        run.assert_called_once_with("install", "-r", str(Path("Extracted Atlas") / app.APK))

    def test_failed_transfer_preserves_installed_files(self):
        phone = Android("update")
        with patch.object(app, "matches", return_value=False):
            with self.assertRaisesRegex(app.SetupError, "Existing add-ons were preserved"):
                app.install_mod(phone, Path("Atlas"), FILES + "/load/" + app.TITLE, FILES,
                                HASHES, "update", "test")
        self.assertNotIn("mv ", str(phone.commands))

    def test_update_and_idempotence(self):
        phone = Android("update")
        phone.processes[app.RELAY] = ["555", f"{app.TMP}/{app.RELAY}"]
        commands = self.run_setup(phone)
        self.assertIn("kill 555", commands)
        self.assertIn("hk-map-backup-", commands)
        for name in (app.RELAY, app.JOURNAL):
            self.assertIn(name + ".backup-", commands)
        phone.commands.clear()
        phone.status = "current"
        phone.service = True
        commands = self.run_setup(phone)
        for word in ("push", "install", "nohup", "kill ", "mv ", "am start"):
            self.assertNotIn(word, commands)

    def test_unknown_mod_and_process(self):
        phone = Android("conflict")
        with self.assertRaisesRegex(app.SetupError, "unexpected files"):
            self.run_setup(phone)
        self.assertFalse(any(isinstance(row, tuple) for row in phone.commands))
        phone = Android()
        phone.processes[app.RELAY] = ["333", "/different/hk-map-relay"]
        with self.assertRaisesRegex(app.SetupError, "Unknown process"):
            self.run_setup(phone)
        self.assertNotIn("kill 333", phone.commands)


if __name__ == "__main__":
    unittest.main()
