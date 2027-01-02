"""Explicit per-trip, reusable pairing. Windows only. Never listen publicly."""
import argparse, base64, datetime, hashlib, hmac, ipaddress, json, os, re, secrets, ssl, socket, subprocess, sys, tempfile, threading, time, urllib.request, urllib.error
from pathlib import Path
from http.server import ThreadingHTTPServer,BaseHTTPRequestHandler
import win32crypt, win32security, win32api, win32con
from bridge import ROOT,PORT,Broker,valid,actual_tailnet_ip,actual_phone_ip,tailnet_ip
from cryptography import x509
from cryptography.hazmat.primitives import hashes,serialization
from cryptography.hazmat.primitives.asymmetric import ec
from cryptography.x509.oid import NameOID,ExtendedKeyUsageOID
PAIR=ROOT/"paired-identity.dpapi"
CONTROL=ROOT/"trip-control.dpapi"
DURATIONS={10,30,60}
MAX_BODY=4096

def now_ms():return int(time.time()*1000)
def protect(path,obj):
    data=json.dumps(obj,separators=(",",":")).encode("utf-8")
    encrypted=win32crypt.CryptProtectData(data,"Talk2Pocket",None,None,None,1)
    tmp=Path(path).with_suffix(".new")
    tmp.write_bytes(encrypted); os.replace(tmp,path)
def unprotect(path):
    _,data=win32crypt.CryptUnprotectData(Path(path).read_bytes(),None,None,None,1)
    return json.loads(data)
