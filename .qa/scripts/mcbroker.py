"""Runs outside the QA agent's sandbox and executes only allow-listed requests from .qa/queue/.

Request  req-<id>.json: {"cmd": "chat|key|click|look|shot", "args": [...]}
Response res-<id>.json: {"ok": bool, "error": str}
"""
import json
import pathlib
import re
import sys
import time

sys.path.insert(0, str(pathlib.Path(__file__).parent))
import mcctl  # noqa: E402

ROOT = pathlib.Path(__file__).resolve().parents[2]
QUEUE = ROOT / ".qa" / "queue"
SHOTS = (ROOT / ".qa" / "evidence" / "screenshots").resolve()
EXACT = {  # whole-command allow-list for commands whose root is otherwise forbidden
    "/kill Dev",
    "/execute in minecraft:the_nether run tp @s 0 120 0",
    "/execute in minecraft:overworld run tp @s 38.5 100 -7.95",
}
CHAT_ROOTS = {"gamemode", "autopickup", "clear", "setblock", "summon", "tp", "data", "xp", "kill", "give"}
GIVE = re.compile(
    r"^/give Dev (minecraft:(sand|cobblestone) \d{1,4}"
    r"|minecraft:diamond_pickaxe\[enchantments=\{\"minecraft:(fortune\":3|silk_touch\":1)\}\]"
    r"|minecraft:diamond_sword\[enchantments=\{\"minecraft:looting\":3\}\])$"
)  # inventory setup only
KEYS = set(mcctl.VK)


def validate(cmd, args):
    if cmd == "chat":
        text = args[0]
        root = text.lstrip("/").split(" ")[0]
        if text in EXACT:
            return
        if not text.startswith("/") or root not in CHAT_ROOTS or len(text) > 200:
            raise ValueError(f"chat not allowed: {text!r}")
        if root == "give" and not GIVE.match(text):
            raise ValueError("/give is limited to sand, cobblestone and the three QA enchanted tools")
        if root == "kill" and text.strip() != "/kill @e[type=item]":
            raise ValueError("only /kill @e[type=item] is allowed")
    elif cmd == "key":
        if args[0] not in KEYS:
            raise ValueError("key not allowed")
    elif cmd == "click":
        if args[0] not in {"left", "right"} or not 10 <= int(args[1]) <= 5000:
            raise ValueError("click not allowed")
    elif cmd == "look":
        if abs(int(args[0])) > 2000 or abs(int(args[1])) > 2000:
            raise ValueError("look out of range")
    elif cmd == "shot":
        target = (ROOT / args[0]).resolve()
        if SHOTS not in target.parents or target.suffix != ".png":
            raise ValueError("screenshots must be .png files under .qa/evidence/screenshots/")
        target.parent.mkdir(parents=True, exist_ok=True)
        args[0] = str(target)
    else:
        raise ValueError(f"command not allowed: {cmd}")


def main():
    QUEUE.mkdir(parents=True, exist_ok=True)
    print("broker ready", flush=True)
    while True:
        for req in sorted(QUEUE.glob("req-*.json")):
            res = QUEUE / req.name.replace("req-", "res-")
            try:
                data = json.loads(req.read_text())
                validate(data["cmd"], data["args"])
                mcctl.run(data["cmd"], [str(a) for a in data["args"]])
                out = {"ok": True, "error": ""}
            except (SystemExit, Exception) as exc:  # noqa: BLE001 - report every failure to the agent
                out = {"ok": False, "error": str(exc)}
            res.write_text(json.dumps(out))
            req.unlink()
            print(req.name, out, flush=True)
        time.sleep(0.2)


main()
