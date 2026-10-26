"""Exercise only a disposable optional-game process; no app install or production devices."""
import argparse
import http.client
import json
import queue
import socket
import subprocess
import threading
import time

def main():
    parser=argparse.ArgumentParser();parser.add_argument('--exe',required=True);args=parser.parse_args()
    process=subprocess.Popen([args.exe,'--stdio-game-v1'],stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.DEVNULL,text=True,encoding='utf-8',creationflags=getattr(subprocess,'CREATE_NO_WINDOW',0))
    rows=queue.Queue()
    def reader():
        for line in process.stdout:
            rows.put(json.loads(line))
    threading.Thread(target=reader,daemon=True).start()
    try:
        ready=rows.get(timeout=10);assert ready['phase']=='ready';port=ready['port'];secret=ready['key']
        def request(method,path,body=None,key=None,host=None,origin=None):
            c=http.client.HTTPConnection('127.0.0.1',port,timeout=2);headers={}
            if key is not None:headers['X-Game-Key']=key
            if host is not None:headers['Host']=host
            if origin is not None:headers['Origin']=origin
            data=None if body is None else json.dumps(body).encode()
            try:c.request(method,path,data,headers);r=c.getresponse();return r.status,r.read()
            finally:c.close()
        delayed=socket.create_connection(('127.0.0.1',port),timeout=2)
        time.sleep(.1)
        delayed.sendall(f'GET / HTTP/1.1\r\nHost: 127.0.0.1:{port}\r\n\r\n'.encode())
        delayed_file=delayed.makefile('rb')
        assert b'200 OK' in delayed_file.readline()
        delayed_file.close()
        delayed.close()
        assert request('GET','/')[0]==200
        assert request('GET','/engine.mjs')[0]==200
        assert request('GET','/events')[0]==403
        assert request('GET','/events',key='wrong')[0]==403
        assert request('GET','/events',key=secret,host='evil.invalid')[0]==403
        assert request('GET','/events',key=secret,origin='https://evil.invalid')[0]==403
        assert request('GET','/../../identity.dpapi')[0]==404
        for n in range(4):process.stdin.write(json.dumps({'peer':f'test-{n}','kind':'join','payload':''})+'\n')
        process.stdin.flush();time.sleep(.1)
        status,body=request('GET','/events',key=secret);assert status==200;events=json.loads(body);assert len(events)==4;assert {r['peer'] for r in events}=={f'test-{n}' for n in range(4)}
        assert json.loads(request('GET','/events',key=secret)[1])==[]
        assert request('POST','/replies',[{'peer':'test-0','payload':'{"seq":1}'}],key=secret)[0]==200
        assert rows.get(timeout=2)=={'peer':'test-0','payload':'{"seq":1}'}
        process.stdin.close();assert process.wait(timeout=4)==0
        print('PASS: loopback assets; Host/Origin/key/path rejection; four opaque peers; bounded reply; stdin EOF cleanup')
    finally:
        if process.poll() is None:process.kill();process.wait(timeout=5)
        process.stdout.close()

if __name__=='__main__':main()