def secure_dir(path):
    # Temporary PEM key exists only long enough for SSLContext.load_cert_chain.
    token=win32security.OpenProcessToken(win32api.GetCurrentProcess(),win32con.TOKEN_QUERY)
    sid=win32security.ConvertSidToStringSid(win32security.GetTokenInformation(token,win32security.TokenUser)[0])
    subprocess.run(["icacls",str(path),"/inheritance:r","/grant:r","*"+sid+":(OI)(CI)F","*S-1-5-18:(OI)(CI)F"],check=True,stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
def generate_identity(pc_ip,phone_ip):
    if not tailnet_ip(pc_ip) or not tailnet_ip(phone_ip):raise ValueError("Invalid private peer")
    key=ec.generate_private_key(ec.SECP256R1());now=datetime.datetime.now(datetime.timezone.utc)
    subject=x509.Name([x509.NameAttribute(NameOID.COMMON_NAME,pc_ip)])
    cert=x509.CertificateBuilder().subject_name(subject).issuer_name(subject).public_key(key.public_key()).serial_number(x509.random_serial_number()).not_valid_before(now-datetime.timedelta(minutes=2)).not_valid_after(now+datetime.timedelta(days=365)).add_extension(x509.SubjectAlternativeName([x509.IPAddress(ipaddress.IPv4Address(pc_ip))]),False).add_extension(x509.BasicConstraints(ca=False,path_length=None),True).add_extension(x509.ExtendedKeyUsage([ExtendedKeyUsageOID.SERVER_AUTH]),False).sign(key,hashes.SHA256())
    return dict(pc=pc_ip,phone=phone_ip,secret=secrets.token_urlsafe(32),pin=cert.fingerprint(hashes.SHA256()).hex(),
                cert=cert.public_bytes(serialization.Encoding.PEM).decode("ascii"),
                key=key.private_bytes(serialization.Encoding.PEM,serialization.PrivateFormat.PKCS8,serialization.NoEncryption()).decode("ascii"))
def validate_current(pair):
    if actual_tailnet_ip()!=pair["pc"] or actual_phone_ip()!=pair["phone"]:
        raise RuntimeError("Paired address/device changed. Re-pair explicitly; no automatic trust.")
def get_or_create_pair():
    if PAIR.exists():
        p=unprotect(PAIR);validate_current(p);return p
    p=generate_identity(actual_tailnet_ip(),actual_phone_ip());protect(PAIR,p);return p
def pair_code(p):return "PAIR1:"+p["pc"]+":"+p["secret"]+":"+p["pin"]

def proof(secret,challenge,minutes):
    return hmac.new(secret.encode("ascii"),("PAIR1|"+challenge+"|"+str(minutes)).encode("ascii"),hashlib.sha256).hexdigest()

class TripBroker(Broker):
    def __init__(self,secret,phone,pc,minutes,auto=False,single=False):
        super().__init__(secrets.token_urlsafe(32),phone,pc)
        self.lock=threading.RLock();self.secret=secret;self.trip_end=now_ms()+minutes*60000
        self.phone_token=None;self.phone_end=0;self.challenges={};self.challenge_count=0;self.auto=auto;self.single=single;self.started_at=now_ms();self.last_poll_at=0;self.last_auth_at=0
    def active(self):
        return self.phone_token is not None and now_ms()<min(self.phone_end,self.trip_end)
    def challenge(self):
        with self.lock:
            n=now_ms()
            if n>=self.trip_end:return 410,{"error":"trip_expired"}
            self.challenges={k:v for k,v in self.challenges.items() if v>n}
            if len(self.challenges)>=4 or self.challenge_count>=100:return 429,{"error":"challenge_limit"}
            c=secrets.token_hex(16);self.challenges[c]=n+30000;self.challenge_count+=1
            return 200,{"challenge":c,"expires":n+30000}
    def authenticate(self,p):
        challenge=p.get("challenge");minutes=p.get("minutes");sig=p.get("proof")
        if not isinstance(challenge,str) or type(minutes)!=int or minutes not in DURATIONS or not isinstance(sig,str):return 400,{"error":"bad_handshake"}
        with self.lock:
            exp=self.challenges.pop(challenge,0);t=now_ms()
            if exp<=t or t>=self.trip_end:return 409,{"error":"stale_challenge"}
            if not hmac.compare_digest(sig,proof(self.secret,challenge,minutes)):return 401,{"error":"bad_proof"}
            self.pending=None;self.phone_token=secrets.token_urlsafe(32);self.phone_end=min(t+minutes*60000,self.trip_end);self.last_auth_at=t;self.last_poll_at=0
            return 200,{"session":self.phone_token,"expires":self.phone_end}
    def phone_auth(self,header):
        with self.lock:return self.active() and hmac.compare_digest(header.encode("utf-8"),("Bearer "+self.phone_token).encode("ascii"))
    def revoke(self):
        with self.lock:self.phone_token=None;self.phone_end=0;self.pending=None
        return 200,{"revoked":True}
    def enqueue(self,p):
        with self.lock:
            if not self.active():return 409,{"error":"phone_not_armed"}
            if self.single and (self.seen or "issued_at" not in p):return 409,{"error":"single_command_only"}
            if self.auto and now_ms()-self.last_poll_at>5000:return 409,{"error":"phone_not_polling"}
            if type(p.get("expires"))!=int or p["expires"]>min(self.phone_end,self.trip_end):return 400,{"error":"trip_expiry"}
            return super().enqueue(p)
    def poll_from(self,peer):
        with self.lock:
            if not self.active():return {}
            self.last_poll_peer=peer;self.last_poll_at=now_ms()
            return self.poll()
    def status(self):
        with self.lock:
            result=super().status();result.update(armed=self.active(),phone_expires=self.phone_end,trip_expires=self.trip_end,auto=self.auto,last_poll_at=self.last_poll_at);return result
    def cancel(self,command_id):
        with self.lock:
            if self.pending and self.pending["id"]==command_id:self.pending=None;return True
            return False
    def idle_expired(self):
        with self.lock:
            if not self.auto:return False
            t=now_ms()
            if self.single and t-self.started_at>45000:return True
            if not self.last_auth_at:return t-self.started_at>22000
            return not self.active() or t-max(self.last_poll_at,self.last_auth_at)>16000

def make_handler(b):
    class Handler(BaseHTTPRequestHandler):
        server_version="Talk2Pocket/0.3"
        def log_message(self,*args):pass
        def reply(self,code,obj):
            data=json.dumps(obj,separators=(",",":"),ensure_ascii=False).encode()
            self.send_response(code);self.send_header("Content-Type","application/json");self.send_header("Cache-Control","no-store");self.send_header("Content-Length",str(len(data)));self.end_headers();self.wfile.write(data)
        def auth(self,phone=False,bearer=True):
            if self.client_address[0]!=(b.phone_ip if phone else b.control_ip):self.reply(403,{"error":"wrong_peer"});return False
            if not bearer:return True
            h=self.headers.get("Authorization","")
            if not (b.phone_auth(h) if phone else b.authorize(h)):self.reply(401,{"error":"unauthorized"});return False
            return True
        def body(self):
            n=int(self.headers.get("Content-Length","0"))
            if n<1 or n>MAX_BODY:raise ValueError()
            p=json.loads(self.rfile.read(n))
            if not isinstance(p,dict):raise ValueError()
            return p
        def do_GET(self):
            if self.path=="/challenge":
                if self.auth(True,False):self.reply(*b.challenge())
            elif self.path=="/poll":
                if self.auth(True):self.reply(200,b.poll_from(self.client_address[0]))
            elif self.path=="/status":
                if self.auth():self.reply(200,b.status())
            else:self.reply(404,{"error":"not_found"})
        def do_POST(self):
            phone=self.path in ("/session","/session/revoke","/ack")
            if not self.auth(phone,self.path!="/session"):return
            try:p=self.body()
            except Exception:self.reply(400,{"error":"bad_request"});return
            if self.path=="/session":self.reply(*b.authenticate(p))
            elif self.path=="/session/revoke":
                self.reply(*b.revoke())
                if b.auto:threading.Thread(target=self.server.shutdown,daemon=True).start()
            elif self.path=="/ack":self.reply(*b.ack(p))
            elif self.path=="/command":self.reply(*b.enqueue(p))
            elif self.path=="/cancel":self.reply(200,{"cancelled":b.cancel(p.get("id"))})
            elif self.path=="/stop":
                b.revoke();self.reply(200,{"stopping":True});threading.Thread(target=self.server.shutdown,daemon=True).start()
            else:self.reply(404,{"error":"not_found"})
    return Handler

def serve(minutes,auto=False,single=False):
    p=unprotect(PAIR);validate_current(p)
    b=TripBroker(p["secret"],p["phone"],p["pc"],minutes,auto,single)
    # Bind ONLY the existing verified Tailscale interface, and allow exact phone source.
    with ThreadingHTTPServer((p["pc"],PORT),make_handler(b)) as server:
        # Load ephemeral key from ACL-restricted temp dir then immediately remove it.
        with tempfile.TemporaryDirectory(prefix="tls-load-",dir=ROOT) as temp:
            secure_dir(temp);cert,key=Path(temp)/"cert.pem",Path(temp)/"key.pem"
            cert.write_text(p["cert"],encoding="ascii");key.write_text(p["key"],encoding="ascii")
            ctx=ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER);ctx.minimum_version=ssl.TLSVersion.TLSv1_2;ctx.load_cert_chain(cert,key)
        server.socket=ctx.wrap_socket(server.socket,server_side=True)
        control=dict(pc=p["pc"],cert=p["cert"],pin=p["pin"],token=b.token,trip_end=b.trip_end)
        protect(CONTROL,control)
        timer=threading.Timer(minutes*60,server.shutdown);timer.daemon=True;timer.start()
        done=threading.Event()
        def watchdog():
            while not done.wait(1):
                if b.idle_expired():server.shutdown();return
        if auto:threading.Thread(target=watchdog,daemon=True).start()
        try:server.serve_forever()
        except KeyboardInterrupt:pass
        finally:
            done.set();timer.cancel();b.revoke()
            if CONTROL.exists():
                try:
                    if unprotect(CONTROL)["token"]==b.token:CONTROL.unlink()
                except Exception:pass

