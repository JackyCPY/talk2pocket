import unittest, time
from bridge import Broker, valid

def cmd(i="a"*32,action="navigate",arg="Liverpool Airport",delta=30000):
    return {"id":i,"action":action,"arg":arg,"expires":int(time.time()*1000)+delta}

class BrokerTests(unittest.TestCase):
    def test_auth(self):
        x=Broker("token")
        self.assertTrue(x.authorize("Bearer token"))
        self.assertFalse(x.authorize("Bearer different"))
    def test_allowlist(self):
        self.assertTrue(valid("navigate","London WC1"))
        self.assertFalse(valid("navigate","https://bad.invalid"))
        self.assertFalse(valid("open","com.bank.app"))
        self.assertTrue(valid("open","chatgpt"))
        self.assertTrue(valid("dial","+441234567890"))
        self.assertFalse(valid("dial","*123#"))
        self.assertFalse(valid("shell","anything"))
        for a,b in [("open","parked"),("settings","wifi"),("settings","bluetooth"),("volume","0"),("volume","50"),("volume","100"),("media","pause")]:
            self.assertTrue(valid(a,b))
        for a,b in [("settings","security"),("settings","permissions"),("settings","com.bank"),("volume","101"),("volume","-1"),("volume","01"),("media","record"),("open","com.android.settings")]:
            self.assertFalse(valid(a,b))
    def test_one_time(self):
        x=Broker("token");p=cmd()
        self.assertEqual(x.enqueue(p)[0],200)
        self.assertEqual(x.enqueue(p)[0],409)
        self.assertEqual(x.poll(),p);self.assertEqual(x.poll(),{})
        self.assertEqual(x.enqueue(p)[0],409)
        self.assertEqual(x.ack({"id":p["id"],"accepted":True})[0],200)
        self.assertEqual(x.ack({"id":p["id"],"accepted":True})[0],409)
    def test_expiry(self):
        x=Broker("token")
        self.assertEqual(x.enqueue(cmd(delta=-1))[0],400)
        self.assertEqual(x.enqueue(cmd(delta=999999))[0],400)
        self.assertEqual(x.enqueue(cmd(delta=100))[0],200);time.sleep(.15)
        self.assertEqual(x.poll(),{})
    def test_pending_reject(self):
        x=Broker("token")
        self.assertEqual(x.enqueue(cmd())[0],200)
        self.assertEqual(x.enqueue(cmd(i="b"*32))[0],409)
if __name__=="__main__":unittest.main()
