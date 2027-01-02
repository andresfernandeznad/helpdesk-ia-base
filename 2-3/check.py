"""Checks one objective of module 2.3 from outside, with containers: check.py <repository> <objective> <title>

It starts the learner's program, with a PostgreSQL, a stand-in for the travel times and a collector of
traces and metrics, and looks at what it does. What goes wrong is written as annotations for the app.
"""
import json
import os
import re
import shutil
import subprocess
import sys
import tarfile
import tempfile
import threading
import time
import urllib.error
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, urlparse

HERE = Path(__file__).parent
COLLECTOR = "otel/opentelemetry-collector-contrib:0.167.0"
JDK = "eclipse-temurin:25-jdk"
failures = 0
title = ""


# ---------------------------------------------------------------- telling

class Failed(Exception):
    """Something without which the rest of the objective cannot be looked at."""


def fail(name, text):
    global failures
    failures += 1
    print(f"NO: {name}. {text}")
    text = text.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")
    print(f"::error title={title} | {name}::{text}", flush=True)


def check(good, name, text):
    if good:
        print(f"bien: {name}", flush=True)
    else:
        fail(name, text)
    return good


# ---------------------------------------------------------------- tools

def sh(*command, ok=True, cwd=None, timeout=900, env=None):
    done = subprocess.run([str(part) for part in command], cwd=cwd, text=True, capture_output=True, timeout=timeout,
                          env={**os.environ, **(env or {})}, errors="replace")
    if ok and done.returncode:
        raise RuntimeError(f"{' '.join(map(str, command))}\n{done.stdout[-2000:]}\n{done.stderr[-2000:]}")
    return done


def docker(*command, **options):
    return sh("docker", *command, **options).stdout.strip()


def until(condition, seconds):
    end = time.time() + seconds
    while time.time() < end:
        try:
            value = condition()
        except (OSError, ValueError):
            value = None
        if value:
            return value
        time.sleep(0.3)
    return None


def http(method, url, body=None, headers=None, timeout=60):
    """Status, body and seconds. Status 0 means that nobody answered."""
    data = None if body is None else json.dumps(body).encode()
    request = urllib.request.Request(url, data, {"Content-Type": "application/json", **(headers or {})}, method=method)
    start = time.time()
    try:
        with urllib.request.urlopen(request, timeout=timeout) as answer:
            status, text = answer.status, answer.read().decode()
    except urllib.error.HTTPError as error:
        status, text = error.code, error.read().decode(errors="replace")
    except OSError as error:
        return 0, str(error), time.time() - start
    try:
        text = json.loads(text)
    except ValueError:
        pass
    return status, text, time.time() - start


class Travel:
    """Stands in for the program of the other team. It says how long it takes and remembers who asked."""

    def __init__(self):
        self.delay, self.broken, self.requests = 0, False, []
        travel = self

        class Handler(BaseHTTPRequestHandler):
            def do_GET(self):
                url = urlparse(self.path)
                travel.requests.append((url.path, parse_qs(url.query), dict(self.headers)))
                time.sleep(travel.delay)
                body = b'{"error": "broken"}' if travel.broken else b'{"minutes": 17}'
                try:
                    self.send_response(500 if travel.broken else 200)
                    self.send_header("Content-Type", "application/json")
                    self.send_header("Content-Length", str(len(body)))
                    self.end_headers()
                    self.wfile.write(body)
                except OSError:
                    pass  # who asked got tired of waiting

            def log_message(self, *_):
                pass

        self.server = ThreadingHTTPServer(("0.0.0.0", 0), Handler)
        self.server.daemon_threads = True
        threading.Thread(target=self.server.serve_forever, daemon=True).start()
        self.url = f"http://host.docker.internal:{self.server.server_port}"


class Stage:
    """The containers of one objective. Everything goes away at the end."""

    def __init__(self, root):
        self.root = root
        self.name = f"grade23-{os.getpid()}"
        self.containers = []
        self.travel = Travel()
        docker("network", "create", self.name)

    def close(self):
        for name in self.containers:
            docker("rm", "-f", "-v", name, ok=False)
        docker("network", "rm", self.name, ok=False)

    def run(self, name, *options):
        full = f"{self.name}-{name}"
        self.containers.append(full)
        docker("run", "-d", "--name", full, "--network", self.name, "--network-alias", name, *options)
        return full

    def postgres(self, *options):
        self.db = self.run("postgres", "-e", "POSTGRES_USER=helpdesk", "-e", "POSTGRES_PASSWORD=not-the-usual", "-e",
                           "POSTGRES_DB=helpdesk", "postgres:18", "-c", "log_statement=all", *options)
        if not until(lambda: sh("docker", "exec", self.db, "pg_isready", "-h", "127.0.0.1", "-U", "helpdesk", ok=False).returncode == 0, 60):
            raise RuntimeError("PostgreSQL does not start")

    def sql(self, statement):
        return docker("exec", self.db, "psql", "-U", "helpdesk", "-Atc", statement)

    def collector(self):
        self.out = Path(tempfile.mkdtemp())
        (self.out / "config.yaml").write_text(json.dumps({
            "receivers": {"otlp": {"protocols": {"http": {"endpoint": "0.0.0.0:4318"}, "grpc": {"endpoint": "0.0.0.0:4317"}}}},
            "exporters": {"file": {"path": "/out/otlp.json"}},
            "service": {"pipelines": {kind: {"receivers": ["otlp"], "exporters": ["file"]} for kind in ("traces", "metrics", "logs")}}}))
        self.run("collector", "--user", f"{os.getuid()}:{os.getgid()}", "-v", f"{self.out}:/out", COLLECTOR, "--config=/out/config.yaml")

    def received(self):
        file = self.out / "otlp.json"
        return [json.loads(line) for line in file.read_text().splitlines() if line.endswith("}")] if file.exists() else []

    def visits(self, image=None, name="visits", memory="768m", env=None, wait=True):
        env = {"SPRING_DATASOURCE_URL": "jdbc:postgresql://postgres:5432/helpdesk", "SPRING_DATASOURCE_USERNAME": "helpdesk",
               "SPRING_DATASOURCE_PASSWORD": "not-the-usual", "TRAVEL_URL": self.travel.url,
               "OTEL_EXPORTER_OTLP_ENDPOINT": "http://collector:4318", "OTEL_METRIC_EXPORT_INTERVAL": "2000", **(env or {})}
        full = self.run(name, "-m", memory, "--memory-swap", memory, "-p", "127.0.0.1::8092", "--add-host",
                        "host.docker.internal:host-gateway", *[part for key, value in env.items() for part in ("-e", f"{key}={value}")],
                        image or learners_image(self.root))
        return App(full).ready() if wait else App(full)


