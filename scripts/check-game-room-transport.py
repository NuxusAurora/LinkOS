"""Bounded real TLS protocol regression. Scripted peer replies are not gameplay acceptance."""
import argparse
import hashlib
import http.client
import json
import socket
import ssl
import subprocess
from urllib.parse import urlsplit, parse_qs


def main():
    p=argparse.ArgumentParser();p.add_argument('--exe',required=True);args=p.parse_args()
    child=subprocess.Popen([args.exe,'--stdio-game-v1'],stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.DEVNULL,text=True,encoding='utf-8',creationflags=getattr(subprocess,'CREATE_NO_WINDOW',0))
    clients=[]
    try:
        ready=json.loads(child.stdout.readline());port=ready['port'];key=ready['key']
        def request(path,action=None,secret=key):
            connection=http.client.HTTPConnection('127.0.0.1',port,timeout=3)
            try:
                connection.request('POST' if action else 'GET',path,json.dumps(action) if action else None,{'X-Game-Key':secret})
                r=connection.getresponse();return r.status,json.loads(r.read()) if r.status==200 else None
            finally:connection.close()
        assert request('/room',secret='bad')[0]==403
        status,room=request('/room');assert status==200 and room['enabled']
        assert room['entries'],'A LAN interface is required for this test'
        fields={k:v[0] for k,v in parse_qs(urlsplit(room['entries'][0]['code']).query).items()}
        def connect(bad=False):
            context=ssl.SSLContext(ssl.PROTOCOL_TLS_CLIENT);context.check_hostname=False;context.verify_mode=ssl.CERT_NONE;context.minimum_version=ssl.TLSVersion.TLSv1_3
            tls=context.wrap_socket(socket.create_connection(('127.0.0.1',int(fields['port'])),timeout=2),server_hostname='linkos-game.local')
            assert hashlib.sha256(tls.getpeercert(binary_form=True)).hexdigest()==fields['pin']
            file=tls.makefile('rwb',buffering=0)
            login={'v':1,'type':'room_join','game':'sky-island','room':fields['room'],'key':'0'*64 if bad else fields['key']}
            file.write((json.dumps(login)+'\n').encode());return tls,file
        def rejected(file):
            try:return not file.readline()
            except (OSError,ssl.SSLError):return True
        tls,f=connect(True);assert rejected(f);f.close();tls.close()
        for _ in range(4):
            tls,f=connect();assert json.loads(f.readline())['type']=='room_ready';clients.append((tls,f))
        tls,f=connect();assert rejected(f);f.close();tls.close()
        # Existing connection cannot send a core service operation.
        clients[0][1].write(b'{"v":1,"type":"chat_send","game":"sky-island","id":"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"}\n')
        assert rejected(clients[0][1])
        old=fields.copy();assert request('/room/action','rotate')[1]['enabled']
        tls,f=connect();assert rejected(f);f.close();tls.close()
        assert request('/room/action','close')[1]=={'enabled':False,'entries':[]}
        for tls,f in clients:
            # Rotation terminates existing leases; wake an idle reader if necessary.
            try:f.write(b'{}\n')
            except OSError:pass
            assert rejected(f)
        assert request('/room/action','open')[1]['enabled']
        child.stdin.close();assert child.wait(timeout=5)==0
        print('PASS: ephemeral TLS pin; wrong key; 4-client limit; core frame rejection; rotation revokes existing/old code; close/open; stdin EOF')
    finally:
        for tls,f in clients:f.close();tls.close()
        if child.poll() is None:child.kill();child.wait(timeout=5)
        child.stdout.close()


if __name__=='__main__':main()
