#!/usr/bin/env python3
"""Host check for the Ziggo GO TV native edits (stdlib only, no APK needed).

Reads the tables in NativeEdits.kt and proves, for each ABI, that the original
bytes agree with the signature, that the replacement is an unconditional branch,
and that it lands exactly on the function's own "return false" instruction.

Pass one or more libapp.so files to also check that each signature matches once:
    python3 testing/ziggo/test_native_edits.py path/to/arm64-v8a/libapp.so ...
"""
import pathlib
import re
import struct
import sys

SOURCE = (
    pathlib.Path(__file__).resolve().parents[2]
    / "patches/src/main/kotlin/ajstrick81/morphe/patches/ziggo/ads/NativeEdits.kt"
)
ENTRY = re.compile(
    r'NativeEdit\(\s*abi = "(?P<abi>[^"]+)",\s*signature = """(?P<signature>.*?)""",'
    r'\s*editAt = (?P<edit_at>\d+),\s*original = "(?P<original>[^"]+)",[^\n]*'
    r'\s*replacement = "(?P<replacement>[^"]+)",[^\n]*'
    r'\s*falseAt = (?P<false_at>\d+),\s*falseInsn = "(?P<false_insn>[^"]+)"',
    re.S,
)
FALSE_INSN = {"arm64-v8a": "c0 c2 00 91", "armeabi-v7a": "40 00 9a e5"}
ELF_MACHINE = {0xB7: "arm64-v8a", 0x28: "armeabi-v7a"}


def branch_target(abi, word, at):
    """Byte offset an unconditional branch at `at` jumps to; fails on anything else."""
    if abi == "arm64-v8a":
        assert word >> 26 == 0b000101, f"{word:#x} is not an A64 B"
        imm, bits, pipeline = word & 0x3FFFFFF, 26, 0
    else:
        assert word >> 24 == 0xEA, f"{word:#x} is not an A32 B (always)"
        imm, bits, pipeline = word & 0xFFFFFF, 24, 8
    if imm >> (bits - 1):
        imm -= 1 << bits
    return at + pipeline + imm * 4


def main(libs):
    edits = [m.groupdict() for m in ENTRY.finditer(SOURCE.read_text(encoding="utf-8"))]
    assert len(edits) == 4, f"expected 4 edits (2 checks x 2 ABIs), found {len(edits)}"
    assert sorted(e["abi"] for e in edits) == ["arm64-v8a"] * 2 + ["armeabi-v7a"] * 2

    for edit in edits:
        abi, at, false_at = edit["abi"], int(edit["edit_at"]), int(edit["false_at"])
        signature = edit["signature"].split()
        assert len(signature) % 4 == 0 and at % 4 == 0 and false_at % 4 == 0
        assert signature[at:at + 4] == edit["original"].split(), f"{abi}: original != signature"
        assert edit["false_insn"] == FALSE_INSN[abi], f"{abi}: not a 'return false' instruction"
        word = struct.unpack("<I", bytes.fromhex(edit["replacement"]))[0]
        assert branch_target(abi, word, at) == false_at, f"{abi}: branch misses 'return false'"
        fixed = sum(b != "??" for b in signature)
        assert fixed >= 96, f"{abi}: only {fixed} fixed bytes, too loose"
    print(f"ok: {len(edits)} edits branch to their own 'return false'")

    for lib in libs:
        data = pathlib.Path(lib).read_bytes()
        abi = ELF_MACHINE[struct.unpack_from("<H", data, 18)[0]]
        for edit in (e for e in edits if e["abi"] == abi):
            pattern = b"".join(
                b"." if b == "??" else re.escape(bytes.fromhex(b)) for b in edit["signature"].split()
            )
            hits = [m.start() for m in re.finditer(b"(?=" + pattern + b")", data, re.S) if m.start() % 4 == 0]
            assert len(hits) == 1, f"{lib}: {len(hits)} matches"
            at, false_at = hits[0] + int(edit["edit_at"]), hits[0] + int(edit["false_at"])
            state = data[at:at + 4].hex(" ")
            assert state == edit["original"], f"{lib}: unexpected bytes {state}"
            assert data[false_at:false_at + 4].hex(" ") == edit["false_insn"]
            print(f"ok: {abi} signature unique at {hits[0]:#x}")


if __name__ == "__main__":
    main(sys.argv[1:])