class App:
    def __init__(self, name):
        self.name = name
        self.find()

    def find(self):
        ports = docker("port", self.name, "8092", ok=False).splitlines()
        self.url = f"http://{ports[0]}" if ports else "http://127.0.0.1:1"

    def ready(self, seconds=90):
        def answers():
            if docker("inspect", "-f", "{{.State.Running}}", self.name) != "true":
                raise Failed(f"El programa se para al arrancar. Lo último que dice:\n{self.tail()}")
            return self.get("/api/visits/1")[0] == 200
        if not until(answers, seconds):
            raise Failed(f"El programa no contesta a GET /api/visits/1 en {seconds} segundos. Lo último que dice:\n{self.tail()}")
        return self

    def log(self):
        done = sh("docker", "logs", self.name, ok=False)
        return done.stdout + done.stderr

    def tail(self):
        lines = [line for line in self.log().splitlines() if line.strip()]
        why = [line for line in lines if re.search(r"Exception|ERROR|Error", line)] or lines
        return "\n".join(line[:400] for line in why[-3:])

    def get(self, path, **options):
        return http("GET", self.url + path, **options)

    def book(self, technician=1, starts="2027-03-02T09:00:00Z", customer=1234, minutes=30, notes="", **options):
        return http("POST", self.url + "/api/visits", {"customerId": customer, "technicianId": technician, "startsAt": starts,
                                                      "minutes": minutes, "notes": notes}, **options)

    def jcmd(self, *command):
        """The image has no JDK: the tool comes from another one and looks at the same processes."""
        return docker("run", "--rm", f"--pid=container:{self.name}", "--cap-add", "SYS_PTRACE", "--user", "0", JDK, "jcmd", java_pid(self.name), *command)


def java_pid(container):
    """The number of the Java process inside the container."""
    for line in docker("top", container, "-eo", "pid,args").splitlines()[1:]:
        pid, args = line.split(None, 1)
        if re.match(r"\S*java\b", args):
            status = Path(f"/proc/{pid}/status").read_text()
            return re.search(r"^NSpid:.*?(\d+)$", status, re.M).group(1)
    raise Failed("No hay ningún proceso «java» en el contenedor.")


def build(folder, tag, *options):
    done = sh("docker", "build", "-q", "-t", tag, *options, folder, ok=False)
    return None if done.returncode == 0 else (done.stderr or done.stdout)[-900:]


def learners_image(root):
    """Their image, or one of ours with their code while they do not have one that builds."""
    tag = "grade23-learner"
    if docker("images", "-q", tag):
        return tag
    folder = root / "oncall/visits"
    wrong = build(folder, tag) if (folder / "Dockerfile").exists() else "no Dockerfile"
    if wrong:
        wrong = build(folder, tag, "-f", HERE / "runtime.Dockerfile")
        if wrong:
            raise Failed(f"El código no compila:\n{wrong}")
    return tag


def original_image(root):
    tag = "grade23-original"
    if not docker("images", "-q", tag):
        wrong = build(Path(os.environ.get("ORIGINAL", root / ".original")) / "oncall/visits", tag, "-f", HERE / "runtime.Dockerfile")
        if wrong:
            raise RuntimeError(wrong)
    return tag


def found(tree, key):
    """Every value under that key, at any depth."""
    if isinstance(tree, dict):
        return [value for k, v in tree.items() for value in ([v] if k == key else []) + found(v, key)]
    return [value for v in tree for value in found(v, key)] if isinstance(tree, list) else []


# ---------------------------------------------------------------- objectives

