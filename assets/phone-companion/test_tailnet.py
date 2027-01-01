import unittest, tempfile, secrets, ssl, hashlib, ipaddress
from pathlib import Path
from cryptography import x509
from bridge import parse_pair,tailnet_ip,short_tls_cert

class TailnetTests(unittest.TestCase):
    def test_private_address(self):
        for good in ("100.64.0.1","100.127.255.254","100.70.80.90"): self.assertTrue(tailnet_ip(good))
        for bad in ("127.0.0.1","8.8.8.8","100.63.1.1","100.128.1.1","192.168.0.1","100.70.80.090","example.org"): self.assertFalse(tailnet_ip(bad))
    def test_pair_strict(self):
        token=secrets.token_urlsafe(32);pin="ab"*32
        self.assertEqual(parse_pair(token),("http://127.0.0.1:8768",token,None))
        self.assertEqual(parse_pair("TS1:100.64.0.1:"+token+":"+pin),("https://100.64.0.1:8768",token,pin))
        for addr in ("8.8.8.8","100.63.0.1","http://100.64.0.1"):
            with self.assertRaises(ValueError):parse_pair("TS1:"+addr+":"+token+":"+pin)
        with self.assertRaises(ValueError):parse_pair("TS1:100.64.0.1:"+token+":"+pin[:10])
    def test_cert_pin_and_tls_handshake_memory_only(self):
        ip="100.64.0.1"
        with tempfile.TemporaryDirectory() as d:
            cert,key,pin=short_tls_cert(ip,d);pem=cert.read_text()
            self.assertEqual(hashlib.sha256(ssl.PEM_cert_to_DER_cert(pem)).hexdigest(),pin)
            certificate=x509.load_pem_x509_certificate(cert.read_bytes())
            self.assertIn(ipaddress.IPv4Address(ip),certificate.extensions.get_extension_for_class(x509.SubjectAlternativeName).value.get_values_for_type(x509.IPAddress))
            serverctx=ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER);serverctx.load_cert_chain(cert,key)
            clientctx=ssl.create_default_context(cadata=pem)
            cin,cout,sin,sout=(ssl.MemoryBIO() for _ in range(4))
            client=clientctx.wrap_bio(cin,cout,server_hostname=ip);server=serverctx.wrap_bio(sin,sout,server_side=True)
            ready=[False,False]
            for _ in range(20):
                for i,peer in enumerate((client,server)):
                    if not ready[i]:
                        try:peer.do_handshake();ready[i]=True
                        except ssl.SSLWantReadError:pass
                    if i==0 and cout.pending:sin.write(cout.read())
                    if i==1 and sout.pending:cin.write(sout.read())
                if all(ready):break
            self.assertTrue(all(ready));client.write(b"ping");sin.write(cout.read());self.assertEqual(server.read(4),b"ping")
if __name__=="__main__":unittest.main()
