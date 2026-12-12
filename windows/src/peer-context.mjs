/** @typedef {{device_id:string,device_name:string,pc_address?:string,connected:boolean,transport?:string|null,network_transport?:string|null}} Peer */
/** @typedef {{selected:string,devices:ReadonlyArray<Readonly<Peer>>}} PeerSnapshot */

/** Presentation selection only. Selecting a phone never enables a business feature. */
export function createPeerContext() {
  /** @type {ReadonlyArray<Readonly<Peer>>} */ let devices=[];
  let selected="",signature="";
  /** @type {Set<(state:PeerSnapshot)=>void>} */ const listeners=new Set();
  const snapshot=()=>({selected,devices});
  function publish(){const key=JSON.stringify(snapshot());if(key===signature)return;signature=key;for(const listener of listeners)listener(snapshot());}
  return {
    snapshot,
    /** @param {ReadonlyArray<Peer>} next */
    update(next){
      devices=Object.freeze(next.map(peer=>Object.freeze({...peer})));
      if(!devices.some(peer=>peer.device_id===selected))selected=devices.find(peer=>peer.connected)?.device_id??devices[0]?.device_id??"";
      publish();
    },
    /** @param {string} id */
    select(id){if(devices.some(peer=>peer.device_id===id)){selected=id;publish();}},
    /** @param {(state:PeerSnapshot)=>void} listener */
    subscribe(listener){listeners.add(listener);listener(snapshot());return()=>{listeners.delete(listener);};}
  };
}
