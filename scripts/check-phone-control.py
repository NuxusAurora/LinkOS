"""FIFO-only, emulator-5580 GSM call -> NLS -> pinned TLS -> desktop API validation.
Start android_phone_call_host and PhoneCallBridgeDeviceTest first. No real calls.
"""
import argparse
import importlib.util
import json
import re
from pathlib import Path
import subprocess
import time
import urllib.error


def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('--adb',required=True);p.add_argument('--output',type=Path,required=True)
    p.add_argument('--scenario',choices=('answer-hangup','decline'),required=True,help='Run each scenario on a fresh official AVD boot; API36 can stall a second simulated GSM call without posting a notification')
    p.add_argument('--ticket',type=int,required=True);p.add_argument('--owner',required=True)
    args=p.parse_args();root=Path(__file__).resolve().parent.parent
    queue=subprocess.run(['rtk','proxy','py','-B',str(root/'.agents/skills/linkos-test-queue/scripts/reserve.py'),'--project',str(root),'poll','--ticket',str(args.ticket),'--owner',args.owner],capture_output=True,text=True)
    state=json.loads(queue.stdout)
    if queue.returncode or state.get('state')!='active' or not state.get('ready'):raise RuntimeError('Active FIFO qualification required')
    spec=importlib.util.spec_from_file_location('linkos_api',root/'scripts/desktop-api.py');api=importlib.util.module_from_spec(spec);spec.loader.exec_module(api)
    args.output.mkdir(parents=True,exist_ok=True)
    def adb(*command):
        return subprocess.run(['rtk','proxy',args.adb,'-s','emulator-5580',*command],check=True,capture_output=True,text=True,encoding='utf-8',timeout=15).stdout
    def wait(read,predicate,seconds=25):
        end=time.monotonic()+seconds;last=None
        while time.monotonic()<end:
            last=read()
            if predicate(last):return last
            time.sleep(.15)
        (args.output/'last-observation.json').write_text(json.dumps(last,ensure_ascii=False,indent=2),encoding='utf-8')
        raise AssertionError('Timed out waiting for expected call state')
    def snapshot():return api.call(args.output/'api','GET','/v1/calls')
    # API36 Telecom owns the call after answer; legacy console gsm list can be empty.
    def calls():return adb('shell','dumpsys','telecom').split('  mCallAudioManager:',1)[0]
    def call_ids(value):return set(re.findall(r'\[Call id=([^,]+),',value))
    def action(row,labels):
        button=next((a for a in row['actions'] if a['kind']=='button' and a['label'].strip().lower() in labels),None)
        if not button:raise AssertionError('Expected original call button missing: '+json.dumps(row,ensure_ascii=False))
        body={'device':snapshot()['device'],'id':row['id'],'revision':row['revision'],'action':button['id']}
        api.call(args.output/'api','POST','/v1/calls/action',body)
        return body
    numbers=['5550101','5550102'];started=[];owned=set();checks=[]
    def incoming(number):
        adb('emu','gsm','call',number);started.append(number)
        owned.update(call_ids(wait(calls,lambda s:'state=RINGING' in s)))
        return wait(snapshot,lambda s:bool(s['items']))['items'][0]
    try:
        wait(lambda:(args.output/'ready.json').exists(),bool,60)
        assert snapshot()['audio']=='phone'
        assert not re.search(r'inbound|outbound|active|ringing|held',adb('emu','gsm','list'),re.I),'Pre-existing emulator call preserved; refusing test'
        assert not call_ids(calls()),'Pre-existing Telecom call preserved; refusing test'
        if args.scenario=='answer-hangup':
            first=incoming(numbers[0])
            (args.output/'incoming.json').write_text(json.dumps(first,ensure_ascii=False,indent=2),encoding='utf-8')
            old=action(first,{'answer','accept','接听','接聽'});checks.append('original answer through authenticated desktop API')
            active=wait(calls,lambda s:'state=ACTIVE' in s and call_ids(s)==owned)
            (args.output/'active.txt').write_text(active,encoding='utf-8')
            # AOSP suppresses its ongoing notice while InCall UI is foreground.
            adb('shell','input','keyevent','KEYCODE_HOME')
            ongoing=wait(snapshot,lambda s:bool(s['items']) and s['items'][0]['revision']!=first['revision'])['items'][0]
            try:api.call(args.output/'api','POST','/v1/calls/action',old)
            except urllib.error.HTTPError as error:assert error.code==409
            else:raise AssertionError('Old call revision was accepted')
            checks.append('system telephony active and stale revision rejected')
            action(ongoing,{'hang up','end call','end','挂断','掛斷','结束通话','结束','結束通話'})
            wait(calls,lambda s:not call_ids(s))
            wait(snapshot,lambda s:not s['items']);checks.append('original hangup removes actual telephony call and desktop card')
        else:
            ringing=incoming(numbers[1])
            action(ringing,{'decline','reject','dismiss','拒接','拒绝','拒絕'})
            wait(calls,lambda s:not call_ids(s))
            wait(snapshot,lambda s:not s['items']);checks.append('original decline rejects actual emulator incoming call')
        (args.output/'passed.json').write_text(json.dumps({'passed':True,'scenario':args.scenario,'checks':checks,'audio':'phone','physical_audio_tested':False},ensure_ascii=False,indent=2),encoding='utf-8')
        print(json.dumps({'passed':True,'checks':len(checks),'real_business_calls':False}))
    finally:
        try:
            for number in started:
                if number in adb('emu','gsm','list'):adb('emu','gsm','cancel',number)
            # Emulator-only failure cleanup, and only if every remaining call is ours.
            remaining=call_ids(calls())
            if remaining and remaining<=owned:
                adb('shell','input','keyevent','KEYCODE_ENDCALL')
                wait(calls,lambda s:not call_ids(s))
        finally:(args.output/'stop').touch()


if __name__=='__main__':main()
