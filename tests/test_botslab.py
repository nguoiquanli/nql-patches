"""Check the Botslab profiles. Optionally supply original 2.31.2 / 2.32.0 / 3.0.0 XAPKs.
Run python3 tests/test_botslab.py [Botslab.xapk ...] from the repository root.
No Android SDK or application binaries are included.
"""
from io import BytesIO
from itertools import product
import shutil
import subprocess
from tempfile import TemporaryDirectory
from pathlib import Path
import re
import sys
from zipfile import ZipFile

source = Path("patches/src/main/kotlin/cv/nguoiquanli/nqlpatches/patches/botslab/BotslabUi.kt")
text = source.read_text()
profiles = {}
for version, blob in re.findall(r"private val v(\d+) = mapOf\((.*?)\n    \)", text, re.S):
    profiles[version] = {
        feature: [tuple(int(n, 16) for n in row.split()) for row in lines.strip().splitlines()]
        for feature, lines in re.findall(r'"(\w+)" to """(.*?)"""', blob, re.S)
    }


def signed(value, bits):
    sign = 1 << (bits - 1)
    return (value & (sign - 1)) - (value & sign)


def drawer(table, enabled, entry, name, pool, compact=False):
    # Interpret the small leaf predicate, using synthetic heap addresses and pool
    # offsets obtained independently from _DrawerIcon. Unexpected loads are errors.
    code = {pc: op for key in ["ROW_LOOP", *enabled] for pc, _, op in table[key]}
    registers = [0] * 32
    registers[0], registers[27], registers[28], registers[29] = 101, 0, 1, 201
    key = name.encode("ascii")
    model_id = (1 << 32) + 301
    memory = {128: 301, 185: 7}
    if compact:
        registers[3], registers[2], memory[169] = 101, 7, 101
    for addr, data in [(model_id, key), (401, b"my_order"), (501, b"activity_service")]:
        memory[addr + 7] = len(data) * 2
        for i in range(0, len(data), 8):
            memory[addr + 15 + i] = int.from_bytes(data[i:i + 8], "little")
    memory[pool[0]], memory[pool[1]] = 401, 501
    pc = entry
    equal = None
    for _ in range(32):
        op = code[pc]
        base, dest = (op >> 5) & 31, op & 31
        imm = (op >> 10) & 4095
        target = pc + 4
        if op >> 26 in (5, 37):
            if op >> 26 == 37:
                registers[30] = target
            target = pc + 4 * signed(op, 26)
        elif op >> 24 == 0x54:
            assert dest in (0, 1) and equal is not None
            if equal == (dest == 0):
                target = pc + 4 * signed(op >> 5, 19)
        elif op == 0xd65f03c0:
            if compact:
                assert registers[30] in (entry + 4, entry - 64)
                skip = registers[30] == entry - 64
                if skip:
                    assert registers[2] == 8 and registers[0] == 101
                else:
                    assert memory[185] == 101
                return skip
            assert memory[169] == 101 and registers[30] in (entry + 4, entry + 160)
            skip = registers[30] == entry + 160
            assert not skip or registers[4] == 7
            return skip
        elif op == 0xf81f03a3:
            memory[registers[29] - 16] = registers[3]
        elif op == 0xd10113de:
            registers[30] -= imm
        elif op == 0xeb05009f:
            equal = registers[4] == registers[5]
        elif op == 0xf81e03a0:
            memory[registers[29] - 32] = registers[0]
        elif op >> 21 in (0xf8400000 >> 21, 0xb8400000 >> 21):
            registers[dest] = memory[registers[base] + signed(op >> 12, 9)]
        elif op >> 22 == 0xf9400000 >> 22:
            registers[dest] = memory[registers[base] + 8 * imm]
        elif op == 0x8b1c8021:
            registers[1] += registers[28] << 32
        elif op >> 23 == 0x91000000 >> 23:
            registers[dest] = registers[base] + (imm << (12 if op & (1 << 22) else 0))
        elif op >> 22 == 0xf1000000 >> 22:
            equal = registers[base] == imm
        elif op == 0xeb04007f:
            equal = registers[3] == registers[4]
        else:
            assert op == 0xd503201f, hex(op)
        pc = target
    raise AssertionError("Drawer predicate did not terminate")


