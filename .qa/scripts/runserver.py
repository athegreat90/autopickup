"""Boot a NeoForge dedicated server dir, wait for 'Done' or a crash, then stop it cleanly. usage: runserver.py <dir> <jar> <klf>"""
import pathlib, shutil, subprocess, sys, threading, time

d = pathlib.Path(sys.argv[1]); jar, klf = sys.argv[2], sys.argv[3]
(d / "mods").mkdir(exist_ok=True)
for f in (jar, klf): shutil.copy(f, d / "mods")
(d / "eula.txt").write_text("eula=true\n")
(d / "server.properties").write_text("online-mode=false\nserver-port=25570\nlevel-name=world\nmax-tick-time=-1\n")
java = r"C:\Program Files\Java\graalvm-community-openjdk-25.0.2+10.1\bin\java.exe"
args = next((d / "libraries/net/neoforged/neoforge").glob("*/win_args.txt"))
p = subprocess.Popen([java, "@user_jvm_args.txt", "@" + str(args.relative_to(d)).replace("\\", "/"), "nogui"], cwd=d,
                     stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, errors="replace")
lines, state = [], {"done": False}
def pump():
    for line in p.stdout:
        lines.append(line.rstrip())
        if "Done (" in line and "For help" in line: state["done"] = True
threading.Thread(target=pump, daemon=True).start()
t0 = time.time()
while time.time() - t0 < 420 and p.poll() is None and not state["done"]: time.sleep(1)
print("STARTED" if state["done"] else f"NOT STARTED (exit={p.poll()})", f"after {time.time()-t0:.0f}s")
if state["done"]:
    time.sleep(6)
    for cmd in ("autopickup", "gamerule", "stop"):
        if cmd == "stop": p.stdin.write("stop\n"); p.stdin.flush()
    try: p.wait(90)
    except subprocess.TimeoutExpired: p.kill(); print("had to kill")
else:
    p.kill()
(d / "boot.log").write_text("\n".join(lines))
print("log lines:", len(lines), "exit:", p.poll())
