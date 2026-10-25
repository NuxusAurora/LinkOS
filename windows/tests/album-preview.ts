// Explicit renderer fixture only; no production peer, media reads or deletion.
import '../src/style.css';
import '../src/phone-shell.css';
const device='a'.repeat(64),id='b'.repeat(32),calls:{command:string;args:any}[]=[];
const state={id:'',device,directory:'',phase:'',detail:'',total:0,completed:0,failed:0,cleaned:0,bytes:0,current:'',errors:[] as string[],can_cleanup:false,listed:0,selected:0,pause_requested:false};
const rows=Array.from({length:125},(_,n)=>({id:n.toString(16).padStart(32,'0'),name:n===0?'相册中的长名称 图片与视频 <img src=x onerror=alert(1)>.jpg':`照片 ${n}.jpg`,mime:n%3?'image/jpeg':'video/mp4',modified:Math.floor(new Date(n<105?'2026-10-01T12:00:00':'2026-10-22T12:00:00').getTime()/1000),size:1048576,selected:false}));
const matching=(q:any)=>rows.filter(e=>(q.from===null||e.modified>=q.from)&&(q.to===null||e.modified<q.to));
const notices:string[]=[];
const thumbnails={delay:35,active:0,maxActive:0,unsupported:false,fail:[] as string[]};
function thumbnailData(entry:string){const n=parseInt(entry,16),canvas=document.createElement('canvas');canvas.width=4;canvas.height=4;const ctx=canvas.getContext('2d')!;ctx.fillStyle=`rgb(${n%255},80,${255-n%255})`;ctx.fillRect(0,0,4,4);return canvas.toDataURL('image/jpeg');}
Object.assign(window,{isTauri:true,albumFixture:{state,calls,rows,notices,thumbnails,thumbnailData},__TAURI_INTERNALS__:{invoke:async(command:string,args:any={})=>{
  if(command!=='album_status'&&command!=='album_catalog')calls.push({command,args});
  if(command==='album_status')return {...state};
  if(command==='album_scan'){Object.assign(state,{id,phase:'listing',detail:'正在读取图片和视频',listed:0,selected:0});return id;}
  if(command==='album_catalog'){const q=args.query,filtered=matching(q);return {entries:filtered.slice(q.offset,q.offset+100).map(r=>({...r})),total:filtered.length,next:q.offset+100<filtered.length?q.offset+100:null,selected:rows.filter(r=>r.selected).length,selected_filtered:filtered.filter(r=>r.selected).length};}
  if(command==='album_thumbnail'){thumbnails.active++;thumbnails.maxActive=Math.max(thumbnails.maxActive,thumbnails.active);try{await new Promise(resolve=>setTimeout(resolve,thumbnails.delay));if(thumbnails.unsupported)return null;if(thumbnails.fail.includes(args.query.entry))throw Error('fixture preview unavailable');return thumbnailData(args.query.entry);}finally{thumbnails.active--;}}
  if(command==='album_select'||command==='album_select_range'){const q=args.selection;for(const row of command==='album_select_range'?matching(q):rows.filter(r=>q.entries.includes(r.id)))row.selected=q.selected;state.selected=rows.filter(r=>r.selected).length;return null;}
  if(command==='album_begin'){Object.assign(state,{phase:'backing_up',detail:'正在备份到电脑',total:state.selected,directory:'D:/Album/LinkOS-Album-fixture'});return true;}
  if(command==='album_pause'){state.pause_requested=true;return null;}
  if(command==='album_resume'){Object.assign(state,{phase:'backing_up',pause_requested:false,can_cleanup:false});return null;}
  if(command==='album_cancel'){Object.assign(state,{phase:'cancelled',pause_requested:false,can_cleanup:false});return null;}
  if(command==='album_prepare')return {token:'c'.repeat(32),count:state.completed-state.cleaned,bytes:state.bytes,directory:state.directory};
  if(command==='album_cleanup')throw Error('Fixture must not confirm deletion');
  throw Error(`Unexpected ${command}`);
}}});
const {createPeerContext}=await import('../src/peer-context.mjs');
const context=createPeerContext();context.update([{device_id:device,device_name:'界面夹具',connected:false}]);
const {mountAlbumBackup}=await import('../src/album-backup');
mountAlbumBackup(document.querySelector('#album-backup')!,context,text=>{notices.push(text);});
