import {execFileSync} from 'node:child_process';
import {mkdirSync,statSync,openSync,writeSync,closeSync,createReadStream} from 'node:fs';
import {resolve} from 'node:path';
import {createHash} from 'node:crypto';
const dir=resolve(process.argv[2] || 'artifacts/sprint3-device');mkdirSync(dir,{recursive:true});const path=resolve(dir,'benchmark.mp4');
execFileSync('ffmpeg',['-hide_banner','-loglevel','error','-f','lavfi','-i','testsrc2=size=640x360:rate=24','-t','4','-c:v','libx264','-pix_fmt','yuv420p','-an','-y',path],{stdio:'inherit'});
// A legal MP4 free atom pads a playable synthetic video to exactly 100 MiB.
const padding=100*1024*1024-statSync(path).size;if(padding<8)throw Error('fixture unexpectedly large');
const fd=openSync(path,'a');try {const header=Buffer.alloc(8);header.writeUInt32BE(padding);header.write('free',4);writeSync(fd,header);const zero=Buffer.alloc(65536);for(let rest=padding-8;rest>0;rest-=Math.min(rest,zero.length))writeSync(fd,zero,0,Math.min(rest,zero.length));}finally {closeSync(fd)}
const hash=createHash('sha256');for await(const chunk of createReadStream(path))hash.update(chunk);console.log(JSON.stringify({bytes:statSync(path).size,sha256:hash.digest('hex'),path},null,2));
