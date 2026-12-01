"""Check each APK before upload, including native libraries supplied by dependencies."""
import json
import sys
from pathlib import Path
from zipfile import ZipFile

SUPPORTED = {"arm64-v8a", "armeabi-v7a", "x86_64"}


def verify(directory: Path) -> None:
    elements = json.loads((directory / "output-metadata.json").read_text())["elements"]
    artifacts = {e["outputFile"] for e in elements}
    if artifacts != {p.name for p in directory.glob("*.apk")} or not artifacts:
        raise SystemExit(f"{directory}: APK files differ from the build metadata")
    if not any(e["type"] == "UNIVERSAL" for e in elements):
        raise SystemExit(f"{directory}: universal APK missing")
    for element in elements:
        name = element["outputFile"]
        expected = SUPPORTED if element["type"] == "UNIVERSAL" else {
            item["value"] for item in element["filters"] if item["filterType"] == "ABI"
        }
        with ZipFile(directory / name) as apk:
            native = {path for path in apk.namelist() if path.startswith("lib/") and path.endswith(".so")}
        packaged = {path.split("/")[1] for path in native}
        engines = {abi for abi in packaged if f"lib/{abi}/libsudoku_core.so" in native}
        if not expected or not expected <= SUPPORTED or packaged != expected or engines != expected:
            raise SystemExit(f"{name}: expected {sorted(expected)}, native {sorted(packaged)}, engine {sorted(engines)}")
        print(f"{name}: verified {', '.join(sorted(engines))}")


if __name__ == "__main__":
    verify(Path(sys.argv[1]))
