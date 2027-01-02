"""Checks a suite by planting faults: find_faults.py <compensations folder> <objective> <group>...

The folder holds the right code and the learner's tests. The suite has to pass as it is, and to fail
with each fault of faults.json. What goes wrong is written as annotations that the app can read.
"""
import json
import os
import re
import signal
import subprocess
import sys
from pathlib import Path

HERE = Path(__file__).parent


def run(root, command):
    """Whether the tests pass, and what they wrote. Taking too long is failing."""
    process = subprocess.Popen(command["run"], shell=True, cwd=root / command["cwd"], text=True, start_new_session=True,
                               env={**os.environ, "CI": "1", **command.get("env", {})}, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
    try:
        output, _ = process.communicate(timeout=240)
        return process.returncode == 0, output
    except subprocess.TimeoutExpired:
        os.killpg(process.pid, signal.SIGKILL)
        return False, process.communicate()[0] + "\nHa tardado demasiado."


def prepare(root, files):
    """The end-to-end tests use the built application."""
    if any(file.startswith("web/") for file in files):
        subprocess.run("npx ng build", shell=True, cwd=root / "web", check=True, stdout=subprocess.DEVNULL)
    if any(file.startswith("api/") for file in files):
        subprocess.run("mvn -q package -DskipTests", shell=True, cwd=root / "api", check=True, stdout=subprocess.DEVNULL)


def plant(root, fault):
    """Changes the files, and returns what they said before. "*" means all those that have the text."""
    before = {}
    for file, old, new in fault["edits"]:
        paths = sorted((root / file).parent.rglob("*.json")) if "*" in file else [root / file]
        for path in paths:
            text = path.read_text()
            if old in text:
                before.setdefault(path, text)
                path.write_text(text.replace(old, new))
        assert "*" in file or root / file in before, (fault["name"], file, old)
    return before


def hides_the_problem(root, rule):
    """What to say if a file of the learner has something that would hide the problem, or nothing."""
    file = rule and root / rule["file"]
    found = rule and file.exists() and re.search(rule["pattern"], re.sub(r"//.*|/\*.*?\*/", "", file.read_text(), flags=re.M))
    return f"{rule['says']} Hemos visto: {found.group()}" if found else None


def annotate(objective, title, text):
    text = text.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")
    print(f"::error title={objective} | {title}::{text}", flush=True)


def main():
    root, objective, groups = Path(sys.argv[1]).resolve(), sys.argv[2], sys.argv[3:]
    every = json.loads((HERE / "faults.json").read_text())
    missed = 0
    for group in groups:
        command, faults = every[group]["command"], every[group]["faults"]
        forbidden = hides_the_problem(root, every[group].get("forbidden"))
        if forbidden:
            annotate(objective, "Un arreglo que no lo es", forbidden)
            return 1
        if group == "journey":
            prepare(root, ["web/", "api/"])
        for attempt in range(2 if command.get("twice") else 1):
            passes, output = run(root, command)
            if not passes:
                print(output)
                clean = re.sub(r"\x1b\[[0-9;]*m", "", output)
                why = [line for line in clean.splitlines() if re.search(r"ERROR|FAIL|Error|Tardado", line)][:6]
                again = " la segunda vez, con los datos que dejó la primera" if attempt else ""
                annotate(objective, "Tus tests fallan con el código correcto", f"Tienen que pasar{again}. " + "\n".join(why)[:900])
                return 1
        print(f"{group}: los tests pasan con el código correcto")
        for fault in faults:
            before = plant(root, fault)
            if not before:
                missed += 1
                annotate(objective, "Falta el acuerdo", "Ningún fichero JSON de «contract» dice «amountCents».")
                continue
            try:
                if group == "journey":
                    prepare(root, [file for file, _, _ in fault["edits"]])
                passes, output = run(root, command)
            finally:
                for path, text in before.items():
                    path.write_text(text)
            print(f"  {'NO LO NOTAN' if passes else 'lo notan'}: {fault['says']}", flush=True)
            if passes:
                missed += 1
                annotate(objective, "Un fallo que tus tests no notan", f"Hemos cambiado el código y tus tests siguen pasando. El cambio: {fault['says']}.")
        if group == "journey":
            prepare(root, ["web/", "api/"])
    return 1 if missed else 0


if __name__ == "__main__":
    sys.exit(main())