def image(stage):
    for folder in ("visits", "travel"):
        if not (stage.root / "oncall" / folder / "Dockerfile").exists():
            raise Failed(f"Falta oncall/{folder}/Dockerfile.")
    copy = Path(tempfile.mkdtemp()) / "visits"
    shutil.copytree(stage.root / "oncall/visits", copy, ignore=shutil.ignore_patterns("target"))
    (copy / ".env").write_text("DB_PASSWORD=grade-secret-4711\n")
    (copy / "target").mkdir()
    (copy / "target/old.txt").write_text("grade-secret-4711\n")
    wrong = build(copy, "grade23-a")
    if wrong:
        raise Failed(f"La imagen de «visits» no se construye desde un repositorio recién clonado, sin «target»:\n{wrong}")

    started = docker("create", "grade23-a")
    try:
        out = Path(tempfile.mkdtemp()) / "all.tar"
        docker("export", "-o", out, started)
        check(b"grade-secret-4711" not in out.read_bytes(), "Nada de más en la imagen",
              "Había un fichero .env y una carpeta «target» vieja junto al código, y han acabado dentro de la imagen.")
        with tarfile.open(out) as files:
            tools = {Path(name).name for name in files.getnames() if re.search(r"/bin/(javac|mvn)$", name)}
        check(not tools, "Solo lo que hace falta para ejecutar", f"La imagen final lleva herramientas de construir: {', '.join(sorted(tools))}.")
    finally:
        docker("rm", started)

    def layers(tag):
        folder = Path(tempfile.mkdtemp())
        docker("save", "-o", folder / "i.tar", tag)
        with tarfile.open(folder / "i.tar") as files:
            names = json.load(files.extractfile("manifest.json"))[0]["Layers"]
            return {name: files.getmember(name).size for name in names}
    (copy / "src/main/java/dev/miacademia/visits/Touched.java").write_text("package dev.miacademia.visits;\n\nclass Touched {}\n")
    before = layers("grade23-a")
    wrong = build(copy, "grade23-b")
    after = layers("grade23-b")
    new = sum(size for name, size in after.items() if name not in before)
    check(not wrong and 0 < new < 3_000_000, "Un cambio pequeño es una capa pequeña",
          f"Hemos añadido una clase vacía y hay que volver a enviar {new / 1e6:.0f} MB. Las bibliotecas no han cambiado: tienen que ir en su propia capa.")

    wrong = build(stage.root / "oncall/travel", "grade23-travel")
    if not check(not wrong, "La imagen de «travel»", f"No se construye:\n{wrong}"):
        return
    travel = stage.run("other", "-p", "127.0.0.1::8093", "grade23-travel")
    port = docker("port", travel, "8093").splitlines()[0]
    check(until(lambda: http("GET", f"http://{port}/travel?from=28001&to=28013")[0] == 200, 15), "«travel» contesta",
          "El contenedor de «travel» arranca y no contesta en el puerto 8093.")
    stage.postgres()
    app = stage.visits("grade23-a", memory="1g")
    for name in (app.name, travel):
        users = {line.split()[0] for line in docker("top", name, "-eo", "uid,pid").splitlines()[1:]}
        check("0" not in users, f"«{name.split('-')[-1].replace('other', 'travel')}» no es root", "El proceso del contenedor es de root (uid 0).")
    heap = int(re.search(r"MaxHeapSize=(\d+)", app.jcmd("VM.flags")).group(1)) / 2**30
    check(0.4 <= heap <= 0.8, "La memoria que se le da es la que usa",
          f"Con un contenedor de 1 GB, Java se limita a {heap * 100:.0f} % para sus objetos. Tiene que estar entre el 40 % y el 80 %, y depender del contenedor.")


def compose(stage):
    folder = stage.root / "oncall"
    file = next((folder / name for name in ("compose.yaml", "compose.yml", "docker-compose.yml", "docker-compose.yaml") if (folder / name).exists()), None)
    if not file:
        raise Failed("Falta oncall/compose.yaml.")
    if not (folder / ".env.example").exists():
        raise Failed("Falta oncall/.env.example, con las variables que hay que rellenar y valores de ejemplo.")
    if sh("git", "-C", folder, "check-ignore", "-q", ".env", ok=False).returncode:
        fail("Las contraseñas no van a Git", "Git no ignora oncall/.env: el primer «git add» se lo lleva.")
    if not (folder / ".env").exists():
        shutil.copy(folder / ".env.example", folder / ".env")
    loose = [name for name in re.findall(r"PASSWORD\w*[\"']?\s*[:=]\s*[\"']?([^\s\"']+)", file.read_text()) if not name.startswith(("${", "/run/"))]
    check(not loose, "Sin contraseñas escritas", f"compose.yaml lleva una contraseña escrita: «{loose[0] if loose else ''}». Tiene que venir de una variable.")

    up = lambda *more: sh("docker", "compose", "up", "-d", "--wait", "--wait-timeout", "240", *more, cwd=folder, ok=False)
    base = "http://127.0.0.1:8092"
    docker("compose", "down", "-v", cwd=folder, ok=False)
    try:
        done = up("--build")
        if done.returncode:
            states = docker("compose", "ps", "-a", "--format", "{{.Service}}: {{.Status}}", cwd=folder, ok=False)
            raise Failed(f"«docker compose up -d --build --wait» no acaba bien desde cero.\n{states}\n{done.stderr[-500:]}")
        names = docker("compose", "ps", "-q", cwd=folder).split()
        info = {c["Config"]["Labels"]["com.docker.compose.service"]: c for c in json.loads(docker("inspect", *names))}
        on = {port: (service, binding.get("HostIp", "")) for service, c in info.items()
              for inside, bindings in (c["NetworkSettings"]["Ports"] or {}).items() for binding in bindings or [] for port in [inside.split("/")[0]]}
        if "8092" not in on:
            raise Failed("Ningún servicio publica el puerto 8092.")
        check(on.get("5432", ("", "127.0.0.1"))[1] == "127.0.0.1", "La base de datos no está a la vista",
              "El puerto de PostgreSQL se publica en todas las direcciones del ordenador. O no se publica, o solo en 127.0.0.1.")
        visits = info[on["8092"][0]]
        check("Health" in visits["State"], "Docker sabe si está sano", "El servicio de «visits» no tiene «healthcheck»: «--wait» no espera a que pueda atender.")
        check(visits["HostConfig"]["Memory"] > 0, "Con un límite de memoria", "El servicio de «visits» no tiene límite: si pierde memoria, se lleva la de los demás.")
        status, booked, _ = http("POST", f"{base}/api/visits", {"customerId": 1, "technicianId": 1, "startsAt": "2027-03-02T09:00:00Z", "minutes": 30, "notes": ""})
        if not check(status == 201, "Se puede reservar", f"POST /api/visits contesta {status or 'nada'}. ¿Encuentra «visits» a «travel» y a la base de datos por su nombre?"):
            return
        minutes = docker("compose", "ps", "--format", "{{.Service}}", cwd=folder).split()
        check(any("travel" in name for name in minutes), "«travel» también arranca", "No hay ningún servicio llamado «travel».")

        database = next((c for c in info.values() if "postgres" in c["Config"]["Image"]), None)
        user = dict(line.split("=", 1) for line in database["Config"]["Env"]) if database else {}
        way = database and docker("exec", database["Id"], "psql", "-U", user.get("POSTGRES_USER", "postgres"), "-d", user.get("POSTGRES_DB", user.get("POSTGRES_USER", "postgres")),
                                  "-Atc", f"select travel from visits.visits where id = {booked['id']}", ok=False)
        # From the last visit of technician 1 in V2 (postcode 28045) to customer 1 (28001)
        check(way == "19", "«visits» encuentra a «travel»", f"El camino guardado es «{way}», y «travel» dice 19 minutos: «visits» no llega a él, o no le hace caso. ¿Con qué dirección lo busca desde su contenedor?")

        pid = visits["State"]["Pid"]
        sh(*([] if os.getuid() == 0 else ["sudo"]), "kill", "-9", pid)
        time.sleep(1)
        check(until(lambda: http("GET", f"{base}/api/visits/1", timeout=3)[0] == 200, 60), "Si se cae, vuelve",
              "Hemos matado el proceso de «visits» y nadie lo ha vuelto a arrancar en un minuto.")
        docker("compose", "down", cwd=folder)
        again = up()
        check(again.returncode == 0 and http("GET", f"{base}/api/visits/{booked['id']}")[0] == 200, "Los datos sobreviven",
              "Después de «docker compose down» y «up», la visita reservada ya no está.")
    finally:
        docker("compose", "down", "-v", cwd=folder, ok=False)


