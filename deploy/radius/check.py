#!/usr/bin/python3
"""Single-device FreeRADIUS 3 pilot. Only pass validated MACs to psql."""
import os
import re
import subprocess
import sys


def decide(user, station):
    if user != "hugo-test" or not re.fullmatch(r"(?:[a-fA-F0-9]{2}[:-]){5}[a-fA-F0-9]{2}", station):
        return None
    mac = station.upper().replace("-", ":")
    if mac == "AA:BB:CC:DD:EE:99":
        return None
    try:
        result = subprocess.run(
            ["/usr/bin/psql", "-XAtqw", "-v", "ON_ERROR_STOP=1", "-v", "mac=" + mac,
             "service=hugo"],
            input="SELECT seconds_left FROM public.hugo_radius_trial WHERE mac = :'mac';",
            env={"PGSERVICEFILE": "/etc/hugo-radius/pg_service.conf"},
            text=True, capture_output=True, timeout=3, check=True)
        value = result.stdout.strip()
        if re.fullmatch("[1-9][0-9]{0,8}", value):
            return int(value)
    except (OSError, subprocess.SubprocessError, UnicodeError):
        pass
    return None


if __name__ == "__main__":
    seconds = decide(os.getenv("USER_NAME", ""), os.getenv("CALLING_STATION_ID", ""))
    if not seconds:
        sys.exit(1)
    print(f"Session-Timeout := {seconds}")
