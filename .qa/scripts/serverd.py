"""Run a scratch NeoForge server and feed it commands from files.

usage: serverd.py <server dir> <mod jar> <klf jar> <config overrides as key=value ...>
Write a console command into <server dir>/cmdq/<anything>.txt (one per file); it is sent to stdin and the file is removed.
The special command `stop` stops the server and ends the daemon. Output is mirrored to <server dir>/serverd.log.
"""
import pathlib, re, shutil, subprocess, sys, threading, time

d, jar, klf = pathlib.Path(sys.argv[1]), sys.argv[2], sys.argv[3]
overrides = dict(a.split("=", 1) for a in sys.argv[4:])
(d / "mods").mkdir(exist_ok=True)
for old in (d / "mods").glob("*.jar"): old.unlink()
for f in (jar, klf): shutil.copy(f, d / "mods")
(d / "eula.txt").write_text("eula=true\n")
(d / "server.properties").write_text("online-mode=false\nserver-port=25565\nlevel-name=world\nmax-tick-time=-1\ndifficulty=peaceful\nspawn-monsters=false\nspawn-animals=false\ngamemode=survival\nview-distance=6\nenable-command-block=false\n")
(d / "ops.json").write_text('[{"uuid":"380df991-f603-344c-a090-369bad2a924a","name":"Dev","level":4,"bypassesPlayerLimit":false}]')
args = next((d / "libraries/net/neoforged/neoforge").glob("*/win_args.txt"))
java = r"C:\Program Files\Java\graalvm-community-openjdk-25.0.2+10.1\bin\java.exe"
p = subprocess.Popen([java, "-Xmx3G", "@user_jvm_args.txt", "@" + str(args.relative_to(d)).replace("\\", "/"), "nogui"], cwd=d,
                     stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, errors="replace")
logf = (d / "serverd.log").open("w", buffering=1)
state = {"done": False}
def pump():
    for line in p.stdout:
        logf.write(line)
        if "Done (" in line: state["done"] = True
threading.Thread(target=pump, daemon=True).start()
while not state["done"] and p.poll() is None: time.sleep(1)
cfg = d / "config/autopickup/autopickup-server.toml"
if overrides and cfg.exists():
    s = cfg.read_text()
    for k, v in overrides.items(): s = re.sub(rf"(?m)^(\s*){k} = .*$", rf"\g<1>{k} = {v}", s)
    cfg.write_text(s)
(d / "cmdq").mkdir(exist_ok=True)
print("READY", flush=True)
while p.poll() is None:
    for f in sorted((d / "cmdq").glob("*.txt")):
        cmd = f.read_text().strip(); f.unlink()
        p.stdin.write(cmd + "\n"); p.stdin.flush()
        if cmd == "stop": p.wait(120)
    time.sleep(0.3)
print("EXITED", p.returncode, flush=True)
