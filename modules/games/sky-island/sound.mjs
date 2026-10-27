// Original CC0 assets, bundled offline. Provenance: audio/SOURCES.md.
export const SOUND_FILES=Object.freeze({
  rifle:'laserSmall_000.ogg',machine:'laserSmall_001.ogg',rocket:'thrusterFire_000.ogg',
  throw:'phaserDown1.ogg',explode:'explosionCrunch_000.ogg',hit:'impactMetal_000.ogg',
  eliminate:'lowDown.ogg',jump:'phaseJump1.ogg',reload:'assaultriflereload1_0.wav',
  pickup:'powerUp1.ogg',heal:'powerUp3.ogg',equip:'pepSound1.ogg',
  start:'threeTone1.ogg',end:'lowThreeTone.ogg'
});
export const SOUND_KINDS=Object.freeze(Object.keys(SOUND_FILES));

export class GameSound {
  constructor(create=()=>new AudioContext({latencyHint:'interactive'}),fetchAsset=(url,options)=>fetch(url,options)){
    this.create=create;this.fetchAsset=fetchAsset;this.context=null;this.output=null;this.buffers=new Map();
    this.active=new Set();this.enabled=true;this.visible=true;this.closed=false;this.problem=false;
    this.loading=null;this.abort=new AbortController();
  }
  async load(){
    if(this.buffers.size===SOUND_KINDS.length)return;
    if(!this.loading)this.loading=(async()=>{
      const timer=setTimeout(()=>this.abort.abort(),10000);
      try{
        const rows=await Promise.all(SOUND_KINDS.map(async kind=>{
          const response=await this.fetchAsset('/audio/'+SOUND_FILES[kind],{signal:this.abort.signal,cache:'force-cache'});
          if(!response.ok)throw Error('Missing sound asset');
          const bytes=await response.arrayBuffer();
          if(bytes.byteLength===0||bytes.byteLength>1048576)throw Error('Invalid sound size');
          const buffer=await this.context.decodeAudioData(bytes);
          if(!Number.isFinite(buffer.duration)||buffer.duration<=0||buffer.duration>5)throw Error('Invalid sound duration');
          return [kind,buffer];
        }));
        if(!this.closed)this.buffers=new Map(rows);
      }finally{clearTimeout(timer);}
    })();
    await this.loading;
  }
  // Call directly from a user gesture; never queue old gameplay while autoplay is blocked.
  async unlock(){
    if(this.closed||!this.enabled||!this.visible)return false;
    try{
      if(!this.context){
        const c=this.create();this.context=c;
        const limiter=c.createDynamicsCompressor();limiter.threshold.value=-16;
        limiter.knee.value=10;limiter.ratio.value=12;limiter.attack.value=.003;limiter.release.value=.12;
        const gain=c.createGain();gain.gain.value=.6;limiter.connect(gain);gain.connect(c.destination);this.output=limiter;
      }
      const resume=this.context.state==='running'?Promise.resolve():this.context.resume();
      await Promise.all([resume,this.load()]);
      this.problem=!this.closed&&this.context.state!=='running';return !this.closed&&!this.problem;
    }catch{if(!this.closed)this.problem=true;return false;}
  }
  play(events){
    const c=this.context;
    if(this.closed||!this.enabled||!this.visible||c?.state!=='running')return;
    for(const event of events.slice(0,64)){
      if(this.active.size>=24)break;
      const buffer=this.buffers.get(event.kind);
      if(!buffer||!Number.isFinite(event.x))continue;
      let source,pan;
      try{
        source=c.createBufferSource();source.buffer=buffer;pan=c.createStereoPanner();
        pan.pan.value=Math.max(-.75,Math.min(.75,(event.x-800)/800));
        source.connect(pan);pan.connect(this.output);
        source.onended=()=>{this.active.delete(source);source.disconnect();pan.disconnect();};
        this.active.add(source);source.start();
      }catch{this.active.delete(source);source?.disconnect();pan?.disconnect();this.problem=true;}
    }
  }
  stop(){for(const source of this.active){try{source.stop();source.onended?.();}catch{}}this.active.clear();}
  setEnabled(value){this.enabled=!!value;if(!this.enabled){this.stop();void this.context?.suspend().catch(()=>{});}}
  setVisible(value){this.visible=!!value;if(!this.visible){this.stop();void this.context?.suspend().catch(()=>{});}}
  close(){this.closed=true;this.abort.abort();this.stop();this.buffers.clear();void this.context?.close().catch(()=>{});}
}
