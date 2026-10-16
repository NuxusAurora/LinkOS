// Host-side acceptance math. All time/latency inputs are PC-local monotonic measurements.
export function percentile(values,p) {
  if(!values.length)return null;
  const sorted=[...values].sort((a,b)=>a-b);return sorted[Math.min(sorted.length-1,Math.floor(sorted.length*p))];
}
export function interval(before,after) {
  const seconds=(after.metrics.at-before.metrics.at)/1000;
  if(!(seconds>0))throw Error('Invalid local sample interval');
  return {seconds,received:after.pc.received-before.pc.received,decoded:after.metrics.decoded-before.metrics.decoded,
    drawn:after.metrics.drawn-before.metrics.drawn,different:after.metrics.different-before.metrics.different,
    differentFps:(after.metrics.different-before.metrics.different)/seconds,
    localP95Ms:percentile(after.metrics.latencyMs,.95),inflight:after.pc.inflight,buffered:after.pc.buffered,
    pending:after.metrics.pending,maxDecodeQueue:after.metrics.maxQueue,maxPending:after.metrics.maxPending};
}
export function longRun(samples,{seconds=600,minFps=24}={}) {
  if(samples.length<4)throw Error('Insufficient resource samples');
  const windows=samples.slice(1).map((s,i)=>interval(samples[i],s));
  const overall=interval(samples[0],samples.at(-1));
  if(overall.seconds<seconds)throw Error('Long run shorter than required');
  if(overall.differentFps<minFps||windows.some(w=>w.differentFps<minFps))throw Error('Different-picture FPS below target');
  if(samples.some(s=>s.pc.phase!=='streaming'||s.pc.recovering||s.metrics.disposed||s.metrics.errors.length||s.pc.inflight>4||s.pc.buffered>4194304||s.metrics.pending>32||s.metrics.maxQueue>8||s.metrics.maxPending>32||s.metrics.latencyMs.length>2048))throw Error('Stream or bounded queue invariant failed');
  const quarter=Math.max(1,Math.floor(windows.length/4));
  const early=percentile(windows.slice(0,quarter).map(w=>w.localP95Ms),.5),late=percentile(windows.slice(-quarter).map(w=>w.localP95Ms),.5);
  if(early===null||late===null||late>Math.max(100,early+30))throw Error('Local latency grows with duration');
  // Exclude first-minute initialization before comparing median process/resource plateaus.
  const stable=samples.filter(s=>s.metrics.at-samples[0].metrics.at>=60000);
  const n=Math.max(1,Math.floor(stable.length/3));const drift={};
  for(const [key,absolute,relative] of [['pcPrivateBytes',33554432,.2],['androidPssKiB',32768,.2],['handles',80,.1],['threads',12,.1]]) {
    const values=stable.map(s=>s.resources[key]);
    if(values.some(v=>!Number.isFinite(v)||v<=0))throw Error('Missing resource measurement: '+key);
    const first=percentile(values.slice(0,n),.5),last=percentile(values.slice(-n),.5);
    drift[key]={first,last,delta:last-first,allowance:Math.max(absolute,first*relative)};
    if(last-first>drift[key].allowance)throw Error('Resources accumulate: '+key);
  }
  return {overall,windows,latency:{earlyP95Ms:early,lateP95Ms:late},drift};
}
