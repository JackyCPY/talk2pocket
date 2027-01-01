import tempfile,unittest,secrets,time,hashlib,ssl
from pathlib import Path
from paired_bridge import TripBroker,proof,generate_identity,protect,unprotect,pair_code,secure_dir,now_ms
from test_bridge import cmd
SECRET=secrets.token_urlsafe(32)
def pair_session(b,minutes=10):
    status,c=b.challenge();assert status==200
    return b.authenticate(dict(challenge=c["challenge"],minutes=minutes,proof=proof(SECRET,c["challenge"],minutes)))
class PairTests(unittest.TestCase):
    def test_challenge_replay_and_session(self):
        b=TripBroker(SECRET,"100.64.0.2","100.64.0.1",30)
        code,c=b.challenge();self.assertEqual(code,200)
        p=dict(challenge=c["challenge"],minutes=10,proof=proof(SECRET,c["challenge"],10))
        code,session=b.authenticate(p);self.assertEqual(code,200)
        self.assertTrue(b.phone_auth("Bearer "+session["session"]))
        self.assertFalse(b.phone_auth("Bearer "+SECRET))
        self.assertNotEqual(b.authenticate(p)[0],200)
        self.assertEqual(b.enqueue(cmd())[0],200);self.assertEqual(b.poll_from(b.phone_ip)["action"],"navigate");self.assertEqual(b.poll_from(b.phone_ip),{})
    def test_wrong_proof_consumes_challenge(self):
        b=TripBroker(SECRET,"100.64.0.2","100.64.0.1",30)
        _,c=b.challenge()
        self.assertEqual(b.authenticate(dict(challenge=c["challenge"],minutes=10,proof="0"*64))[0],401)
        self.assertEqual(b.authenticate(dict(challenge=c["challenge"],minutes=10,proof=proof(SECRET,c["challenge"],10)))[0],409)
    def test_trip_arm_and_revocation(self):
        b=TripBroker(SECRET,"100.64.0.2","100.64.0.1",10)
        self.assertEqual(b.enqueue(cmd())[0],409)
        _,s=pair_session(b,60);self.assertLessEqual(s["expires"],b.trip_end)
        self.assertEqual(b.enqueue(cmd())[0],200)
        b.revoke();self.assertFalse(b.phone_auth("Bearer "+s["session"]));self.assertEqual(b.poll_from(b.phone_ip),{})
        self.assertEqual(b.enqueue(cmd())[0],409)
        _,new=pair_session(b);self.assertNotEqual(s["session"],new["session"])
        self.assertTrue(b.phone_auth("Bearer "+new["session"]))
    def test_trip_expired(self):
        b=TripBroker(SECRET,"100.64.0.2","100.64.0.1",10)
        _,s=pair_session(b);b.trip_end=now_ms()-1
        self.assertFalse(b.phone_auth("Bearer "+s["session"]))
        self.assertEqual(b.challenge()[0],410);self.assertEqual(b.enqueue(cmd())[0],409)
    def test_dpapi_and_identity(self):
        with tempfile.TemporaryDirectory() as d:
            secure_dir(d)
            p=Path(d)/"test.dpapi";obj=generate_identity("100.64.0.1","100.64.0.2");protect(p,obj)
            encrypted=p.read_bytes()
            self.assertNotIn(obj["secret"].encode(),encrypted);self.assertNotIn(b"PRIVATE KEY",encrypted)
            self.assertEqual(unprotect(p),obj);self.assertTrue(pair_code(obj).startswith("PAIR1:100.64.0.1:"))
            self.assertEqual(hashlib.sha256(ssl.PEM_cert_to_DER_cert(obj["cert"])).hexdigest(),obj["pin"])
if __name__=="__main__":unittest.main()
