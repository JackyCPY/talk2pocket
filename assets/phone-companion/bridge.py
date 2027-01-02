"""Local USB-only command broker. No public binding, no arbitrary actions."""
import argparse, hmac, json, re, secrets, sys, threading, time, urllib.request, urllib.error, hashlib, ssl, ipaddress, subprocess, shutil, tempfile, datetime, os
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from collections import OrderedDict
ROOT = Path(__file__).resolve().parent
PAIR_FILE = ROOT/"bridge-session.key"
CERT_FILE = ROOT/"bridge-session-cert.pem"
TAILNET_RANGE = ipaddress.IPv4Network("100.64.0.0/10")
PORT = 8768
ALLOWED_APPS = {"maps","chatgpt","calculator","clock","camera","parked"}
MAX_BODY = 4096

def valid_install(arg):
    if not isinstance(arg,str) or len(arg)>700:return False
    x=arg.split("|")
    if len(x)!=8:return False
    patterns=[r"[A-Za-z0-9][A-Za-z0-9_-]{0,38}/[A-Za-z0-9][A-Za-z0-9_.-]{0,99}",r"[A-Za-z0-9][A-Za-z0-9_.-]{0,99}",r"[A-Za-z0-9][A-Za-z0-9_.-]{0,119}\.apk",r"[1-9][0-9]{0,8}",r"[a-f0-9]{64}",r"[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z][A-Za-z0-9_]*)+",r"[1-9][0-9]{0,9}",r"[a-f0-9]{64}"]
    if not all(re.fullmatch(p,v) for p,v in zip(patterns,x)) or len(x[5])>150:return False
    package=x[5].lower()
    if package=="com.phonebridge.phonecompanion" or "talk2pocket" in package or package.startswith(("android.","com.android.","com.google.android.","com.samsung.","com.sec.")):return False
    return int(x[3])<=100*1024*1024 and int(x[6])<=2147483647

def valid(action,arg):
    if not isinstance(action,str) or not isinstance(arg,str): return False
    if action in ("install","install-status"):return valid_install(arg)
    if action == "navigate": return 0 < len(arg.strip()) <= 200 and "://" not in arg and not any(ord(c)<32 or ord(c)==127 for c in arg)
    if action == "open": return arg in ALLOWED_APPS
    if action == "dial": return bool(re.fullmatch(r"\+?[0-9]{3,18}",arg))
    if action == "settings": return arg in {"wifi","bluetooth","sound","display"}
    if action == "volume": return bool(re.fullmatch(r"(?:0|[1-9][0-9]?|100)",arg))
    if action == "media": return arg in {"play","pause","next","previous"}
    return False

class Broker:
    def __init__(self, token, phone_ip=None, control_ip=None):
        self.token=token;self.phone_ip=phone_ip;self.control_ip=control_ip;self.last_poll_peer=None;self.lock=threading.Lock();self.pending=None;self.seen=OrderedDict();self.issued={};self.results={}
    def authorize(self, header):
        return hmac.compare_digest(header.encode("utf-8"),("Bearer "+self.token).encode("utf-8"))
    def enqueue(self,payload):
        now=int(time.time()*1000)
        i=payload.get("id");exp=payload.get("expires")
        if not isinstance(i,str) or not re.fullmatch("[a-f0-9]{32}",i) or not isinstance(exp,int) or not now<exp<=now+45000 or not valid(payload.get("action"),payload.get("arg")):
            return 400,{"error":"invalid_or_expired"}
        with self.lock:
            # Replay set persists for entire short broker session; bounded issuance rate.
            if i in self.seen:return 409,{"error":"replayed"}
            if len(self.seen)>=1000:return 429,{"error":"session_limit"}
            if self.pending and self.pending["expires"]>now:return 409,{"error":"pending_command"}
            self.seen[i]=now
            self.pending={"id":i,"action":payload["action"],"arg":payload["arg"],"expires":exp}
            if "issued_at" in payload:
                issued=payload["issued_at"]
                if type(issued)!=int or not now-30000<issued<=now+2000 or not issued<exp<=issued+30000:
                    self.pending=None
                    return 400,{"error":"invalid_issued_at"}
                self.pending["issued_at"]=issued
            return 200,{"accepted":True,"id":i}
    def poll(self):
        now=int(time.time()*1000)
        with self.lock:
            if not self.pending:return {}
            p=self.pending;self.pending=None
            if p["expires"]<now:return {}
            self.issued[p["id"]]=p["expires"]
            return p
    def ack(self,payload):
        i=payload.get("id")
        if not isinstance(i,str) or type(payload.get("accepted")) is not bool:return 400,{"error":"invalid_ack"}
        with self.lock:
            if i not in self.issued or i in self.results:return 409,{"error":"invalid_or_replayed_ack"}
            self.results[i]=payload["accepted"]
        return 200,{"ok":True}
    def status(self):
        with self.lock:return {"pending":bool(self.pending),"results":dict(self.results),"last_poll_peer":self.last_poll_peer}

