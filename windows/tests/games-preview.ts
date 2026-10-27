// Explicit UI fixture only; no device state or optional package is installed by this page.
import '../src/style.css';
import '../src/phone-shell.css';
import '../src/shell-send.css';
import '../src/system-settings.css';
import {mountGames} from '../src/games';
declare global{interface Window{gameState:any;gameCalls:string[];gameMode:string;gameResolve?:()=>void;gameDispose:()=>void;gameNotice:string;}}
window.gameState={installed:false,active:false,phase:'idle',detail:'未下载',version:null};window.gameCalls=[];window.gameMode='same';window.gameNotice='';
const call=async(command:string,args?:any)=>{
 if(command==='game_status')return {...window.gameState};
 const action=args.action;window.gameCalls.push(action);
 if(action==='update'){
  if(window.gameMode==='hold')await new Promise<void>(resolve=>{window.gameResolve=resolve;});
  if(window.gameMode==='fail')throw Error('网络不可用');
  window.gameState.detail=window.gameMode==='new'?'游戏已更新':'已是最新版本';if(window.gameMode==='new')window.gameState.version='1.3.0';
 }return {...window.gameState};
};
window.gameDispose=mountGames(document.querySelector('#games')!,s=>{window.gameNotice=s;},call as any,true).dispose;
