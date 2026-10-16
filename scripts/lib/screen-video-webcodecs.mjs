/** Inject only into the leased Tauri WebView via CDP. No network/CSP changes or bundled UI. */
export function installVideoProbe() {
  if(window.__videoProbe)throw Error('Probe already installed');
  const panel=document.createElement('div');
  panel.id='video-capability-probe';
  panel.style='position:fixed;inset:0;z-index:99999;background:#141c26;color:white;padding:24px;display:flex;flex-direction:column;align-items:center;gap:12px;font:16px system-ui';
  const heading=document.createElement('div');heading.textContent='LinkOS · AVC capability test';
  const canvas=document.createElement('canvas');canvas.style='max-height:78vh;max-width:90vw;object-fit:contain';
  const detail=document.createElement('div');detail.textContent='Waiting for real Android encoder output';
  panel.append(heading,canvas,detail);document.body.append(panel);
  const context=canvas.getContext('2d',{alpha:false});
  const sample=document.createElement('canvas');sample.width=16;sample.height=16;
  const sampler=sample.getContext('2d',{willReadFrequently:true});
  const metrics={secureContext:isSecureContext,videoDecoder:typeof VideoDecoder!=='undefined',userAgent:navigator.userAgent,
    decoded:0,drawn:0,different:0,superseded:0,maxDecodeQueue:0,maxPending:0,errors:[],configs:[],latencyMs:[]};
  let decoder,latest,generation=0,disposed=false,ready=false,raf,lastHash,lastPts=-1;
  const received=new Map();
  function fail(error) { if(metrics.errors.length<8)metrics.errors.push(String(error));detail.textContent=String(error); }
  function render() {
    if(disposed)return;
    if(latest) {
      const frame=latest;latest=null;
      try {
        context.drawImage(frame,0,0,canvas.width,canvas.height);metrics.drawn++;
        sampler.drawImage(canvas,0,0,16,16);
        const pixels=sampler.getImageData(0,0,16,16).data;
        let hash=2166136261;for(const value of pixels)hash=Math.imul(hash^value,16777619)>>>0;
        if(hash!==lastHash) { metrics.different++;lastHash=hash; }
        const at=received.get(frame.timestamp);received.delete(frame.timestamp);
        if(at!==undefined) { if(metrics.latencyMs.length===2048)metrics.latencyMs.shift();metrics.latencyMs.push(performance.now()-at); }
        detail.textContent=`${canvas.width} × ${canvas.height} | decoded ${metrics.decoded} | drawn ${metrics.drawn} | different ${metrics.different}`;
      } catch(error) { fail(error); }
      finally { frame.close(); }
    }
    raf=requestAnimationFrame(render);
  }
  window.__videoProbe={
    metrics,
    async configure(config) {
      if(disposed)throw Error('Probe disposed');
      ready=false;generation=config.generation;lastPts=-1;
      if(latest)latest.close();latest=null;if(decoder && decoder.state!=='closed')decoder.close();received.clear();
      if(!isSecureContext || typeof VideoDecoder==='undefined')throw Error('WebCodecs unavailable in the real WebView');
      const base={codec:config.codec,codedWidth:config.codedWidth,codedHeight:config.codedHeight,optimizeForLatency:true};
      const support={};
      for(const hardwareAcceleration of ['prefer-hardware','no-preference','prefer-software']) {
        try { support[hardwareAcceleration]=(await VideoDecoder.isConfigSupported({...base,hardwareAcceleration})).supported; }
        catch(error) { support[hardwareAcceleration]=String(error); }
      }
      const preference=support['prefer-hardware']===true?'prefer-hardware':'no-preference';
      metrics.configs.push({...base,support,selectedPreference:preference,generation});
      if(support[preference]!==true)throw Error('Actual AVC configuration unsupported');
      const current=generation;canvas.width=config.codedWidth;canvas.height=config.codedHeight;
      decoder=new VideoDecoder({output(frame) {
        if(disposed || current!==generation) { frame.close();return; }
        metrics.decoded++;
        if(latest) { received.delete(latest.timestamp);latest.close();metrics.superseded++; }
        latest=frame;
      },error:fail});
      decoder.configure({...base,hardwareAcceleration:preference});ready=true;
      return metrics.configs.at(-1);
    },
    feed(flags,pts,data) {
      if(disposed || !ready || decoder.state!=='configured')throw Error('Decoder not ready');
      if(pts<=lastPts || data.length>1_064_960 || decoder.decodeQueueSize>=12 || received.size>=64)throw Error('Decoder input budget/order violated');
      lastPts=pts;received.set(pts,performance.now());
      try { decoder.decode(new EncodedVideoChunk({type:flags===1?'key':'delta',timestamp:pts,data:new Uint8Array(data)})); }
      catch(error) { received.delete(pts);fail(error);throw error; }
      metrics.maxDecodeQueue=Math.max(metrics.maxDecodeQueue,decoder.decodeQueueSize);
      metrics.maxPending=Math.max(metrics.maxPending,received.size);
    },
    snapshot() { return {...metrics,at:performance.now(),pending:received.size,decoderState:decoder?.state}; },
    stop() {
      if(disposed)return;disposed=true;generation++;ready=false;cancelAnimationFrame(raf);
      if(latest)latest.close();latest=null;if(decoder && decoder.state!=='closed')decoder.close();received.clear();
      context.clearRect(0,0,canvas.width,canvas.height);panel.remove();
      return {disposed,pending:received.size,decoderState:decoder?.state};
    }
  };
  window.addEventListener('beforeunload',()=>window.__videoProbe.stop(),{once:true});
  raf=requestAnimationFrame(render);
  return {secureContext:metrics.secureContext,videoDecoder:metrics.videoDecoder,userAgent:metrics.userAgent};
}