def handler(broker):
    class Handler(BaseHTTPRequestHandler):
        server_version="Talk2Pocket/0.1"
        def log_message(self,*args): pass # do not log auth, destination or phone numbers
        def reply(self,code,body):
            b=json.dumps(body,separators=(",",":"),ensure_ascii=False).encode("utf-8")
            self.send_response(code);self.send_header("Content-Type","application/json");self.send_header("Cache-Control","no-store");self.send_header("Content-Length",str(len(b)));self.end_headers();self.wfile.write(b)
        def auth(self):
            expected=broker.phone_ip if self.path in ("/poll","/ack") else broker.control_ip
            if expected and self.client_address[0]!=expected:
                self.reply(403,{"error":"wrong_peer"});return False
            if not broker.authorize(self.headers.get("Authorization","")):
                self.reply(401,{"error":"unauthorized"});return False
            return True
        def do_GET(self):
            if not self.auth():return
            if self.path=="/poll":
                with broker.lock:broker.last_poll_peer=self.client_address[0]
                self.reply(200,broker.poll())
            elif self.path=="/status":self.reply(200,broker.status())
            else:self.reply(404,{"error":"not_found"})
        def do_POST(self):
            if not self.auth():return
            try:
                n=int(self.headers.get("Content-Length","0"))
                if n<1 or n>MAX_BODY:raise ValueError()
                p=json.loads(self.rfile.read(n).decode("utf-8"))
                if not isinstance(p,dict):raise ValueError()
            except Exception:self.reply(400,{"error":"bad_request"});return
            if self.path=="/command":code,body=broker.enqueue(p)
            elif self.path=="/ack":code,body=broker.ack(p)
            else:code,body=404,{"error":"not_found"}
            self.reply(code,body)
    return Handler

def tailnet_ip(value):
    try:
        addr=ipaddress.IPv4Address(value)
        return str(addr)==value and addr in TAILNET_RANGE
    except (ValueError,TypeError):
        return False

def parse_pair(code):
    if re.fullmatch(r"[A-Za-z0-9_-]{43}",code): return "http://127.0.0.1:"+str(PORT),code,None
    p=code.split(":")
    if len(p)!=4 or p[0]!="TS1" or not tailnet_ip(p[1]) or not re.fullmatch(r"[A-Za-z0-9_-]{43}",p[2]) or not re.fullmatch(r"[a-f0-9]{64}",p[3]):raise ValueError("Invalid pairing code")
    return "https://"+p[1]+":"+str(PORT),p[2],p[3]

def request(code,path,payload=None):
    endpoint,token,pin=parse_pair(code)
    class NoRedirect(urllib.request.HTTPRedirectHandler):
        def redirect_request(self,*args,**kwargs): return None
    handlers=[urllib.request.ProxyHandler({}),NoRedirect()]
    if pin:
        pem=CERT_FILE.read_text(encoding="ascii")
        actual=hashlib.sha256(ssl.PEM_cert_to_DER_cert(pem)).hexdigest()
        if not hmac.compare_digest(pin, actual):raise RuntimeError("Certificate pin mismatch")
        context=ssl.create_default_context(cadata=pem)
        context.minimum_version=ssl.TLSVersion.TLSv1_2
        handlers.append(urllib.request.HTTPSHandler(context=context))
    opener=urllib.request.build_opener(*handlers)
    body=None if payload is None else json.dumps(payload,ensure_ascii=False).encode("utf-8")
    r=urllib.request.Request(endpoint+path,data=body,headers={"Authorization":"Bearer "+token,"Content-Type":"application/json"})
    try:
        with opener.open(r,timeout=3) as f:return json.load(f)
    except urllib.error.HTTPError as e:raise RuntimeError("HTTP "+str(e.code)+" "+e.read().decode("utf-8")) from None

def tailnet_status():
    exe=shutil.which("tailscale.exe") or r"C:\Program Files\Tailscale\tailscale.exe"
    return json.loads(subprocess.check_output([exe,"status","--json"],text=True,encoding="utf-8"))

def actual_tailnet_ip():
    result=tailnet_status()
    if result.get("BackendState")!="Running" or not result.get("Self",{}).get("Online"):raise RuntimeError("Tailscale not online")
    candidates=[a for a in result["Self"].get("TailscaleIPs",[]) if tailnet_ip(a)]
    if len(candidates)!=1:raise RuntimeError("Need exactly one verified Tailscale IPv4")
    return candidates[0]

