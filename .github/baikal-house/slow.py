"""An HTTP proxy in front of Baikal that Home Assistant goes through, and that can be made slow or switched off.

slow.py <listen port> <Baikal port> <control port>

The control port takes, from this machine only:
  /set?delay=<ms>&only=<METHOD,METHOD>  every answer of Baikal (or only those to these methods) comes that much later:
                                        Baikal has already done what it was asked, the answer is late
  /down                                 nobody listens on the port any more, and the connections that are open close:
                                        to Home Assistant, Baikal is switched off
  /up                                   back as it was before /down
  /seen                                 what Home Assistant asked since the last /seen, one line for each request
Only methods, the kind of report, statuses, sizes and times are kept: never what goes in or out.
"""

import http.client
import http.server
import re
import socket
import sys
import threading
import time
import urllib.parse

LISTEN, UPSTREAM, CONTROL = (int(port) for port in sys.argv[1:4])
HOST = "127.0.0.1"

lock = threading.Lock()
state = {"delay": 0.0, "only": None}
seen = []


def kind(method, body):
    """The root element of a REPORT or PROPFIND, which says what Home Assistant asked."""
    if method not in ("REPORT", "PROPFIND") or not body:
        return ""
    found = re.search(rb"<(?:[\w-]+:)?([\w-]+)[\s>/]", re.sub(rb"<\?xml[^>]*\?>", b"", body))
    return found.group(1).decode() if found else ""


class Forward(http.server.BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, format, *args):
        pass

    def forward(self):
        length = int(self.headers.get("Content-Length") or 0)
        body = self.rfile.read(length) if length else None
        started = time.monotonic()
        headers = {k: v for k, v in self.headers.items() if k.lower() not in ("connection", "keep-alive", "proxy-connection")}
        upstream = http.client.HTTPConnection(HOST, UPSTREAM, timeout=300)
        try:
            upstream.request(self.command, self.path, body=body, headers=headers)
            answer = upstream.getresponse()
            data = answer.read()
        finally:
            upstream.close()
        with lock:
            delay, only = state["delay"], state["only"]
        if delay and (only is None or self.command in only):
            time.sleep(delay)
        with lock:
            seen.append(f"{self.command} {kind(self.command, body)} {answer.status} {len(data)} B {1000 * (time.monotonic() - started):.0f} ms")
        self.send_response(answer.status, answer.reason)
        for k, v in answer.getheaders():
            if k.lower() not in ("transfer-encoding", "connection", "keep-alive", "content-length"):
                self.send_header(k, v)
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        if self.command != "HEAD":
            self.wfile.write(data)

    do_GET = do_HEAD = do_PUT = do_POST = do_DELETE = do_OPTIONS = forward
    do_PROPFIND = do_PROPPATCH = do_REPORT = do_MKCOL = do_MKCALENDAR = do_MOVE = do_COPY = forward


class Server(http.server.ThreadingHTTPServer):
    daemon_threads = True

    def __init__(self):
        self.open = set()
        super().__init__((HOST, LISTEN), Forward)

    def process_request(self, request, client_address):
        with lock:
            self.open.add(request)
        super().process_request(request, client_address)

    def shutdown_request(self, request):
        with lock:
            self.open.discard(request)
        super().shutdown_request(request)

    def handle_error(self, request, client_address):
        # A connection cut by /down while its answer was waiting: nothing to say.
        pass

    def cut(self):
        """No new connections, and the open ones end."""
        self.shutdown()
        self.server_close()
        with lock:
            open_now = list(self.open)
        for request in open_now:
            try:
                request.shutdown(socket.SHUT_RDWR)
            except OSError:
                pass


current = {"server": None}


def up():
    if current["server"] is None:
        server = Server()
        threading.Thread(target=server.serve_forever, daemon=True).start()
        current["server"] = server


def down():
    server, current["server"] = current["server"], None
    if server is not None:
        server.cut()


class Control(http.server.BaseHTTPRequestHandler):
    def log_message(self, format, *args):
        pass

    def do_GET(self):
        url = urllib.parse.urlparse(self.path)
        asked = urllib.parse.parse_qs(url.query)
        answer = "ok"
        if url.path == "/set":
            with lock:
                state["delay"] = int(asked.get("delay", ["0"])[0]) / 1000
                only = asked.get("only", [""])[0]
                state["only"] = set(only.split(",")) if only else None
        elif url.path == "/down":
            down()
        elif url.path == "/up":
            up()
        elif url.path == "/seen":
            with lock:
                answer = "\n".join(seen)
                seen.clear()
        else:
            self.send_error(404)
            return
        data = answer.encode()
        self.send_response(200)
        self.send_header("Content-Type", "text/plain; charset=utf-8")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)


up()
print(f"slow.py: {LISTEN} -> {UPSTREAM}, control on {CONTROL}", flush=True)
http.server.ThreadingHTTPServer((HOST, CONTROL), Control).serve_forever()
