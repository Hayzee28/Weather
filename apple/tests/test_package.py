"""Synthetic headers exercise the verifier without needing an Apple toolchain."""
from pathlib import Path
import struct
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import verify_package as verify


def binary(platform=2, kind=6, cpu=0x0100000C, records=1):
    uuid = struct.pack("<II16s", 0x1B, 24, b"0" * 16)
    build = struct.pack("<8I", 0x32, 32, platform, 16 << 16, 26 << 16, 1, 3, 1)
    commands = uuid + build * records
    return struct.pack("<8I", 0xFEEDFACF, cpu, 0, kind, 1 + records, len(commands), 0, 0) + commands


class PlatformTests(unittest.TestCase):
    def test_device_and_simulator(self):
        verify.check_macho(binary(), "device", verify.MH_DYLIB)
        verify.check_macho(binary(7), "simulator", verify.MH_DYLIB)
        verify.check_macho(binary(kind=2), "device", verify.MH_EXECUTE)

    def test_same_cpu_wrong_platform(self):
        with self.assertRaisesRegex(ValueError, "device platform"):
            verify.check_macho(binary(7), "device", verify.MH_DYLIB)

    def test_unsupported_binary_or_missing_evidence(self):
        for data in (binary(cpu=0x01000007), binary(kind=2), binary(6),
                     binary(records=0), binary(records=2), b"archive", binary()[:-1]):
            with self.subTest(header=data[:32]), self.assertRaises(ValueError):
                verify.check_macho(data, "device", verify.MH_DYLIB)

    def test_invalid_command_length(self):
        for offset, length in ((36, 0), (60, 64), (60, 8), (76, 3)):
            data = bytearray(binary())
            struct.pack_into("<I", data, offset, length)
            with self.subTest(offset=offset, length=length), self.assertRaises(ValueError):
                verify.check_macho(data, "device", verify.MH_DYLIB)


if __name__ == "__main__":
    unittest.main()