def alive(stage):
    stage.postgres()
    app = stage.visits()
    live, ready = "/actuator/health/liveness", "/actuator/health/readiness"
    for path, what in ((live, "si está vivo"), (ready, "si puede atender")):
        status, _, _ = app.get(path)
        if not check(status == 200, f"Dice {what}", f"GET {path} contesta {status or 'nada'}, y tiene que ser 200."):
            return
    stage.travel.broken, stage.travel.delay = True, 30
    status, _, seconds = app.get(ready)
    check(status == 200 and seconds < 5, "Sin «travel» se puede seguir atendiendo", f"Con «travel» averiado, {ready} contesta {status} en {seconds:.0f} s. Se reserva con una estimación, así que sigue listo.")
    docker("stop", "-t", "2", stage.db)
    seen = until(lambda: app.get(ready, timeout=5)[0] not in (0, 200), 25)
    status, _, seconds = app.get(ready, timeout=40)
    check(seen and seconds < 5, "Sin base de datos, no está listo, y lo dice pronto",
          f"Con PostgreSQL parado, {ready} contesta {status or 'nada'} y tarda {seconds:.0f} s. Tiene que dejar de ser 200 en menos de 5 s: quien pregunta no espera más.")
    status, _, seconds = app.get(live, timeout=40)
    check(status == 200 and seconds < 5, "Sin base de datos, sigue vivo", f"Con PostgreSQL parado, {live} contesta {status or 'nada'}. Reiniciar el programa no arregla la base de datos.")
    docker("start", stage.db)
    check(until(lambda: app.get(ready, timeout=5)[0] == 200, 45), "Vuelve solo", "PostgreSQL ha vuelto y el programa sigue sin estar listo 45 segundos después.")
    _, health, _ = app.get("/actuator/health")
    check("PostgreSQL" not in json.dumps(health), "Sin contar de más", "/actuator/health enseña a cualquiera qué base de datos hay y cómo está.")
    open_to_all = [name for name in ("env", "heapdump", "threaddump", "beans", "configprops", "loggers", "shutdown") if app.get(f"/actuator/{name}")[0] not in (401, 403, 404)]
    check(not open_to_all, "Lo de dentro no se ve desde fuera", f"Cualquiera puede abrir /actuator/{open_to_all[0] if open_to_all else ''}.")


def stop(stage):
    if not (stage.root / "oncall/visits/Dockerfile").exists():
        raise Failed("Falta oncall/visits/Dockerfile: se mira cómo para tu imagen.")
    stage.postgres()
    app = stage.visits()
    stage.travel.delay = 1.5
    app.book(technician=9)
    with ThreadPoolExecutor() as pool:
        asked = pool.submit(app.book, technician=5)
        time.sleep(0.6)
        start = time.time()
        docker("stop", "-t", "30", app.name)
        seconds = time.time() - start
        status, visit, _ = asked.result()
    code = docker("inspect", "-f", "{{.State.ExitCode}}", app.name)
    check(status == 201, "La reserva a medias termina", f"Hemos parado el programa mientras atendía una reserva, y quien la pedía ha recibido {status or 'un corte'}.")
    check(code in ("0", "143") and seconds < 28, "Hace caso a la señal de parar",
          f"Ha tardado {seconds:.0f} s en parar y ha acabado con el código {code}. Si es 137, lo ha matado Docker: la señal no le llegó a Java o no la atendió a tiempo.")
    if status == 201:
        sent = [line for line in app.log().splitlines() if "Confirmations" in line and str(visit["id"]) in line and not re.search(r"WARN|ERROR", line)]
        check(sent, "El aviso al cliente sale", "La reserva se guardó, y su SMS se perdió al parar: el hilo que lo manda se cortó a la mitad.")