def tests():
    assert set(profiles) == {"232", "300"}
    assert profiles["232"].keys() == profiles["300"].keys()
    for version, table in profiles.items():
        sites = {}
        for key, edits in table.items():
            for at, before, after in edits:
                assert at % 4 == 0 and before != after
                if at in sites:
                    assert key in ("ORDERS", "OFFERS") and sites[at] == before == 0xd503201f
                sites[at] = after
        # Both list lengths are tagged Smis. Every retained sliver gets its own slot.
        moves = [op for _, _, op in table["BANNERS"]]
        assert moves[0] == 0xd2800182 and moves[-1] == 0xd2800180
        assert [(op >> 12) & 511 for op in moves[2:-1]] == [23, 27, 31, 35]
        entries = [pc for pc, _, op in table["ROW_LOOP"] if op >> 26 == 37]
        assert len(entries) == 3
        pool = {"232": (0x1eb50, 0x23e5b0), "300": (0x1ed98, 0x2478e0)}[version]
        for orders, offers in product([False, True], repeat=2):
            flags = (["ORDERS"] if orders else []) + (["OFFERS"] if offers else [])
            for entry in entries:
                for key in ("my_order", "activity_service", "device_share", "about_app", "other_settings",
                            "my_order_more", "my_order_extra__", "activity_foobarX", "12345678_service",
                            "help_feedback", "message_setting", "my_other", ""):
                    expect = (orders and key == "my_order") or (offers and key == "activity_service")
                    assert drawer(table, flags, entry, key, pool) == expect
        print(version, "independent drawer flags and packed slivers OK")


def compact_drawer(folder):
    table = {}
    for key in ("ROW_LOOP", "ORDERS", "OFFERS", "BANNERS"):
        table[key] = [tuple(int(n, 16) for n in row.split())
                      for row in (folder / key).read_text().splitlines()]
    moves = [op for _, _, op in table["BANNERS"]]
    assert moves[0] == 0xd28001c2 and moves[2] == 0xd28001c0
    assert [(op >> 12) & 511 for op in moves[3:]] == [19, 23, 27, 31, 35, 39]
    entries = [pc for pc, _, op in table["ROW_LOOP"] if op >> 26 == 37]
    assert len(entries) == 2
    for orders, offers in product([False, True], repeat=2):
        flags = (["ORDERS"] if orders else []) + (["OFFERS"] if offers else [])
        for entry in entries:
            for name in ("my_order", "activity_service", "device_share", "about_app", "",
                         "my_order_extra__", "activity_foobarX", "12345678_service", "settings"):
                expected = (orders and name == "my_order") or (offers and name == "activity_service")
                assert drawer(table, flags, entry, name, (0x17b00, 0x219838), compact=True) == expected
    print("Two-list drawer and packed slivers OK")


def check_binaries(paths):
    with TemporaryDirectory() as directory:
        files = []
        for i, path in enumerate(paths):
            with ZipFile(path) as package:
                with ZipFile(BytesIO(package.read("config.arm64_v8a.apk"))) as split:
                    target = Path(directory) / f"app{i}.so"
                    target.write_bytes(split.read("lib/arm64-v8a/libapp.so"))
                    files.append(str(target))
        compiler = ["javac"] if shutil.which("javac") else ["java", "-m", "jdk.compiler/com.sun.tools.javac.Main"]
        subprocess.run(compiler + ["-d", directory,
            "patches/src/main/java/cv/nguoiquanli/nqlpatches/patches/botslab/Botslab300.java",
            "patches/src/main/java/cv/nguoiquanli/nqlpatches/patches/botslab/BotslabResolver.java",
            "patches/src/main/java/cv/nguoiquanli/nqlpatches/patches/botslab/DartIndex.java",
            "patches/src/main/java/cv/nguoiquanli/nqlpatches/patches/botslab/FlutterFeatures.java",
            "extensions/extension/src/main/java/cv/nguoiquanli/nqlpatches/extension/botslab/Choices.java",
            "tests/BotslabSettingsTest.java"], check=True)
        subprocess.run(["java", "-Dbotslab.test.dir=" + directory, "-cp", directory,
            "cv.nguoiquanli.nqlpatches.extension.botslab.BotslabSettingsTest", *files], check=True)
        if (Path(directory) / "ROW_LOOP").exists():
            compact_drawer(Path(directory))


if __name__ == "__main__":
    tests()
    check_binaries(sys.argv[1:])
