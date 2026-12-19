"""Write only pinned runtime metadata; never retrieve bytes during APK assembly."""
from pathlib import Path
import re
import sys

out, arch, records, digest, endpoint = sys.argv[1:]
if arch not in {"armhf","arm64"} or not records.isdigit() or not re.fullmatch("[0-9a-f]{64}", digest):
    raise SystemExit("Invalid runtime metadata")
expected = f"https://kali.download/nethunter-images/kali-2026.3/rootfs/kali-nethunter-rootfs-minimal-{arch}.tar.xz"
if endpoint != expected:
    raise SystemExit("The fixed official Linux image URL is required.")
Path(out).write_text(f"arch={arch}\nrecords={records}\nimage_sha256={digest}\nimage_url={endpoint}\n",encoding="ascii")