def actual_phone_ip():
    result=tailnet_status()
    peers=[p for p in result.get("Peer",{}).values() if p.get("OS")=="android" and p.get("Online")]
    candidates=[ip for p in peers for ip in p.get("TailscaleIPs",[]) if tailnet_ip(ip)]
    if len(candidates)!=1:raise RuntimeError("Need exactly one online Android tailnet peer")
    return candidates[0]

def short_tls_cert(ip,directory):
    # Independent local, short-lived trust anchor, never install system-wide.
    from cryptography import x509
    from cryptography.hazmat.primitives import hashes,serialization
    from cryptography.hazmat.primitives.asymmetric import ec
    from cryptography.x509.oid import NameOID,ExtendedKeyUsageOID
    key=ec.generate_private_key(ec.SECP256R1())
    now=datetime.datetime.now(datetime.timezone.utc)
    subject=x509.Name([x509.NameAttribute(NameOID.COMMON_NAME,ip)])
    cert=x509.CertificateBuilder().subject_name(subject).issuer_name(subject).public_key(key.public_key()).serial_number(x509.random_serial_number()).not_valid_before(now-datetime.timedelta(minutes=2)).not_valid_after(now+datetime.timedelta(minutes=20)).add_extension(x509.SubjectAlternativeName([x509.IPAddress(ipaddress.IPv4Address(ip))]),critical=False).add_extension(x509.BasicConstraints(ca=False,path_length=None),critical=True).add_extension(x509.ExtendedKeyUsage([ExtendedKeyUsageOID.SERVER_AUTH]),critical=False).sign(key,hashes.SHA256())
    directory=Path(directory)
    cert_path=directory/"cert.pem";key_path=directory/"key.pem"
    cert_path.write_bytes(cert.public_bytes(serialization.Encoding.PEM))
    key_path.write_bytes(key.private_bytes(serialization.Encoding.PEM,serialization.PrivateFormat.PKCS8,serialization.NoEncryption()))
    return cert_path,key_path,cert.fingerprint(hashes.SHA256()).hex()

def serve(tailnet=False):
    token=secrets.token_urlsafe(32);
    address=actual_tailnet_ip() if tailnet else "127.0.0.1"
    b=Broker(token,actual_phone_ip() if tailnet else address,address)
    code=token
    with tempfile.TemporaryDirectory(prefix="phone-session-",dir=ROOT) as tmp:
        # Binding is limited to detected private Tailscale IP or IPv4 loopback. No wildcard.
        with ThreadingHTTPServer((address,PORT),handler(b)) as server:
            if tailnet:
                cert,key,pin=short_tls_cert(address,tmp)
                ctx=ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
                ctx.minimum_version=ssl.TLSVersion.TLSv1_2
                ctx.load_cert_chain(cert,key)
                server.socket=ctx.wrap_socket(server.socket,server_side=True)
                CERT_FILE.write_bytes(cert.read_bytes())
                code="TS1:"+address+":"+token+":"+pin
            PAIR_FILE.write_text(code,encoding="ascii")
            timer=threading.Timer(900,server.shutdown);timer.daemon=True;timer.start()
            print(("Tailnet TLS-only" if tailnet else "USB-only")+" broker active; ends in 15 min.",flush=True)
            print("Pair code stored in companion's private user folder; stop with Ctrl+C.",flush=True)
            try:server.serve_forever()
            except KeyboardInterrupt:pass
            finally:
                timer.cancel()
                if PAIR_FILE.exists() and PAIR_FILE.read_text(encoding="ascii")==code:PAIR_FILE.unlink()
                if tailnet and CERT_FILE.exists():CERT_FILE.unlink()

def main():
    ap=argparse.ArgumentParser(description=__doc__);s=ap.add_subparsers(dest="cmd",required=True);s.add_parser("serve");s.add_parser("serve-tailnet");s.add_parser("status")
    send=s.add_parser("send");send.add_argument("action",choices=["navigate","open","dial","settings","volume","media"]);send.add_argument("arg")
    ns=ap.parse_args()
    if ns.cmd in {"serve","serve-tailnet"}:serve(ns.cmd=="serve-tailnet");return
    token=PAIR_FILE.read_text(encoding="ascii").strip()
    if ns.cmd=="status":out=request(token,"/status")
    else:
        if not valid(ns.action,ns.arg):raise SystemExit("Rejected invalid action/argument")
        out=request(token,"/command",{"id":secrets.token_hex(16),"action":ns.action,"arg":ns.arg,"expires":int(time.time()*1000)+30000})
    print(json.dumps(out,ensure_ascii=False))
if __name__=="__main__":main()
