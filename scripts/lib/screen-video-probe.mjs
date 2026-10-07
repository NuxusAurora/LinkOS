// Temporary capability-test envelope, deliberately outside protocol/ and production routing.
export const MAX_UNIT=1_048_576;
export class PacketReader {
  #buffer=Buffer.alloc(0);
  push(chunk) {
    if(chunk.length>MAX_UNIT+65536)throw Error('Input chunk exceeds probe budget');
    this.#buffer=Buffer.concat([this.#buffer,chunk]);
    const packets=[];
    while(this.#buffer.length>=4) {
      const length=this.#buffer.readUInt32BE(0);
      if(length<2 || length>MAX_UNIT+13)throw Error('Invalid probe packet length');
      if(this.#buffer.length<length+4)break;
      packets.push(parsePacket(this.#buffer.subarray(4,4+length)));
      this.#buffer=this.#buffer.subarray(4+length);
    }
    if(this.#buffer.length>MAX_UNIT+17)throw Error('Partial packet exceeds probe budget');
    return packets;
  }
  end() { if(this.#buffer.length)throw Error('Truncated probe packet'); }
}
export function parsePacket(packet) {
  const type=packet[0];
  if(type===1) {
    if(packet.length<14 || packet.length>MAX_UNIT+13)throw Error('Invalid access unit length');
    const flags=packet.readUInt32BE(1),pts=packet.readBigInt64BE(5);
    if(![0,1].includes(flags) || pts<0n || pts>BigInt(Number.MAX_SAFE_INTEGER))throw Error('Invalid AVC flags/timestamp');
    const data=packet.subarray(13);
    nalUnits(data); // Bound and validate framing before submitting to a decoder.
    return {type,flags,pts:Number(pts),data};
  }
  if(![0,2,3].includes(type) || packet.length>16385)throw Error('Invalid probe metadata');
  const value=JSON.parse(new TextDecoder('utf-8',{fatal:true}).decode(packet.subarray(1)));
  if(!value || typeof value!=='object' || Array.isArray(value))throw Error('Invalid metadata shape');
  return {type,value};
}
export function nalUnits(data) {
  if(data.length<5 || data.length>MAX_UNIT)throw Error('Invalid Annex B size');
  const starts=[];
  for(let i=0;i<data.length-3;i++) {
    if(data[i]===0 && data[i+1]===0) {
      const prefix=data[i+2]===1?3:(data[i+2]===0 && data[i+3]===1?4:0);
      if(prefix) { starts.push({offset:i,start:i+prefix});i+=prefix-1; }
    }
  }
  if(!starts.length || starts[0].offset!==0 || starts.length>256)throw Error('Invalid Annex B framing');
  return starts.map((row,index)=> {
    const end=starts[index+1]?.offset??data.length;
    if(end<=row.start || data[row.start]&128)throw Error('Invalid NAL header');
    const type=data[row.start]&31;
    if(type<1 || type>23)throw Error('Invalid NAL type');
    return {type,data:data.subarray(row.start,end)};
  });
}
export function configuration(value) {
  if(value.type!=='config' || !Number.isInteger(value.generation) || value.generation<1 || value.generation>64
    || !Number.isInteger(value.width) || !Number.isInteger(value.height)
    || Math.min(value.width,value.height)<16 || Math.min(value.width,value.height)>720
    || Math.max(value.width,value.height)>1280)throw Error('Invalid codec dimensions/generation');
  const buffers=['csd0','csd1'].map(key=> {
    const data=value[key];
    if(!Array.isArray(data) || data.length>8192 || data.some(byte=>!Number.isInteger(byte)||byte<0||byte>255))throw Error('Invalid codec bytes');
    return Buffer.from(data);
  });
  const csd=Buffer.concat(buffers),nals=nalUnits(csd),sps=nals.find(n=>n.type===7);
  if(!sps || sps.data.length<4 || !nals.some(n=>n.type===8))throw Error('Missing SPS/PPS');
  const codec='avc1.'+sps.data.subarray(1,4).toString('hex');
  return {codec,csd,codedWidth:value.width,codedHeight:value.height,generation:value.generation};
}
