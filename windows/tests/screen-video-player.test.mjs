import test from 'node:test';
import assert from 'node:assert/strict';
import {ScreenVideoPlayer} from '../src/screen-video-player.mjs';
const config={generation:1,width:576,height:1280,sps:'000000016742001f',pps:'0000000168aa'};
function fixture() {
  let clears=0;const context={drawImage(){},getImageData(){return {data:[1,2,3]}},clearRect(){clears++}};
  const canvas={width:0,height:0,getContext(){return context}};globalThis.document={createElement(){return {...canvas}}};
  const decoders=[],consumed=[],errors=[];let closes=0;
  class Decoder {
    static async isConfigSupported(){return {supported:true}}
    constructor(callbacks){this.callbacks=callbacks;this.state='unconfigured';this.decodeQueueSize=0;decoders.push(this)}
    configure(){this.state='configured'}
    decode(chunk){this.last=chunk}
    close(){this.state='closed';closes++}
  }
  const player=new ScreenVideoPlayer({Decoder,Chunk:class{constructor(o){Object.assign(this,o)}},canvas,consume:async(g,s)=>{consumed.push([g,s])},fail:e=>errors.push(e),raf:()=>1,cancel(){},now:()=>100});
  const packet=(sequence=0,key=1)=>{const b=new ArrayBuffer(30),v=new DataView(b);v.setUint32(0,1);v.setUint32(4,sequence);v.setBigUint64(8,BigInt(sequence+1));v.setUint8(16,key);new Uint8Array(b,24).set([0,0,0,1,key?0x65:0x41,0xaa]);return b;};
  return {player,decoders,consumed,errors,packet,get closes(){return closes},get clears(){return clears}};
}
test('AVC keyframes include configuration and local consumption does not gate the next frame',async()=>{
  const f=fixture();await f.player.configure(config);f.player.feed(f.packet());assert.equal(f.decoders[0].last.data.length,20);f.player.feed(f.packet(1,0));assert.equal(f.player.sequence,2);assert.deepEqual(f.consumed,[[1,0],[1,1]]);f.player.dispose();
});
test('decode backlog and repeated/non-key start are rejected before decode',async()=>{
  const f=fixture();await f.player.configure(config);assert.throws(()=>f.player.feed(f.packet(0,0)));f.decoders[0].decodeQueueSize=8;assert.throws(()=>f.player.feed(f.packet()));assert.equal(f.decoders[0].last,undefined);f.player.dispose();
});
test('only one decoded frame is retained and late output after dispose is closed',async()=>{
  const f=fixture();await f.player.configure(config);let closed=0;const frame=()=>({displayWidth:576,displayHeight:1280,timestamp:1,close(){closed++}});
  f.decoders[0].callbacks.output(frame());f.decoders[0].callbacks.output(frame());assert.equal(closed,1);f.player.dispose();f.decoders[0].callbacks.output(frame());assert.equal(closed,3);assert.equal(f.closes,1);assert.equal(f.player.received.size,0);assert.ok(f.clears>=2);assert.equal(f.player.sps.length,0);
});
test('decoded dimensions are checked against the negotiated config',async()=>{
  const f=fixture();await f.player.configure(config);let closed=false;f.decoders[0].callbacks.output({displayWidth:1,displayHeight:1,close(){closed=true}});assert.ok(closed);assert.equal(f.errors.length,1);assert.equal(f.player.disposed,true);
});