def migrate(stage):
    stage.postgres()
    old = stage.visits(original_image(stage.root), "old", wait=False).ready()
    _, before, _ = old.book(technician=3)
    new = stage.visits(name="new")
    column = stage.sql("select count(*) from information_schema.columns where table_schema = 'visits' and table_name = 'visits' and column_name = 'ends_at'")
    if column != "1":
        raise Failed("La tabla «visits» no tiene la columna «ends_at».")
    wrong = stage.sql("select count(*) from visits.visits where ends_at is distinct from starts_at + minutes * interval '1 minute'")
    check(wrong == "0", "Las visitas de siempre tienen su final", f"Hay {wrong} visitas antiguas sin «ends_at» o con uno equivocado.")
    status, after, _ = old.book(technician=4)
    if check(status == 201, "La versión anterior sigue reservando", f"Con tu migración puesta, la versión que aún está en marcha contesta {status} al reservar."):
        for visit, when in ((before, "antes de la migración"), (after, "por la versión anterior, después de la migración")):
            _, seen, _ = new.get(f"/api/visits/{visit['id']}")
            check(isinstance(seen, dict) and seen.get("endsAt") == "2027-03-02T09:30:00Z", "La versión nueva entiende lo de la anterior",
                  f"La visita reservada {when} termina a las 09:30Z, y la API nueva dice «endsAt: {seen.get('endsAt') if isinstance(seen, dict) else seen}».")
    status, mine, _ = new.book(technician=6, minutes=45)
    check(status == 201 and mine.get("endsAt") == "2027-03-02T09:45:00Z", "La versión nueva dice cuándo acaba", f"Al reservar 45 minutos desde las 09:00Z, contesta {status} y «endsAt: {mine.get('endsAt') if isinstance(mine, dict) else mine}».")
    if status == 201:
        _, seen, _ = old.get(f"/api/visits/{mine['id']}")
        check(isinstance(seen, dict) and seen.get("minutes") == 45, "La versión anterior entiende lo de la nueva", f"La versión anterior lee «minutes: {seen.get('minutes') if isinstance(seen, dict) else seen}» en una visita de 45.")
        check(old.book(technician=6, starts="2027-03-02T09:35:00Z")[0] == 409 and new.book(technician=4, starts="2027-03-02T09:20:00Z")[0] == 409,
              "Ninguna pisa a la otra", "Una versión reserva encima de una visita que guardó la otra.")
    docker("restart", old.name)
    old.find()
    try:
        old.ready(60)
        print("bien: Se puede volver atrás")
    except Failed as error:
        fail("Se puede volver atrás", f"La versión anterior ya no arranca con la base de datos migrada.\n{error}")


def logs(stage):
    stage.postgres()
    stage.collector()
    app = stage.visits()
    start = len(app.log().splitlines())
    trace = "4bf92f3577b34da6a3ce929d0e0e4736"
    phone, secret = "600001234", "el código del portal es 9917"
    status, visit, _ = app.book(technician=5, notes=secret, headers={"traceparent": f"00-{trace}-00f067aa0ba902b7-01"})
    busy = app.book(technician=5, starts="2027-03-02T09:10:00Z")[0]
    time.sleep(2)
    if status != 201 or busy != 409:
        raise Failed(f"Reservar contesta {status} y reservar encima, {busy}. Tienen que ser 201 y 409.")
    text = app.log().splitlines()
    lines = []
    for line in text:
        try:
            lines.append(json.loads(line))
        except ValueError:
            fail("Cada línea es un objeto JSON", f"Esta no lo es: «{line[:200]}»")
            return
    print("bien: Cada línea es un objeto JSON")
    # Those of who sends the telemetry are not about the program
    about = [line for line in lines[start:] if not re.search(r"io\.(opentelemetry|micrometer)", json.dumps(line).split('"message"')[0])]
    mine = [line for line in about if visit["id"] in found(line, "visitId") or str(visit["id"]) in found(line, "visitId")]
    check(mine, "La reserva deja rastro", f"Se ha reservado la visita {visit['id']} y ninguna línea lleva el campo «visitId» con ese número.")
    def name(line):
        return json.dumps(line, ensure_ascii=False)
    check(any(trace in name(line) for line in mine if "Confirmations" not in name(line)), "Con el número de la traza", "La línea de la reserva no lleva el identificador de la traza con el que llegó la petición.")
    sent = [line for line in mine if "Confirmations" in name(line)]
    check(sent and trace in name(sent[0]), "También lo que se hace en otro hilo",
          "El aviso al cliente sale en otro hilo y su línea no lleva «visitId» y el identificador de la traza: no se puede unir con la reserva.")
    whole = json.dumps(about, ensure_ascii=False)
    leaked = [what for what, value in (("el teléfono", phone), ("el nombre del cliente", "Cliente 1235"), ("el nombre del cliente", "Cliente 1234"), ("las notas de la visita", "9917")) if value in whole]
    check(not leaked, "Sin datos personales", f"En los logs se puede leer {leaked[0] if leaked else ''}.")
    loud = [line for line in about if '"ERROR"' in name(line)]
    check(not loud, "Un 409 no es un error del programa", f"Una reserva que no cabe se registra como ERROR: «{loud[0].get('message', '') if loud else ''}». Quien está de guardia se despertaría por nada.")
    start = len(app.log().splitlines())
    stage.travel.broken = True
    app.book(technician=7)
    time.sleep(2)
    bad = [line for line in app.log().splitlines()[start:] if re.search(r'"(WARN|ERROR)"', line) and not re.search(r"io\.(opentelemetry|micrometer)", line.split('"message"')[0])]
    check(len(bad) == 1, "Un fallo, una línea", f"«travel» ha fallado una vez y hay {len(bad)} líneas de aviso o error. Tiene que haber una.")
    if bad:
        check("Exception" in bad[0] and "500" in bad[0], "Con su causa", "La línea del fallo de «travel» no lleva la excepción: no se sabe qué contestó.")
        check(not re.search(r"600001234|9917|Cliente 1\d\d\d", "".join(bad)), "Sin datos personales cuando algo falla", "La línea del fallo de «travel» lleva datos del cliente.")


