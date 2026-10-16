import test from 'node:test';
import assert from 'node:assert/strict';
import {PacketReader,parsePacket,configuration,MAX_UNIT} from '../lib/screen-video-probe.mjs';
const config={type:'config',generation:1,width:576,height:1280,csd0:[0,0,0,1,0x67,0x42,0xc0,0x1f],csd1:[0,0,0,1,0x68,0x11]};
const envelope=value=> {const b=Buffer.from(JSON.stringify(value)),h=Buffer.alloc(5);h.writeUInt32BE(b.length+1);return Buffer.concat([h,b]);};
test('fragmented/coalesced config packets preserve framing and actual SPS codec',()=> {
  const p=new PacketReader(),b=envelope(config);
  assert.deepEqual(p.push(b.subarray(0,3)),[]);
  const packets=p.push(Buffer.concat([b.subarray(3),b]));assert.equal(packets.length,2);p.end();
  assert.equal(configuration(packets[0].value).codec,'avc1.42c01f');
});
test('oversized lengths and lost partial packets fail before decoder input',()=> {
  const h=Buffer.alloc(4);h.writeUInt32BE(MAX_UNIT+14);assert.throws(()=>new PacketReader().push(h));
  const p=new PacketReader();p.push(Buffer.from([0,0]));assert.throws(()=>p.end());
});
test('codec dimensions, missing parameter sets and byte types are rejected',()=> {
  for(const bad of [{...config,width:4096},{...config,generation:0},{...config,csd1:[]},{...config,csd0:[300]}])assert.throws(()=>configuration(bad));
});
test('Annex B media, key flags and monotonic-safe timestamp boundaries are validated',()=> {
  const b=Buffer.alloc(19);b[0]=1;b.writeUInt32BE(1,1);b.writeBigInt64BE(123n,5);b.set([0,0,0,1,0x65,1],13);
  assert.equal(parsePacket(b).pts,123);b.writeUInt32BE(2,1);assert.throws(()=>parsePacket(b));
  b.writeUInt32BE(0,1);b.writeBigInt64BE(-1n,5);assert.throws(()=>parsePacket(b));
  b.writeBigInt64BE(124n,5);b[13]=4;assert.throws(()=>parsePacket(b));
});