def request(path,payload=None):
    c=unprotect(CONTROL)
    if c["trip_end"]<now_ms():raise RuntimeError("Trip expired")
    if not tailnet_ip(c["pc"]):raise RuntimeError("Invalid private address")
    if hashlib.sha256(ssl.PEM_cert_to_DER_cert(c["cert"])).hexdigest()!=c["pin"]:raise RuntimeError("Certificate pin mismatch")
    sslctx=ssl.create_default_context(cadata=c["cert"]);sslctx.minimum_version=ssl.TLSVersion.TLSv1_2
    class NoRedirect(urllib.request.HTTPRedirectHandler):
        def redirect_request(self,*args,**kwargs):return None
    opener=urllib.request.build_opener(urllib.request.ProxyHandler({}),urllib.request.HTTPSHandler(context=sslctx),NoRedirect())
    body=None if payload is None else json.dumps(payload,ensure_ascii=False).encode()
    r=urllib.request.Request("https://"+c["pc"]+":"+str(PORT)+path,data=body,headers={"Authorization":"Bearer "+c["token"],"Content-Type":"application/json"})
    try:
        with opener.open(r,timeout=3) as f:return json.load(f)
    except urllib.error.HTTPError as e:raise RuntimeError("HTTP "+str(e.code)+" "+e.read().decode("utf-8")) from None
