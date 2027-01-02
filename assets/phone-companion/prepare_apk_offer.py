"""Prepare a handset-confirmed install from a user-selected, official GitHub release.
No arbitrary URL, no private token, no silent install. The phone independently verifies bytes and signer.
"""
import argparse, hashlib, json, os, re, subprocess, sys, tempfile, urllib.request, urllib.parse
from pathlib import Path
from bridge import valid_install
MAX = 100*1024*1024
class ReleaseRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        u=urllib.parse.urlsplit(newurl)
        if u.scheme!="https" or u.netloc not in {"release-assets.githubusercontent.com","objects.githubusercontent.com"}:
            raise ValueError("Unexpected release redirect")
        return super().redirect_request(req,fp,code,msg,headers,newurl)

def prepare(repo,tag,asset):
    if not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9_-]{0,38}/[A-Za-z0-9][A-Za-z0-9_.-]{0,99}",repo) or not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9_.-]{0,99}",tag) or not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9_.-]{0,119}\.apk",asset):
        raise ValueError("Only explicit official GitHub release APK names are supported")
    url=f"https://github.com/{repo}/releases/download/{tag}/{asset}"
    opener=urllib.request.build_opener(ReleaseRedirect())
    def get(u):return opener.open(urllib.request.Request(u,headers={"User-Agent":"Talk2Pocket-APK/0.8"}),timeout=20)
    with get(f"https://api.github.com/repos/{repo}/releases/tags/{tag}") as r:
        meta=json.loads(r.read(2*1024*1024))
    if meta.get("tag_name")!=tag or meta.get("draft") or meta.get("prerelease"):raise ValueError("Not an exact published stable release")
    matches=[a for a in meta.get("assets",[]) if a.get("name")==asset and a.get("browser_download_url")==url]
    if len(matches)!=1:raise ValueError("Official asset not found")
    a=matches[0];size=a.get("size");digest=a.get("digest","")
    if type(size) is not int or not 0<size<=MAX or not re.fullmatch(r"sha256:[a-f0-9]{64}",digest):raise ValueError("Missing official SHA-256 or unsupported size")
    root=Path(os.environ.get("ANDROID_HOME", str(Path(os.environ["LOCALAPPDATA"])/"Android/Sdk")))/"build-tools/36.1.0"
    env=dict(os.environ);env["JAVA_HOME"]=os.environ.get("JAVA_HOME",r"C:\Program Files\Android\Android Studio\jbr");env["PATH"]=str(Path(env["JAVA_HOME"])/"bin")+os.pathsep+env["PATH"]
    with tempfile.TemporaryDirectory(prefix="talk2pocket-offer-") as temp:
        apk=Path(temp)/"verified.apk";h=hashlib.sha256();total=0
        with get(url) as r, apk.open("wb") as f:
            while True:
                b=r.read(32768)
                if not b:break
                total+=len(b)
                if total>size or total>MAX:raise ValueError("Download size exceeded")
                h.update(b);f.write(b)
        if total!=size or "sha256:"+h.hexdigest()!=digest:raise ValueError("Official SHA-256 mismatch")
        badging=subprocess.check_output([str(root/"aapt.exe"),"dump","badging",str(apk)],env=env,text=True,encoding="utf-8",errors="replace")
        match=re.search(r"^package: name='([^']+)' versionCode='(\d+)'",badging,re.M)
        if not match:raise ValueError("Unable to read APK identity")
        verified=subprocess.check_output([str(root/"apksigner.bat"),"verify","--verbose","--print-certs",str(apk)],env=env,text=True,encoding="utf-8",errors="replace")
        sig=re.findall(r"^Signer #\d+ certificate SHA-256 digest: ([a-f0-9]{64})\s*$",verified,re.M)
        if len(sig)!=1 or "Number of signers: 1" not in verified:raise ValueError("Unsupported or invalid APK signer")
        arg="|".join((repo,tag,asset,str(size),digest[7:],match[1],match[2],sig[0]))
        if not valid_install(arg):raise ValueError("APK identity is not eligible")
        return arg

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument("repo");p.add_argument("tag");p.add_argument("asset");p.add_argument("--send",action="store_true",help="Send verified offer to explicitly active paired standby; user must tap and confirm")
    args=p.parse_args();arg=prepare(args.repo,args.tag,args.asset)
    print(json.dumps({"verified_descriptor":arg},ensure_ascii=False),flush=True)
    if args.send:
        from paired_bridge import auto_send
        result=auto_send("install",arg,single=True);print(json.dumps({"offer_delivery":result,"installed":False,"next":"User taps phone notification and Android Install; query exact descriptor using install-status"},ensure_ascii=False))
if __name__=="__main__":main()
