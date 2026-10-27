// These are original layouts inspired by the reference, not copies of its maps.
// Coordinates stay in the fixed simulation space and are owned by the arena.
export function createMaps(base) {
  const names=['森林高地','岩谷回廊','青绿山脊','暮色树林','云端遗迹','林间阶梯','苍山峡谷','晨光山谷','高地对峙','落日峰顶'];
  const themes=['forest','moss','forest','dusk','stone','moss','stone','dawn','forest','dusk'];
  const freezeMap=map=>Object.freeze({...map,
    platforms:Object.freeze(map.platforms.map(p=>Object.freeze({...p}))),
    spawns:Object.freeze(map.spawns.map(p=>Object.freeze({...p}))),
    pickups:Object.freeze(map.pickups.map(p=>Object.freeze({...p}))),
  });
  return Object.freeze(names.map((name,index)=>{
    if(index===0)return freezeMap({...base,name,theme:themes[index]});
    const platforms=base.platforms.map((p,i)=>{
      if(i===0)return {...p};
      const dx=(((index*53+i*73)%7)-3)*18;
      const dy=(((index*31+i*43)%5)-2)*14;
      return {...p,x:Math.max(0,Math.min(1600-p.w,p.x+dx)),y:p.y+dy};
    });
    const spawns=[{x:170,y:710},{x:1430,y:710},
      {x:platforms[4].x+platforms[4].w/2,y:platforms[4].y-50},
      {x:platforms[5].x+platforms[5].w/2,y:platforms[5].y-50}];
    const placements=[[1,'ammo'],[2,'ammo'],[7,'ammo'],[4,'weapon'],[5,'weapon'],[6,'weapon'],[3,'weapon']];
    const pickups=placements.map(([i,kind])=>({x:platforms[i].x+platforms[i].w/2,y:platforms[i].y-30,kind}));
    return freezeMap({name,theme:themes[index],platforms,spawns,pickups});
  }));
}