def metrics(stage):
    stage.postgres()
    stage.collector()
    app = stage.visits()
    for n in range(12):
        app.book(technician=10 + n, customer=100 + n)
        app.get(f"/api/visits/{n + 1}")
    for n in range(3):
        app.book(technician=10 + n, starts="2027-03-02T09:10:00Z")

    def read():
        return {metric["name"]: metric for message in stage.received() for metric in found(message, "metrics") for metric in metric}

    def points(metric, tag=None):
        kind = next((metric[k] for k in ("sum", "gauge", "histogram", "exponentialHistogram", "summary") if k in metric), {})
        return [({a["key"]: next(iter(a["value"].values())) for a in p.get("attributes", [])}, p) for p in kind.get("dataPoints", [])]

    def total(result):
        # Micrometer may send the differences: they are added
        every = [metric for message in stage.received() for group in found(message, "metrics") for metric in group if metric["name"].startswith("visits.booked")]
        values = [float(p.get("asDouble", p.get("asInt", 0))) for m in every for tags, p in points(m) if tags.get("result") == result]
        return sum(values) if any("sum" in m and m["sum"].get("aggregationTemporality") == 1 for m in every) else max(values, default=0)

    if not until(lambda: read(), 20):
        raise Failed("No ha llegado ninguna métrica a OTEL_EXPORTER_OTLP_ENDPOINT.")
    until(lambda: total("booked") >= 12 and total("busy") >= 3, 15)
    check(total("booked") == 12 and total("busy") == 3, "Cuántas reservas, y cómo acaban",
          f"Con 12 reservas buenas y 3 que no cabían, «visits.booked» dice {total('booked'):.0f} con result=booked y {total('busy'):.0f} con result=busy.")
    every = read()
    server = every.get("http.server.requests") or every.get("http.server.request.duration")
    buckets = server and [p for _, p in points(server) if len(p.get("bucketCounts", [])) > 2 or "positive" in p]
    check(buckets, "Con qué reparto de tiempos", "El tiempo de las peticiones llega sin histograma: con la media no se puede saber el p95.")
    check("http.client.requests" in every or "http.client.request.duration" in every, "Lo que tarda «travel»",
          "No hay métrica de las llamadas a «travel». Spring la da hecha si el cliente se crea con el «RestClient.Builder» que te inyecta.")
    check(any(name.startswith("hikaricp.connections") or name.startswith("db.client.connection") for name in every), "Las conexiones a la base de datos", "No llega ninguna métrica del pool de conexiones.")
    check(any(name.startswith("jvm.memory.used") for name in every), "La memoria de Java", "No llega «jvm.memory.used».")
    wide = {(name, key) for name, metric in every.items() for key in {k for tags, _ in points(metric) for k in tags}
            if len({str(tags.get(key)) for tags, _ in points(metric)}) >= 10 and re.search(r"^(visits|http)\.", name)}
    check(not wide, "Sin una serie por cliente", f"Hay una etiqueta con un valor distinto en cada reserva: {sorted(wide)[0] if wide else ''}. Cada valor es una serie más que guardar, para siempre.")


def traces(stage):
    stage.postgres()
    stage.collector()
    app = stage.visits()
    trace = "0af7651916cd43dd8448eb211c80319c"
    app.book(technician=5, headers={"traceparent": f"00-{trace}-b7ad6b7169203331-01"})
    app.get("/api/visits?day=2026-11-03")
    for n in range(5):
        app.get(f"/api/visits/{n + 1}")

    def spans():
        return [(next((next(iter(a["value"].values())) for a in r.get("resource", {}).get("attributes", []) if a["key"] == "service.name"), ""), span)
                for message in stage.received() for r in message.get("resourceSpans", []) for s in r.get("scopeSpans", []) for span in s.get("spans", [])]
    if not until(spans, 25):
        raise Failed("No ha llegado ninguna traza a OTEL_EXPORTER_OTLP_ENDPOINT.")
    time.sleep(6)
    mine = [(service, span) for service, span in spans() if span["traceId"] == trace]
    if not check(mine, "La traza de quien llama se sigue", "La petición traía una traza empezada («traceparent») y el programa ha abierto otra."):
        return
    check({service for service, _ in mine} == {"visits"}, "Se sabe de qué programa es", f"El servicio se llama «{mine[0][0]}», y tiene que ser «visits».")
    asked = [{k.lower(): v for k, v in headers.items()}.get("traceparent", "") for path, _, headers in stage.travel.requests]
    check(asked and trace in asked[-1], "La traza sigue en «travel»", "La llamada a «travel» no lleva la cabecera «traceparent» con la misma traza: en el panel serían dos viajes sueltos.")
    check(any(span.get("kind") == 3 for _, span in mine), "Se ve la espera", "No hay ningún tramo de la llamada a «travel».")
    # These arrived without a trace, so it is the program who decides if they are kept
    own = {span["traceId"] for _, span in spans() if span["traceId"] != trace and span.get("kind") == 2}
    check(len(own) >= 6, "Se guardan todas las trazas", f"De seis peticiones que llegan sin traza empezada se han guardado {len(own)}. Spring guarda una de cada diez si no le dices otra cosa. Dilo en application.yaml: el corrector no usa tu compose.yaml.")
    statements = [span for _, span in spans() if re.search(r"select", json.dumps(span), re.I)]
    check(statements, "Se ve el SQL", "Ningún tramo enseña las consultas a la base de datos.")
    seen = json.dumps([span for _, span in spans()], ensure_ascii=False)
    check("600001234" not in seen and "Cliente 1" not in seen, "Sin datos personales", "Los tramos llevan el nombre o el teléfono de un cliente.")


