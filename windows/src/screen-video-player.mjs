/** Decoder owner; injected resources make teardown/order/queue boundaries independently testable. */
export class ScreenVideoPlayer {
  /** @param {{Decoder:any,Chunk:any,canvas:HTMLCanvasElement,consume:(g:number,s:number)=>Promise<unknown>,presented?:(g:number,t:number)=>void,recover?:(g:number)=>Promise<unknown>,fail:(e:unknown)=>void,raf:(f:FrameRequestCallback)=>number,cancel:(id:number)=>void,now:()=>number}} deps */
  constructor(deps) {
    this.deps=deps;this.generation=0;this.sequence=0;this.lastPts=-1;this.disposed=false;this.configuring=false;
    this.epoch=0;this.recovering=false;this.lastPresented=/** @type {{generation:number,time_us:number,at:number}|null} */(null);
    /** @type {any} */ this.decoder=null;
    /** @type {any} */ this.latest=null;
    this.sps=new Uint8Array();this.pps=new Uint8Array();this.raf=0;
    /** @type {Map<number,number>} */ this.received=new Map();
    this.metrics={decoded:0,drawn:0,different:0,superseded:0,maxQueue:0,maxPending:0,recoveries:0,recoveryErrors:/** @type {string[]} */([]),latencyMs:/** @type {number[]} */([]),errors:/** @type {string[]} */([])};
    this.sample=document.createElement('canvas');this.sample.width=16;this.sample.height=16;this.hash=-1;
  }
  /** @param {string} text */
  hex(text){if(!/^(?:[0-9a-f]{2})+$/.test(text)||text.length>8192)throw Error('视频配置无效');return Uint8Array.from(text.match(/../g)??[],x=>parseInt(x,16));}
  /** @param {any} config */
  async configure(config) {
    if(this.disposed || this.configuring || config.generation!==this.generation+1)throw Error('视频配置代际无效');
    this.configuring=true;const generation=config.generation;
    this.retire();const epoch=this.epoch;
    try {
      const sps=this.hex(config.sps),pps=this.hex(config.pps);const header=sps[2]===1?3:4;
      if((sps[header]&31)!==7 || sps.length<header+4 || config.width<16 || config.height<16 || Math.max(config.width,config.height)>1920 || Math.min(config.width,config.height)>1080)throw Error('视频尺寸或SPS无效');
      const codec='avc1.'+[...sps.slice(header+1,header+4)].map(x=>x.toString(16).padStart(2,'0')).join('');
      const base={codec,codedWidth:config.width,codedHeight:config.height,optimizeForLatency:true};
      let preference='prefer-hardware';let support=await this.deps.Decoder.isConfigSupported({...base,hardwareAcceleration:preference});
      if(!support.supported){preference='no-preference';support=await this.deps.Decoder.isConfigSupported({...base,hardwareAcceleration:preference});}
      if(this.disposed || this.epoch!==epoch)return;
      if(!support.supported)throw Error('这台电脑无法解码手机的视频配置');
      if(this.latest)this.latest.close();this.latest=null;if(this.decoder&&this.decoder.state!=='closed')this.decoder.close();this.received.clear();
      this.generation=generation;this.sequence=0;this.lastPts=-1;this.sps=sps;this.pps=pps;this.recovering=false;
      this.deps.canvas.width=config.width;this.deps.canvas.height=config.height;
      this.decoder=new this.deps.Decoder({output:(/** @type {any} */ frame)=>{
        if(this.disposed || this.epoch!==epoch || this.recovering || this.generation!==generation){frame.close();return;}
        if(frame.displayWidth!==config.width || frame.displayHeight!==config.height){frame.close();this.error(Error('解码画面尺寸与配置不一致'));return;}
        this.metrics.decoded++;
        if(this.latest){this.received.delete(this.latest.timestamp);this.latest.close();this.metrics.superseded++;}
        this.latest=frame;
      },error:(/** @type {unknown} */ e)=>{if(this.epoch===epoch)this.error(e)}});
      this.decoder.configure({...base,hardwareAcceleration:preference});
      if(!this.raf)this.raf=this.deps.raf(()=>this.render());
    }catch(e){this.dispose();this.deps.fail(e);throw e;}finally{this.configuring=false;}
  }
  /** @param {ArrayBuffer} bytes */
  feed(bytes) {
    if(bytes.byteLength<=24 || bytes.byteLength>2097176)throw Error('视频包络不可用');
    const v=new DataView(bytes),generation=v.getUint32(0),sequence=v.getUint32(4),pts=Number(v.getBigUint64(8)),key=v.getUint8(16);
    if(generation<this.generation || (this.recovering && generation===this.generation))return false;
    if(this.disposed || this.configuring || this.decoder?.state!=='configured')throw Error('视频解码器不可用');
    if(generation!==this.generation || sequence!==this.sequence || pts<=this.lastPts || !Number.isSafeInteger(pts) || key>1 || (sequence===0 && key!==1) || this.decoder.decodeQueueSize>=8 || this.received.size>=32)throw Error('视频顺序或解码预算超限');
    const unit=new Uint8Array(bytes,24);let data=unit;
    if(key){data=new Uint8Array(this.sps.length+this.pps.length+unit.length);data.set(this.sps);data.set(this.pps,this.sps.length);data.set(unit,this.sps.length+this.pps.length);}
    this.received.set(pts,this.deps.now());this.decoder.decode(new this.deps.Chunk({type:key?'key':'delta',timestamp:pts,data}));
    this.sequence++;this.lastPts=pts;this.metrics.maxQueue=Math.max(this.metrics.maxQueue,this.decoder.decodeQueueSize);this.metrics.maxPending=Math.max(this.metrics.maxPending,this.received.size);
    // ACK releases only the four-unit local IPC window, never gates the phone's next frame.
    const epoch=this.epoch;void this.deps.consume(generation,sequence).catch(e=>{if(!this.disposed && this.epoch===epoch)this.error(e)});return true;
  }
  render() {
    if(this.disposed)return;
    if(this.latest) {
      const frame=this.latest;this.latest=null;
      try {
        const c=this.deps.canvas.getContext('2d',{alpha:false});if(!c)throw Error('无法显示视频');c.drawImage(frame,0,0,this.deps.canvas.width,this.deps.canvas.height);this.metrics.drawn++;
        this.lastPresented={generation:this.generation,time_us:frame.timestamp,at:this.deps.now()};this.deps.presented?.(this.generation,frame.timestamp);
        const sampler=this.sample.getContext('2d',{willReadFrequently:true});if(sampler){sampler.drawImage(this.deps.canvas,0,0,16,16);const pixels=sampler.getImageData(0,0,16,16).data;let hash=2166136261;for(const b of pixels)hash=Math.imul(hash^b,16777619)>>>0;if(hash!==this.hash){this.metrics.different++;this.hash=hash;}}
        const received=this.received.get(frame.timestamp);this.received.delete(frame.timestamp);if(received!==undefined){if(this.metrics.latencyMs.length>=2048)this.metrics.latencyMs.shift();this.metrics.latencyMs.push(this.deps.now()-received);}
      }catch(e){this.error(e)}finally{frame.close()}
    }
    if(!this.disposed)this.raf=this.deps.raf(()=>this.render());
  }
  /** @param {unknown} e */
  error(e){if(this.disposed || this.recovering)return;
    if(this.deps.recover && this.generation>0){const generation=this.generation;this.reset(generation);const epoch=this.epoch;this.metrics.recoveries++;if(this.metrics.recoveryErrors.length<8)this.metrics.recoveryErrors.push(String(e));void this.deps.recover(generation).catch(error=>{if(!this.disposed && this.epoch===epoch && this.generation===generation){this.dispose();this.deps.fail(error)}});return;}
    if(this.metrics.errors.length<8)this.metrics.errors.push(String(e));this.dispose();this.deps.fail(e);}
  /** @param {number} generation */
  reset(generation){if(generation<this.generation || this.disposed)return;if(generation!==this.generation)throw Error('视频恢复代际无效');this.recovering=true;this.retire();}
  retire(){this.lastPresented=null;this.epoch++;if(this.latest)this.latest.close();this.latest=null;if(this.decoder&&this.decoder.state!=='closed')this.decoder.close();this.decoder=null;this.received.clear();this.deps.canvas.getContext('2d')?.clearRect(0,0,this.deps.canvas.width,this.deps.canvas.height);this.sample.getContext('2d')?.clearRect(0,0,16,16);}
  dispose(){this.lastPresented=null;if(this.disposed)return;this.disposed=true;this.generation++;this.deps.cancel(this.raf);if(this.latest)this.latest.close();this.latest=null;if(this.decoder&&this.decoder.state!=='closed')this.decoder.close();this.received.clear();this.sps=new Uint8Array();this.pps=new Uint8Array();this.deps.canvas.getContext('2d')?.clearRect(0,0,this.deps.canvas.width,this.deps.canvas.height);this.sample.getContext('2d')?.clearRect(0,0,16,16);}
}
