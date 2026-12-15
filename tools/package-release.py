"""Package only redistributable files from a successful release build."""
from hashlib import sha256
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo
import tempfile

from setup import APK, JOURNAL, PATCHES, RELAY, release

ROOT = Path(__file__).resolve().parents[1]
BUILD = ROOT / "build"
OUTPUT = BUILD / "HK-Map-Atlas.zip"
FOLDER = OUTPUT.stem


def checksum(name, contents):
    return f"{sha256(contents).hexdigest()}  {name}\n"


def assemble():
    sources = {
        "START-HERE.md": ROOT / "docs/quick-start.md",
        "LICENSE": ROOT / "LICENSE",
        "setup.py": ROOT / "tools/setup.py",
        "assets/passages.txt": ROOT / "assets/passages.txt",
        "assets/LICENSE-RandomizerMod.txt": ROOT / "assets/LICENSE-RandomizerMod.txt",
        "tools/prepare-passages.py": ROOT / "tools/prepare-passages.py",
        APK: BUILD / "hk-map-release.apk", RELAY: BUILD / RELAY, JOURNAL: BUILD / JOURNAL,
        **{name: BUILD / "capture-compass" / name for name in PATCHES},
    }
    contents = {name: path.read_bytes() for name, path in sorted(sources.items())}
    for name in PATCHES:
        if not contents[name].startswith(b"IPS32") or not contents[name].endswith(b"EEOF"):
            raise ValueError("Invalid IPS32 file " + name)
    for name in (RELAY, JOURNAL):
        if contents[name][:6] != b"\x7fELF\x02\x01" or contents[name][18:20] != b"\xb7\x00":
            raise ValueError("Expected a 64-bit ARM helper " + name)
    contents["SHA256SUMS"] = "".join(checksum(k, v) for k, v in contents.items()).encode()
    with tempfile.TemporaryDirectory(dir=BUILD) as tmp:
        archive = Path(tmp) / OUTPUT.name
        with ZipFile(archive, "w") as bundle:
            for name, blob in contents.items():
                item = ZipInfo(FOLDER + "/" + name)
                item.create_system = 3
                item.external_attr = (0o100755 if name in (RELAY, JOURNAL, "setup.py") else 0o100644) << 16
                bundle.writestr(item, blob, compress_type=ZIP_DEFLATED)
        with ZipFile(archive) as bundle:
            bundle.extractall(tmp)
        release(Path(tmp) / FOLDER)
        archive.replace(OUTPUT)
    digest = checksum(OUTPUT.name, OUTPUT.read_bytes())
    OUTPUT.with_suffix(".zip.sha256").write_text(digest, encoding="ascii")
    print(digest, end="")


if __name__ == "__main__":
    assemble()