test('recovery retires old decoder callbacks and requires next config and IDR',async()=>{
 const f=fixture(),requests=[];f.player.deps.recover=async g=>requests.push(g);
 await f.player.configure(config);f.player.feed(f.packet());const old=f.decoders[0];
 f.player.error(Error('injected decoder failure'));assert.deepEqual(requests,[1]);assert.equal(f.player.disposed,false);assert.equal(f.player.recovering,true);
 let closed=0;old.callbacks.output({displayWidth:576,displayHeight:1280,timestamp:1,close(){closed++}});old.callbacks.error(Error('late error'));
 assert.equal(closed,1);assert.deepEqual(requests,[1]);assert.equal(f.player.feed(f.packet(1,0)),false);
 await f.player.configure({...config,generation:2,width:1280,height:576});assert.equal(f.player.recovering,false);
 const delta=f.packet(0,0);new DataView(delta).setUint32(0,2);assert.throws(()=>f.player.feed(delta));
 const key=f.packet();new DataView(key).setUint32(0,2);assert.equal(f.player.feed(key),true);assert.deepEqual(f.consumed.at(-1),[2,0]);f.player.dispose();
});
test('an unsupported new config ends instead of requesting a retired generation',async()=>{
 const f=fixture(),requests=[];f.player.deps.recover=async g=>requests.push(g);
 await f.player.configure(config);f.player.deps.Decoder.isConfigSupported=async()=>({supported:false});
 await assert.rejects(f.player.configure({...config,generation:2}));assert.equal(f.player.disposed,true);assert.equal(f.errors.length,1);assert.deepEqual(requests,[]);
});

test('a late recovery failure cannot clear or stop a new generation after its first IDR',async()=>{
 const f=fixture();let rejectRecovery;
 f.player.deps.recover=()=>new Promise((_,reject)=>{rejectRecovery=reject});
 await f.player.configure(config);f.player.error(Error('generation 1 decoder failure'));
 await f.player.configure({...config,generation:2});
 const key=f.packet();new DataView(key).setUint32(0,2);assert.equal(f.player.feed(key),true);
 const clears=f.clears;
 rejectRecovery(Error('retired recovery failed'));await Promise.resolve();
 assert.equal(f.player.disposed,false);assert.equal(f.decoders[1].state,'configured');
 assert.equal(f.clears,clears);assert.deepEqual(f.errors,[]);
 const delta=f.packet(1,0);new DataView(delta).setUint32(0,2);assert.equal(f.player.feed(delta),true);
 f.player.dispose();
});

test('the current recovery failure still ends and clears the player exactly once',async()=>{
 const f=fixture();let rejectRecovery;
 f.player.deps.recover=()=>new Promise((_,reject)=>{rejectRecovery=reject});
 await f.player.configure(config);f.player.error(Error('decoder failure'));
 const error=Error('current recovery failed');rejectRecovery(error);await Promise.resolve();
 assert.equal(f.player.disposed,true);assert.equal(f.decoders[0].state,'closed');
 assert.deepEqual(f.errors,[error]);assert.equal(f.player.received.size,0);assert.equal(f.player.sps.length,0);
});

test('a retired recovery cannot end a new configuration while decoder support is pending',async()=>{
 const f=fixture();let rejectRecovery,resolveSupport;
 f.player.deps.recover=()=>new Promise((_,reject)=>{rejectRecovery=reject});
 await f.player.configure(config);f.player.error(Error('old decoder failure'));
 f.player.deps.Decoder.isConfigSupported=()=>new Promise(resolve=>{resolveSupport=resolve});
 const configuring=f.player.configure({...config,generation:2});
 rejectRecovery(Error('retired recovery failed'));await Promise.resolve();
 assert.equal(f.player.disposed,false);assert.deepEqual(f.errors,[]);
 resolveSupport({supported:true});await configuring;
 assert.equal(f.decoders[1].state,'configured');f.player.dispose();
});

test('recovery rejection after explicit disposal does not stop again',async()=>{
 const f=fixture();let rejectRecovery;
 f.player.deps.recover=()=>new Promise((_,reject)=>{rejectRecovery=reject});
 await f.player.configure(config);f.player.error(Error('decoder failure'));f.player.dispose();
 const clears=f.clears;rejectRecovery(Error('late recovery failed'));await Promise.resolve();
 assert.deepEqual(f.errors,[]);assert.equal(f.clears,clears);assert.equal(f.closes,1);
});