def pipeline(stage):
    import yaml
    file = next((f for f in (stage.root / ".github/workflows/oncall.yml", stage.root / ".github/workflows/oncall.yaml") if f.exists()), None)
    if not file:
        raise Failed("Falta .github/workflows/oncall.yml.")
    text = file.read_text()
    try:
        flow = yaml.safe_load(text)
        on, jobs = flow.get("on", flow.get(True)), flow["jobs"]
        on = {name: None for name in ([on] if isinstance(on, str) else on)} if not isinstance(on, dict) else on
    except (yaml.YAMLError, KeyError, AttributeError, TypeError) as error:
        raise Failed(f"oncall.yml no es un workflow válido: {error}")
    code = {name: re.sub(r"^\s*#.*$", "", json.dumps(job), flags=re.M) for name, job in jobs.items()}
    check("push" in on and "pull_request" in on, "Se ejecuta al subir y al proponer", "Tiene que arrancar con «push» y con «pull_request».")
    check("pull_request_target" not in on, "Sin llaves para desconocidos", "«pull_request_target» ejecuta con tus permisos lo que proponga cualquiera.")
    check(flow.get("permissions") in ({"contents": "read"}, {}), "Los permisos justos", "Arriba del todo, «permissions» tiene que dar solo «contents: read». Lo demás, en el trabajo que lo necesita.")
    tests = {name for name, job in code.items() if re.search(r"mvnw?\b[^\"]*\b(test|verify|package|install)\b", job) and "-DskipTests" not in job}
    pushes = {name for name, job in code.items() if re.search(r"docker (image )?push|--push\b|\"push\": (true|\"\$)|buildx build[^\"]*--push", job)}
    if not (check(tests, "Ejecuta los tests", "Ningún trabajo ejecuta los tests con Maven.") and check(pushes, "Publica la imagen", "Ningún trabajo publica una imagen.")):
        return

    def before(name):
        needs = jobs[name].get("needs", [])
        needs = [needs] if isinstance(needs, str) else needs
        return set(needs).union(*map(before, needs)) if needs else set()
    for name in pushes:
        check(before(name) & tests or name in tests, "Sin tests en verde no se publica", f"«{name}» no espera al trabajo de los tests («needs»).")
        condition = str(jobs[name].get("if", "")) + "".join(str(step.get("if", "")) + str(step.get("with", {}).get("push", "")) for step in jobs[name].get("steps", []))
        check(re.search(r"main|event_name|ref|default_branch", condition), "Una propuesta no publica", f"«{name}» tiene que publicar solo desde tu rama, y no en cada pull request: ponle un «if».")
        check("github.sha" in code[name] or "GITHUB_SHA" in code[name], "Cada imagen dice de qué commit sale", "La etiqueta de la imagen no lleva el commit («github.sha»): con «latest» no se sabe qué hay desplegado.")
        allowed = jobs[name].get("permissions", {})
        check(isinstance(allowed, dict) and allowed.get("packages") == "write", "Puede escribir en el registro, y solo eso", f"«{name}» necesita «packages: write» en sus propios permisos.")
        check("ghcr.io" in text, "En el registro de GitHub", "La imagen no va a ghcr.io.")
    for name, job in jobs.items():
        check("timeout-minutes" in job or "uses" in job, "Nada se queda colgado", f"«{name}» no tiene «timeout-minutes»: si se atasca, gasta seis horas.")
    loose = [use for job in jobs.values() for use in [job.get("uses")] + [step.get("uses") for step in job.get("steps", [])]
             if use and not use.startswith(("actions/", "github/", "./", "docker://")) and not re.search(r"@[0-9a-f]{40}$", use)]
    check(not loose, "Lo de otros, con la versión clavada", f"«{loose[0] if loose else ''}» no es de GitHub y va por etiqueta, que su autor puede mover. Pon el commit entero.")
    check("concurrency" in flow or all("concurrency" in job for name, job in jobs.items() if name in pushes), "No se pisan dos a la vez", "Falta «concurrency».")


def same(stage, path, days):
    """Their answers are those of the original program, which are right for these days."""
    old = stage.visits(original_image(stage.root), "old")
    return {day: old.get(path.format(day))[1] for day in days}


def listing(stage):
    stage.postgres()
    days = ("2026-11-10", "2026-12-20")
    right = same(stage, "/api/visits?day={}", days)
    app = stage.visits()
    for day in days:
        mark = len(docker("logs", stage.db, ok=False).splitlines()) + len(sh("docker", "logs", stage.db).stderr.splitlines())
        status, seen, _ = app.get(f"/api/visits?day={day}")
        time.sleep(0.3)
        done = sh("docker", "logs", stage.db)
        statements = [line for line in (done.stdout + done.stderr).splitlines()[mark:] if re.search(r"execute .*select|statement: select", line, re.I)]
        key = lambda v: (v["id"], v["customer"], v["technician"], v["startsAt"], v["minutes"], v["notes"])
        # The visits of the night are looked at in "La visita de madrugada"
        plain = lambda every: sorted(key(v) for v in every if "Urgencia" not in v["notes"])
        if not check(status == 200 and plain(seen) == plain(right[day]), "Salen las mismas visitas", f"El listado del {day} ya no dice lo mismo que antes."):
            return
        if not check([v["startsAt"] for v in seen] == sorted(v["startsAt"] for v in seen), "Y en su orden", "Las visitas no salen por hora."):
            return
        if not check(0 < len(statements) <= 4, "El listado no pregunta visita a visita", f"Para enseñar un día con {len(seen)} visitas, el programa hace {len(statements)} consultas."):
            return


