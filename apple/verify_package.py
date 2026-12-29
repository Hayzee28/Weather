"""Validate the exact arm64 binaries built for Weather, independent of Xcode."""
import argparse
from pathlib import Path
import struct

# mach-o/loader.h. These targets build one thin arm64 slice, never a fat binary.
MH_MAGIC_64 = 0xFEEDFACF
CPU_TYPE_ARM64 = 0x0100000C
MH_EXECUTE, MH_DYLIB = 2, 6
LC_BUILD_VERSION = 0x32
PLATFORMS = {"device": 2, "simulator": 7}


def require(condition, message):
    if not condition:
        raise ValueError(message)


def check_macho(data, platform, kind):
    """Check the linked platform. Simulator and device both use the arm64 CPU."""
    require(len(data) >= 32, "truncated Mach-O header")
    magic, cpu, _, filetype, count, size, _, _ = struct.unpack_from("<8I", data)
    require((magic, cpu, filetype) == (MH_MAGIC_64, CPU_TYPE_ARM64, kind),
            "expected a thin arm64 Mach-O of the correct file type")
    offset, end = 32, 32 + size
    require(end <= len(data), "truncated load commands")
    platforms = []
    for _ in range(count):
        require(offset + 8 <= end, "truncated load command")
        command, length = struct.unpack_from("<II", data, offset)
        require(length >= 8 and length % 8 == 0 and offset + length <= end,
                "invalid load command size")
        if command == LC_BUILD_VERSION:
            require(length >= 24, "truncated LC_BUILD_VERSION")
            linked, _, _, tools = struct.unpack_from("<4I", data, offset + 8)
            require(length == 24 + 8 * tools, "inconsistent build tool count")
            platforms.append(linked)
        offset += length
    require(offset == end and platforms == [PLATFORMS[platform]],
            f"expected one iOS {platform} platform record")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    framework = commands.add_parser("framework")
    framework.add_argument("path", type=Path, help="WeatherShared.framework directory")
    framework.add_argument("--platform", required=True, choices=PLATFORMS)
    args = parser.parse_args()
    try:
        check_macho((args.path / "WeatherShared").read_bytes(), args.platform, MH_DYLIB)
        print(f"WeatherShared verified for arm64 iOS {args.platform}")
    except (OSError, ValueError) as exc:
        parser.error(str(exc))


if __name__ == "__main__":
    main()