def send_command(action,arg,issued_at=None):
    if not valid(action,arg):raise ValueError("Invalid allowlisted action")
    s=request("/status")
    if not s["armed"]:raise RuntimeError("Phone not armed")
    issued_at=now_ms() if issued_at is None else issued_at
    exp=min(issued_at+30000,s["phone_expires"],s["trip_expires"])
    if now_ms()>=exp:raise RuntimeError("Explicit command expired")
    return request("/command",dict(id=secrets.token_hex(16),action=action,arg=arg,expires=exp,issued_at=issued_at))
def auto_send(action,arg,single=False):
    """One explicit command, no permanent listener; never automatically retry a dispatched command."""
    if not valid(action,arg):raise ValueError("Invalid allowlisted action")
    owner=None;ready=None;queued=None;issued_at=now_ms()
    try:
        try:ready=request("/status")
        except (OSError,ValueError,RuntimeError):
            p=unprotect(PAIR);validate_current(p)
            # Only our own verified private local interface; refuse an unknown existing listener.
            try:
                with socket.create_connection((p["pc"],PORT),timeout=.5):raise RuntimeError("Port occupied by unknown service")
            except OSError:pass
            owner=subprocess.Popen([sys.executable,str(Path(__file__).resolve()),*(["trip-single"] if single else ["trip-auto","60"])],cwd=ROOT,
                creationflags=getattr(subprocess,"CREATE_NO_WINDOW",0),stdin=subprocess.DEVNULL,stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
        if single and owner is None:raise RuntimeError("Existing broker in use; do not share standby command session")
        deadline=time.monotonic()+18
        while time.monotonic()<deadline:
            try:
                ready=request("/status")
                if ready["armed"] and ready.get("last_poll_peer") and now_ms()-ready.get("last_poll_at",0)<=5000:break
            except (OSError,ValueError,RuntimeError):pass
            if owner is not None and owner.poll() is not None:raise RuntimeError("Private broker failed to start or expired")
            time.sleep(.4)
        else:raise RuntimeError("Phone not explicitly armed; no command sent")
        queued=send_command(action,arg,issued_at)["id"]
        deadline=time.monotonic()+10
        while time.monotonic()<deadline:
            try:
                result=request("/status").get("results",{})
                if queued in result:
                    return {"id":queued,"state":"dispatch_accepted" if result[queued] else "dispatch_refused","visible_confirmed":False}
            except (OSError,ValueError,RuntimeError):pass
            time.sleep(.4)
        # If no dispatch result arrived, cancel only if still queued; never resend.
        try:cancelled=request("/cancel",{"id":queued}).get("cancelled",False)
        except Exception:cancelled=False
        if owner is not None:
            try:request("/stop",{})
            except Exception:pass
        return {"id":queued,"state":"ack_unknown","pending_cancelled":cancelled,"visible_confirmed":False}
    except Exception:
        if owner is not None and owner.poll() is None:
            try:request("/stop",{})
            except Exception:owner.terminate()
        raise
    finally:
        # Single command standby: the controller never owns a permanent listener.
        if single and owner is not None and owner.poll() is None:
            try:request("/stop",{})
            except Exception:owner.terminate()
            try:owner.wait(timeout=4)
            except subprocess.TimeoutExpired:owner.terminate()

def revoke_pair():
    if CONTROL.exists():
        try:request("/stop",{})
        except Exception:
            # Refuse deleting trust until stale session demonstrably stopped.
            if unprotect(CONTROL)["trip_end"]>now_ms():raise RuntimeError("Stop the current trip before revoking pairing")
    if PAIR.exists():PAIR.unlink()
    if CONTROL.exists():CONTROL.unlink()
def gui():
    import tkinter as tk
    from tkinter import ttk,messagebox
    w=tk.Tk();w.title("Talk2Pocket · 私人連線");w.geometry("530x410")
    ttk.Label(w,text="一次配對 · 每程啟用",font=("Microsoft JhengHei UI",18,"bold")).pack(pady=12)
    ttk.Label(w,text="只用 Tailscale 私網。手機同電腦必須在線。",wraplength=470).pack()
    pairvar=tk.StringVar(value="未顯示配對碼")
    show=None
    def code():
        try:
            p=get_or_create_pair()
            show.delete("1.0","end");show.insert("1.0",pair_code(p))
            pairvar.set("一次配對碼：只在自己的手機 App 輸入，勿分享。")
            w.after(60000,lambda:(show.delete("1.0","end"),pairvar.set("配對碼已隱藏")))
        except Exception as e:messagebox.showerror("配對",str(e))
    ttk.Button(w,text="建立／顯示一次配對碼",command=code).pack(pady=8)
    show=tk.Text(w,width=58,height=4,wrap="char",font=("Consolas",10));show.pack(padx=12)
    ttk.Label(w,textvariable=pairvar,wraplength=470).pack(pady=3)
    minutes=tk.IntVar(value=30)
    row=ttk.Frame(w);row.pack(pady=7)
    for m in sorted(DURATIONS):ttk.Radiobutton(row,text=str(m)+" 分鐘",value=m,variable=minutes).pack(side="left",padx=8)
    state=tk.StringVar(value="未啟動")
    proc=[None]
    def start():
        try:
            p=unprotect(PAIR);validate_current(p)
            if CONTROL.exists():
                try:
                    if request("/status")["trip_expires"]>now_ms():raise RuntimeError("已經有行程使用中")
                except (OSError,FileNotFoundError):pass
            flags=getattr(subprocess,"CREATE_NO_WINDOW",0)
            proc[0]=subprocess.Popen([sys.executable,str(Path(__file__).resolve()),"trip",str(minutes.get())],cwd=ROOT,creationflags=flags,stdin=subprocess.DEVNULL,stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
            state.set("啟動中：手機開 App 並啟用")
        except Exception as e:messagebox.showerror("啟動",str(e))
    def stop():
        try:request("/stop",{});state.set("已停止")
        except Exception:state.set("未有有效行程")
    def forget():
        if not messagebox.askyesno("解除配對","刪除電腦配對？手機亦需解除配對。"):return
        try:revoke_pair();show.delete("1.0","end");pairvar.set("已解除配對")
        except Exception as e:messagebox.showerror("解除配對",str(e))
    row2=ttk.Frame(w);row2.pack(pady=9)
    ttk.Button(row2,text="開始行程",command=start).pack(side="left",padx=5)
    ttk.Button(row2,text="停止行程",command=stop).pack(side="left",padx=5)
    ttk.Button(row2,text="解除配對",command=forget).pack(side="left",padx=5)
    ttk.Label(w,textvariable=state,wraplength=470).pack()
    def refresh():
        try:
            s=request("/status");state.set(("手機已啟用" if s["armed"] else "等候手機明確啟用")+" · 行程限時")
        except Exception:
            if proc[0] and proc[0].poll() is not None:state.set("行程已結束或未能啟動")
        w.after(2500,refresh)
    w.after(500,refresh);w.mainloop()
def main():
    p=argparse.ArgumentParser(description=__doc__);sub=p.add_subparsers(dest="cmd",required=True)
    sub.add_parser("gui");t=sub.add_parser("trip");t.add_argument("minutes",type=int,choices=sorted(DURATIONS));ta=sub.add_parser("trip-auto");ta.add_argument("minutes",type=int,choices=sorted(DURATIONS));sub.add_parser("status");sub.add_parser("stop");sub.add_parser("trip-single")
    s=sub.add_parser("send");s.add_argument("action",choices=["navigate","open","dial","settings","volume","media"]);s.add_argument("arg");a=sub.add_parser("send-auto");a.add_argument("action",choices=["navigate","open","dial","settings","volume","media"]);a.add_argument("arg");b=sub.add_parser("send-standby");b.add_argument("action",choices=["navigate","open","dial","settings","volume","media","install","install-status"]);b.add_argument("arg")
    x=p.parse_args()
    if x.cmd=="gui":gui()
    elif x.cmd in ("trip","trip-auto"):serve(x.minutes,x.cmd=="trip-auto")
    elif x.cmd=="trip-single":serve(10,True,True)
    elif x.cmd=="status":print(json.dumps(request("/status"),ensure_ascii=False))
    elif x.cmd=="stop":print(json.dumps(request("/stop",{})))
    elif x.cmd in ("send-auto","send-standby"):print(json.dumps(auto_send(x.action,x.arg,single=x.cmd=="send-standby"),ensure_ascii=False))
    else:print(json.dumps(send_command(x.action,x.arg),ensure_ascii=False))
if __name__=="__main__":main()