def nine(stage):
    stage.postgres()
    app = stage.visits()
    stage.travel.delay = 60
    with ThreadPoolExecutor(60) as pool:
        bookings = [pool.submit(app.book, technician=n + 1) for n in range(30)]
        time.sleep(0.7)
        # A bigger pool hides it: whoever waits for another program must not keep a transaction open
        held = int(stage.sql("select count(*) from pg_stat_activity where state = 'idle in transaction' and now() - state_change > interval '300 ms'"))
        others = [pool.submit(app.get, f"/api/visits/{n + 1}") for n in range(20)]
        others = [task.result() for task in others]
        bookings = [task.result() for task in bookings]
    slow, bad = max(s for _, _, s in others), [status for status, _, _ in others if status != 200]
    check(not bad and slow < 1.5, "Lo demás sigue funcionando", f"Con «travel» parado y 30 personas reservando, ver una visita tarda hasta {slow:.1f} s" + (f" y {len(bad)} de 20 fallan." if bad else "."))
    check(held == 0, "Nadie retiene lo que no usa", f"Mientras «travel» no contesta hay {held} conexiones con una transacción abierta y sin hacer nada. Con más conexiones tardaría más en pararse, pero se pararía igual.")
    worst = max(s for _, _, s in bookings)
    wrong = [status for status, _, _ in bookings if status != 201]
    if check(not wrong and worst < 7, "Se reserva con una estimación", f"Si «travel» no contesta en 2 segundos, se reserva contando 30 minutos de camino. {len(wrong)} de 30 reservas no dan 201, y la más lenta tarda {worst:.0f} s."):
        used = stage.sql("select distinct travel from visits.visits where starts_at = '2027-03-02T09:00:00Z'")
        check(used == "30", "Con 30 minutos", f"El camino guardado es «{used}», y tenía que ser 30.")
    stage.travel.delay = 0.3
    with ThreadPoolExecutor(12) as pool:
        together = [task.result()[0] for task in [pool.submit(app.book, technician=8, starts="2027-04-05T09:00:00Z", customer=n + 1) for n in range(12)]]
    check(sorted(set(together)) == [201, 409] and together.count(201) == 1, "Nadie pisa a nadie", f"Doce personas piden a la vez al mismo técnico a la misma hora: {together.count(201)} lo consiguen y hay respuestas {sorted(set(together))}. Solo puede ser una, y las demás reciben 409.")
    _, one, _ = app.book(technician=9, starts="2027-04-05T09:00:00Z")
    check(stage.sql(f"select travel from visits.visits where id = {one['id']}") == "17" if isinstance(one, dict) and "id" in one else False, "Cuando «travel» contesta, se le hace caso", "El camino guardado no es el que dijo «travel».")


def leak(stage):
    stage.postgres()
    day = "2026-12-20"
    right = same(stage, "/api/slots?postcode=28013&day={}", (day,))[day]
    app = stage.visits(memory="640m")
    def live():
        return int(re.search(r"^Total\s+\d+\s+(\d+)", app.jcmd("GC.class_histogram"), re.M).group(1)) / 1e6
    ask = lambda n: app.get(f"/api/slots?postcode={28000 + n % 55}&day=2026-{11 + n % 2}-{n % 29 + 1:02}&t={n}")[0]
    with ThreadPoolExecutor(8) as pool:
        list(pool.map(ask, range(400)))
        before = live()
        answers = list(pool.map(ask, range(400, 3400)))
        running = docker("inspect", "-f", "{{.State.Running}}", app.name) == "true"
        after = live() if running else 0
    if not check(running and set(answers) == {200}, "Aguanta un día de trabajo", "Con 3.000 consultas de huecos, el programa se ha caído o ha empezado a fallar."):
        return
    check(after - before < 30, "La memoria no crece con cada petición", f"Tras 3.000 consultas de huecos quedan {after - before:.0f} MB más ocupados que nadie suelta.")
    status, seen, _ = app.get(f"/api/slots?postcode=28013&day={day}")
    if check(status == 200 and seen == right, "Los huecos son los de siempre", "Los huecos libres de un día ya no son los mismos que daba el programa."):
        one = [slot for slot in seen if slot["technicianId"] == 1][-1]
        booked = app.book(technician=one["technicianId"], starts=one["startsAt"], minutes=20)[0]
        seen = app.get(f"/api/slots?postcode=28013&day={day}")[1]
        check(booked == 201 and one not in seen, "Un hueco reservado deja de salir", "Se reserva un hueco y se sigue ofreciendo como libre.")


def midnight(stage):
    stage.postgres()
    # Their code, started by our image: an option in their Dockerfile does not count as a fix
    plain = "grade23-plain"
    wrong = build(stage.root / "oncall/visits", plain, "-f", HERE / "runtime.Dockerfile")
    if wrong:
        raise Failed(f"El código no compila:\n{wrong}")
    changed = [file.name for file in (stage.root / "oncall/visits/src/main").rglob("*.java") if re.search(r"TimeZone\.setDefault|setProperty\(\s*\"user\.timezone", file.read_text())]
    check(not changed, "Sin cambiar la zona de todo el programa", f"{', '.join(changed)} cambia la zona de Java entera. El día de Madrid se dice donde se usa.")
    for zone in ("UTC", "Asia/Tokyo"):
        app = stage.visits(image=plain, name=zone.split("/")[-1].lower(), env={"TZ": zone})
        seen = [v["startsAt"] for v in app.get("/api/visits?day=2026-11-10")[1]]
        check("2026-11-09T23:20:00Z" in seen and "2026-11-10T23:20:00Z" not in seen, f"Con el servidor en {zone}",
              "La urgencia de las 00:20 del 10 de noviembre, hora de Madrid, tiene que salir en el listado del día 10, esté donde esté el servidor.")


def main():
    global title
    root, objective, title = Path(sys.argv[1]).resolve(), sys.argv[2], sys.argv[3]
    stage = Stage(root)
    try:
        globals()[objective](stage)
    except Failed as error:
        fail("No se puede comprobar", str(error))
    finally:
        stage.close()
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
