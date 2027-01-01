import unittest
from unittest.mock import patch,MagicMock
from test_pair import SECRET,pair_session
from paired_bridge import TripBroker,auto_send,now_ms
from test_bridge import cmd
class AutoTests(unittest.TestCase):
    def test_auto_watchdog_before_arm(self):
        b=TripBroker(SECRET,"100.64.0.2","100.64.0.1",60,True)
        self.assertFalse(b.idle_expired());b.started_at=now_ms()-23000;self.assertTrue(b.idle_expired())
    def test_auto_watchdog_poll_and_revoke(self):
        b=TripBroker(SECRET,"100.64.0.2","100.64.0.1",60,True)
        pair_session(b);b.poll_from(b.phone_ip);self.assertFalse(b.idle_expired())
        b.last_auth_at=b.last_poll_at=now_ms()-17000;self.assertTrue(b.idle_expired())
        b.poll_from(b.phone_ip);self.assertFalse(b.idle_expired())
        b.revoke();self.assertTrue(b.idle_expired())
    def test_manual_trip_watchdog_not_modified(self):
        b=TripBroker(SECRET,"100.64.0.2","100.64.0.1",10)
        b.started_at=now_ms()-100000;self.assertFalse(b.idle_expired())
    def test_cancel_only_pending(self):
        b=TripBroker(SECRET,"100.64.0.2","100.64.0.1",60,True);pair_session(b);b.poll_from(b.phone_ip)
        p=cmd();self.assertEqual(b.enqueue(p)[0],200);self.assertTrue(b.cancel(p["id"]));self.assertEqual(b.poll_from(b.phone_ip),{})
        self.assertFalse(b.cancel(p["id"]));self.assertEqual(b.enqueue(p)[0],409)
        p=cmd(i="b"*32);b.enqueue(p);b.poll_from(b.phone_ip);self.assertFalse(b.cancel(p["id"]))
    @patch("paired_bridge.request")
    @patch("paired_bridge.send_command")
    @patch("paired_bridge.subprocess.Popen")
    def test_existing_trip_auto_no_new_process(self,popen,send,req):
        req.side_effect=[{"armed":True,"last_poll_peer":"phone","last_poll_at":now_ms()},{"armed":True,"last_poll_peer":"phone","last_poll_at":now_ms()},{"results":{"id":True}}]
        send.return_value={"id":"id"}
        result=auto_send("open","calculator")
        self.assertEqual(result["state"],"dispatch_accepted");self.assertFalse(result["visible_confirmed"])
        popen.assert_not_called();send.assert_called_once()
    @patch("paired_bridge.request")
    @patch("paired_bridge.send_command")
    @patch("paired_bridge.unprotect",return_value={"pc":"100.64.0.1"})
    @patch("paired_bridge.validate_current")
    @patch("paired_bridge.socket.create_connection",side_effect=OSError)
    @patch("paired_bridge.subprocess.Popen")
    def test_auto_starts_only_after_explicit_command(self,popen,sock,valid,unprotect,send,req):
        req.side_effect=[OSError(),{"armed":True,"last_poll_peer":"phone","last_poll_at":now_ms()},{"results":{"id":True}}]
        send.return_value={"id":"id"};result=auto_send("open","maps")
        self.assertEqual(result["state"],"dispatch_accepted");popen.assert_called_once();send.assert_called_once()
    @patch("paired_bridge.request")
    @patch("paired_bridge.send_command")
    @patch("paired_bridge.time.monotonic",side_effect=[0,0,1,20])
    @patch("paired_bridge.time.sleep")
    def test_ack_unknown_cancel_not_retry(self,sleep,mono,send,req):
        req.side_effect=[{"armed":True,"last_poll_peer":"phone","last_poll_at":now_ms()},{"armed":True,"last_poll_peer":"phone","last_poll_at":now_ms()},{"cancelled":True}]
        send.return_value={"id":"id"};result=auto_send("open","maps")
        self.assertEqual(result["state"],"ack_unknown");send.assert_called_once();self.assertTrue(result["pending_cancelled"])
if __name__=="__main__":unittest.main()

