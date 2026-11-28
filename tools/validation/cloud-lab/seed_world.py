"""Create a fresh flat world using the actual modded dedicated server, then stop via local RCON."""
import os
import pathlib
import secrets
import shutil
import signal
import socket
import struct
import subprocess
import sys
import time

directory = pathlib.Path(sys.argv[1]).resolve()
directory.mkdir(parents=True, exist_ok=False)
password = secrets.token_hex(16)
(directory / "eula.txt").write_text("eula=true\n")
(directory / "server.properties").write_text(
    "level-name=Pre1Audit\nlevel-type=minecraft:flat\nlevel-seed=284611\n"
    "generate-structures=false\nserver-ip=127.0.0.1\nserver-port=25566\n"
    "online-mode=false\nview-distance=5\nsimulation-distance=5\n"
    "max-tick-time=0\nenable-rcon=true\nrcon.port=25577\n"
    "rcon.password=" + password + "\n"
)
log = directory / "seed-server.log"
def packet(sock, ident, kind, value):
    payload = struct.pack("<ii", ident, kind) + value.encode() + b"\0\0"
    sock.sendall(struct.pack("<i", len(payload)) + payload)
def exact(sock, size):
    data = b""
    while len(data) < size:
        chunk = sock.recv(size - len(data))
        if not chunk:
            raise EOFError("RCON closed")
        data += chunk
    return data
def reply(sock):
    size = struct.unpack("<i", exact(sock, 4))[0]
    if not 10 <= size <= 65536:
        raise RuntimeError("Unexpected RCON packet size")
    return struct.unpack("<ii", exact(sock, size)[:8])
with log.open("wb") as stream:
    proc = subprocess.Popen(
        ["./gradlew", "--no-daemon", "--stacktrace", "-PwithPsychology",
         "-PreleaseRevision=" + os.environ["GITHUB_SHA"],
         "-I", "tools/validation/cloud-lab/seed.gradle",
         "-PlabSeedDirectory=" + str(directory), ":taremon-shores:runServer"],
        stdout=stream, stderr=subprocess.STDOUT, start_new_session=True
    )
    try:
        deadline = time.monotonic() + 600
        while time.monotonic() < deadline:
            if proc.poll() is not None:
                raise RuntimeError("Seed server exited before readiness")
            lines = log.read_text(errors="replace")
            if 'Done (' in lines and 'RCON running' in lines:
                break
            time.sleep(2)
        else:
            raise TimeoutError("Seed server did not become ready")
        with socket.create_connection(("127.0.0.1", 25577), timeout=10) as sock:
            packet(sock, 1, 3, password)
            ident, _ = reply(sock)
            if ident != 1:
                raise RuntimeError("RCON authentication failed")
            packet(sock, 2, 2, "stop")
        if proc.wait(timeout=120) != 0:
            raise RuntimeError("Seed server failed during shutdown")
    finally:
        if proc.poll() is None:
            os.killpg(proc.pid, signal.SIGTERM)
            try:
                proc.wait(timeout=20)
            except subprocess.TimeoutExpired:
                os.killpg(proc.pid, signal.SIGKILL)
        print(log.read_text(errors="replace")[-10000:])
world = directory / "Pre1Audit"
if not (world / "level.dat").is_file():
    raise RuntimeError("Missing saved world")
(directory / "saves").mkdir()
shutil.move(str(world), str(directory / "saves" / "Pre1Audit"))
(directory / "options.txt").write_text(
    "onboardAccessibility:false\nfullscreen:false\npauseOnLostFocus:false\n"
    "maxFps:30\nrenderDistance:5\nsimulationDistance:5\n"
)
# Credentials and server-only settings must not become part of the client artifacts.
(directory / "server.properties").unlink()
print("LAB_SEED_WORLD_READY")
