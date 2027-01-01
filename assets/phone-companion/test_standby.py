import unittest
from unittest.mock import patch,MagicMock
from test_pair import SECRET,pair_session
from paired_bridge import TripBroker,auto_send,now_ms
from test_bridge import cmd

class StandbyTests(unittest.TestCase):
    def test_short_single(self):
        b=TripBroker(SECRET,"100.64.0.2","100.64.0.1",10,True,True)
        pair_session(b);b.poll_from(b.phone_ip)
        self.assertEqual(b.enqueue(cmd())[0],409)
        p=cmd(delta=20000);p["issued_at"]=now_ms()
        self.assertEqual(b.enqueue(p)[0],200)
        self.assertEqual(b.poll_from(b.phone_ip)["issued_at"],p["issued_at"])
        q=cmd(i="b"*32,delta=20000);q["issued_at"]=now_ms()
        self.assertEqual(b.enqueue(q)[0],409)
        b.started_at=now_ms()-46000
        self.assertTrue(b.idle_expired())
    def test_revoke_drops_pending(self):
        b=TripBroker(SECRET,"100.64.0.2","100.64.0.1",10,True,True)
        pair_session(b);b.poll_from(b.phone_ip)
        p=cmd(delta=20000);p["issued_at"]=now_ms()
        self.assertEqual(b.enqueue(p)[0],200)
        b.revoke();self.assertEqual(b.poll_from(b.phone_ip),{})
        self.assertTrue(b.idle_expired())
    @patch("paired_bridge.request")
    @patch("paired_bridge.send_command")
    @patch("paired_bridge.unprotect",return_value={"pc":"100.64.0.1"})
    @patch("paired_bridge.validate_current")
    @patch("paired_bridge.socket.create_connection",side_effect=OSError)
    @patch("paired_bridge.subprocess.Popen")
    def test_standby_owns_short_process_and_stops(self,popen,sock,valid,unprotect,send,req):
        proc=MagicMock();proc.poll.return_value=None;popen.return_value=proc
        req.side_effect=[OSError(),{"armed":True,"last_poll_peer":"phone","last_poll_at":now_ms()},{"results":{"id":True}},{"stopping":True}]
        send.return_value={"id":"id"}
        self.assertEqual(auto_send("open","maps",single=True)["state"],"dispatch_accepted")
        self.assertIn("trip-single",popen.call_args.args[0]);send.assert_called_once()
        req.assert_any_call("/stop",{});proc.wait.assert_called_once()
    @patch("paired_bridge.request",return_value={"armed":True})
    def test_never_hijack_existing_broker(self,req):
        with self.assertRaises(RuntimeError):auto_send("open","maps",single=True)
        self.assertEqual(req.call_count,1)
if __name__=="__main__":unittest.main()
