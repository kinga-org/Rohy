"""POC phase 14, piste « volume local » : a read-only WebDAV server on localhost that shows one
file waiting on the phone. Its bytes are only produced when someone reads the file (GET), streamed
from a fake phone (a local source file read at a capped speed).

Every request is logged with its method, path, Range and User-Agent, so we can see who reads what.

Usage: python3 -I davserver.py <source file> [MB/s] [port]
"""

import email.utils
import os
import sys
import threading
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import quote, unquote

SOURCE = os.path.abspath(sys.argv[1])
MBPS = float(sys.argv[2]) if len(sys.argv) > 2 else 25.0
PORT = int(sys.argv[3]) if len(sys.argv) > 3 else 47900
NAME = os.path.basename(SOURCE)
SIZE = os.path.getsize(SOURCE)
MTIME = os.path.getmtime(SOURCE)
CHUNK = 1 << 20
lock = threading.Lock()
served = {"bytes": 0}


class PhoneStream:
    """One pull from the phone per paste: bytes land in a temp cache file, and every read from
    the Mac (full or ranged, possibly in parallel) is served from that cache as it fills."""

    def __init__(self):
        self.cond = threading.Condition()
        self.have = 0
        self.started = False
        self.cancelled = False
        self.readers = 0
        self.idle_since = None
        self.cache = os.path.join(os.path.dirname(SOURCE), ".rohy-cache-" + NAME)

    def start(self):
        with self.cond:
            if self.started:
                return
            self.started = True
            open(self.cache, "wb").close()  # exists before any reader opens it
        threading.Thread(target=self._pull, daemon=True).start()

    def _pull(self):
        log(f"  >> phone: one transfer of {SIZE >> 20} MiB starts")
        delay = CHUNK / (MBPS * 1_000_000)
        last = time.time()
        with open(SOURCE, "rb") as src, open(self.cache, "r+b") as dst:
            while True:
                with self.cond:
                    idle = self.readers == 0 and self.idle_since and time.time() - self.idle_since > 2
                if idle:
                    self.cancelled = True
                    log(f"  !! phone: no reader for 2 s, transfer stopped at {self.have >> 20} MiB (cancel)")
                    return
                data = src.read(CHUNK)
                if not data:
                    break
                dst.write(data)
                dst.flush()
                with self.cond:
                    self.have += len(data)
                    self.cond.notify_all()
                if time.time() - last > 1:
                    log(f"  .. phone {self.have >> 20}/{SIZE >> 20} MiB")
                    last = time.time()
                time.sleep(delay)
        log(f"  << phone: done, {self.have >> 20} MiB sent once")

    def wait_for(self, end):
        """Block until bytes [0, end) are in the cache."""
        with self.cond:
            while self.have < end:
                if self.cancelled:
                    raise BrokenPipeError("phone transfer cancelled")
                self.cond.wait(1)


phone = PhoneStream()


def log(msg):
    stamp = time.strftime("%H:%M:%S") + f".{int(time.time() * 1000) % 1000:03d}"
    print(f"[{stamp}] {msg}", flush=True)


def prop(href, is_dir, size=0):
    rtype = "<D:collection/>" if is_dir else ""
    extra = "" if is_dir else (
        f"<D:getcontentlength>{size}</D:getcontentlength>"
        "<D:getcontenttype>application/octet-stream</D:getcontenttype>"
    )
    return (
        f"<D:response><D:href>{href}</D:href><D:propstat><D:prop>"
        f"<D:resourcetype>{rtype}</D:resourcetype>{extra}"
        f"<D:getlastmodified>{email.utils.formatdate(MTIME, usegmt=True)}</D:getlastmodified>"
        f"<D:creationdate>{time.strftime('%Y-%m-%dT%H:%M:%SZ', time.gmtime(MTIME))}</D:creationdate>"
        "</D:prop><D:status>HTTP/1.1 200 OK</D:status></D:propstat></D:response>"
    )


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, *args):
        pass

    def note(self):
        rng = self.headers.get("Range", "-")
        agent = self.headers.get("User-Agent", "-")
        log(f"{self.command} {unquote(self.path)} range={rng} agent={agent}")

    def send(self, code, body=b"", ctype="text/xml; charset=utf-8", headers=None):
        self.send_response(code)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(body)))
        for k, v in (headers or {}).items():
            self.send_header(k, v)
        self.end_headers()
        if self.command != "HEAD" and body:
            self.wfile.write(body)

    def is_file(self):
        return unquote(self.path).rstrip("/") == "/" + NAME

    def is_root(self):
        return unquote(self.path) in ("", "/")

    def do_OPTIONS(self):
        self.note()
        self.send(200, headers={"DAV": "1", "Allow": "OPTIONS, GET, HEAD, PROPFIND"})

    def do_PROPFIND(self):
        self.note()
        length = int(self.headers.get("Content-Length") or 0)
        if length:
            self.rfile.read(length)
        depth = self.headers.get("Depth", "1")
        if self.is_root():
            parts = [prop("/", True)]
            if depth != "0":
                parts.append(prop("/" + quote(NAME), False, SIZE))
        elif self.is_file():
            parts = [prop("/" + quote(NAME), False, SIZE)]
        else:
            self.send(404)
            return
        body = ('<?xml version="1.0" encoding="utf-8"?><D:multistatus xmlns:D="DAV:">'
                + "".join(parts) + "</D:multistatus>").encode()
        self.send(207, body)

    def do_HEAD(self):
        self.do_GET()

    def do_GET(self):
        self.note()
        if not self.is_file():
            self.send(404 if not self.is_root() else 200, b"", "text/plain")
            return
        start, end = 0, SIZE - 1
        rng = self.headers.get("Range")
        if rng and rng.startswith("bytes="):
            a, _, b = rng[6:].partition("-")
            start = int(a) if a else SIZE - int(b)
            end = int(b) if (a and b) else SIZE - 1
        length = end - start + 1
        self.send_response(206 if rng else 200)
        self.send_header("Content-Type", "application/octet-stream")
        self.send_header("Content-Length", str(length))
        self.send_header("Accept-Ranges", "bytes")
        if rng:
            self.send_header("Content-Range", f"bytes {start}-{end}/{SIZE}")
        self.end_headers()
        if self.command == "HEAD":
            return
        phone.start()
        sent = 0
        with phone.cond:
            phone.readers += 1
        try:
            with open(phone.cache, "rb") as f:
                f.seek(start)
                while sent < length:
                    want = min(CHUNK, length - sent)
                    phone.wait_for(start + sent + want)
                    data = f.read(want)
                    if not data:
                        break
                    self.wfile.write(data)
                    sent += len(data)
                    with lock:
                        served["bytes"] += len(data)
            if length > 64 << 20:
                log(f"  <- served {sent >> 20} MiB to the Mac (total served {served['bytes'] >> 20} MiB)")
        except (BrokenPipeError, ConnectionResetError):
            log(f"  xx Mac reader went away after {sent >> 20} MiB")
        finally:
            with phone.cond:
                phone.readers -= 1
                if phone.readers == 0:
                    phone.idle_since = time.time()

    def refuse(self):
        self.note()
        self.send(405, b"", "text/plain")

    do_PUT = do_DELETE = do_MKCOL = do_MOVE = do_COPY = do_LOCK = do_UNLOCK = do_PROPPATCH = refuse


log(f"serving {NAME} ({SIZE >> 20} MiB) at {MBPS} MB/s on http://127.0.0.1:{PORT}/")
ThreadingHTTPServer(("127.0.0.1", PORT), Handler).serve_forever()
