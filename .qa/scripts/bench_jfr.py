"""JFR benchmark of the pickup scan on a scratch NeoForge server driven through stdin.

usage: bench_jfr.py <server dir> <mod jar> <klf jar> <out dir>
Start a client that joins localhost:25565 as "Dev" once this prints WAITING. The player must stay still.
Items are hovering blacklisted dirt (never collected) placed >= 3 blocks east of the player, so the scan sees them
but vanilla pickup cannot take them. For each item count and config a JFR recording of 20 s is taken and the share of
Server-thread execution samples inside PickupEvents.onPlayerTick is reported.
"""
import pathlib, re, shutil, subprocess, sys, threading, time

d, jar, klf, out = (pathlib.Path(a) for a in sys.argv[1:5])
out.mkdir(parents=True, exist_ok=True)
JDK = pathlib.Path(r"C:\Program Files\Java\graalvm-community-openjdk-25.0.2+10.1\bin")
(d / "mods").mkdir(exist_ok=True)
for f in (jar, klf): shutil.copy(f, d / "mods")
(d / "eula.txt").write_text("eula=true\n")
(d / "server.properties").write_text("online-mode=false\nserver-port=25565\nlevel-name=world\nmax-tick-time=-1\ndifficulty=peaceful\nspawn-monsters=false\nspawn-animals=false\ngamemode=survival\nview-distance=6\n")
(d / "ops.json").write_text('[{"uuid":"380df991-f603-344c-a090-369bad2a924a","name":"Dev","level":4,"bypassesPlayerLimit":false}]')
args = next((d / "libraries/net/neoforged/neoforge").glob("*/win_args.txt"))
p = subprocess.Popen([str(JDK / "java.exe"), "-Xmx3G", "@user_jvm_args.txt", "@" + str(args.relative_to(d)).replace("\\", "/"), "nogui"],
                     cwd=d, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, errors="replace")
log = []
def pump():
    for line in p.stdout: log.append(line.rstrip())
threading.Thread(target=pump, daemon=True).start()
def say(cmd): p.stdin.write(cmd + "\n"); p.stdin.flush()
def wait_for(text, timeout):
    t0, seen = time.time(), len(log)
    while time.time() - t0 < timeout:
        if p.poll() is not None: raise SystemExit("server exited")
        if any(text in l for l in log[seen:]): return
        time.sleep(0.5)
    raise SystemExit(f"timeout waiting for {text!r}")
cfg = d / "config/autopickup/autopickup-server.toml"
def setcfg(**kv):
    s = cfg.read_text()
    for k, v in kv.items(): s = re.sub(rf"(?m)^(\s*){k} = .*$", rf"\g<1>{k} = {v}", s)
    cfg.write_text(s)

wait_for("Done (", 400)
setcfg(pickup_range="16.0", max_items_per_scan="64", require_line_of_sight="false", enabled="true", mode='"MAGNET"', scan_interval_ticks="5")
print("WAITING for Dev", flush=True)
wait_for("Dev joined the game", 900)
time.sleep(8)
ITEM = '{Item:{id:"minecraft:dirt",count:1},NoGravity:1b,Motion:[0.0,0.0,0.0],Age:-32768s}'
def spawn(n_doublings):
    say("kill @e[type=item]")
    say(f"execute at Dev run summon item ~3 ~1 ~-8 {ITEM}")
    for k in range(n_doublings):
        step = 0.52 * 2 ** (k // 2)
        axis = f"~{step:.2f} ~ ~" if k % 2 == 0 else f"~ ~ ~{step:.2f}"
        say(f"execute as @e[type=item] at @s run summon item {axis} {ITEM}")
    time.sleep(3)
    return 2 ** n_doublings  # requested; the server log's "Killed N entities" at the next kill confirms it
jcmd = str(JDK / "jcmd.exe")
def record(label):
    f = (out / f"{label}.jfr").resolve()
    f.unlink(missing_ok=True)
    subprocess.run([jcmd, str(p.pid), "JFR.start", f"name={label}", "settings=profile", "jdk.ExecutionSample#period=1ms", f"filename={f}"], capture_output=True)
    seen = len(log); say("tick query"); time.sleep(20); say("tick query")
    time.sleep(1)
    subprocess.run([jcmd, str(p.pid), "JFR.stop", f"name={label}"], capture_output=True)
    q = [l for l in log[seen:] if "Average time per tick" in l]
    return f, q
JFR = JDK / "jfr.exe"
def analyse(f):
    txt = subprocess.run([str(JFR), "print", "--events", "jdk.ExecutionSample", "--stack-depth", "96", str(f)], capture_output=True, text=True, errors="replace").stdout
    server = scan = 0
    for ev in txt.split("jdk.ExecutionSample {")[1:]:
        if 'sampledThread = "Server thread"' not in ev: continue
        server += 1
        if "PickupEvents.onPlayerTick" in ev: scan += 1
    return server, scan
plans = [("off", dict(enabled="false", mode='"MAGNET"', scan_interval_ticks="5")),
         ("magnet-1", dict(enabled="true", mode='"MAGNET"', scan_interval_ticks="1")),
         ("magnet-5", dict(enabled="true", mode='"MAGNET"', scan_interval_ticks="5")),
         ("magnet-20", dict(enabled="true", mode='"MAGNET"', scan_interval_ticks="20")),
         ("direct", dict(enabled="true", mode='"DIRECT"', scan_interval_ticks="5"))]
rows = []
for doublings in (0, 8, 10):
    n = spawn(doublings)
    print(f"items requested {2 ** doublings}, in world {n}", flush=True)
    for label, c in plans:
        setcfg(**c); time.sleep(4)
        f, q = record(f"i{n}-{label}")
        server, scan = analyse(f)
        ms = scan / 1000 / (20 * 20) * 1000  # 1 ms samples over ~400 ticks -> ms of scan per tick
        rows.append((n, label, server, scan, ms, q[-1].split("]: ")[-1] if q else "?"))
        print(f"  {n:5} items {label:10} server-samples {server:6} in-scan {scan:5} = {ms:.3f} ms/tick   | {rows[-1][5]}", flush=True)
say("stop"); p.wait(120)
(out / "results.tsv").write_text("\n".join("\t".join(map(str, r)) for r in rows))
print("DONE", flush=True)
