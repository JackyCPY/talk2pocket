import unittest
from bridge import valid, Broker
import time, secrets
VALID="7788dev/PandaTv|v1.2.24|Panda-Android-1.2.23.apk|4299942|"+"a"*64+"|app.panda.mobile|23|"+"b"*64
class InstallTests(unittest.TestCase):
    def test_valid(self):
        self.assertTrue(valid("install",VALID));self.assertTrue(valid("install-status",VALID))
    def test_invalid(self):
        for a in [VALID.replace("7788dev/PandaTv","https://evil.example/a"),VALID.replace("v1.2.24","../v1"),VALID.replace("Panda-Android-1.2.23.apk","a.exe"),VALID.replace("4299942","999999999"),VALID.replace("app.panda.mobile","com.phonebridge.phonecompanion"),VALID.replace("app.panda.mobile","com.android.settings"),VALID.replace("a"*64,"a"*63),VALID.replace("|23|","|0|"),VALID+"|extra"]:
            self.assertFalse(valid("install",a),a)
    def test_replay(self):
        b=Broker("key");now=int(time.time()*1000);p=dict(id=secrets.token_hex(16),action="install",arg=VALID,expires=now+15000)
        self.assertEqual(b.enqueue(p)[0],200);self.assertEqual(b.poll()["arg"],VALID);self.assertEqual(b.enqueue(p)[0],409)
if __name__=="__main__":unittest.main()
