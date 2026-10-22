import test from "node:test";
import assert from "node:assert/strict";
import {appearanceKey,loadAppearance,normalizeAppearance} from "../src/floating-appearance.mjs";
test("appearance survives saved preferences and safely handles corrupt or unavailable storage",()=>{
  const wanted={ballSize:80,panelWidth:500,panelHeight:720,fontSize:20,spacing:60};
  assert.deepEqual(loadAppearance({getItem:key=>{assert.equal(key,appearanceKey);return JSON.stringify(wanted);}}),wanted);
  const defaults=normalizeAppearance(null);
  for(const value of ["broken",'[]','{"fontSize":"999"}'])assert.deepEqual(loadAppearance({getItem:()=>value}),defaults);
  assert.deepEqual(loadAppearance({getItem(){throw Error("denied");}}),defaults);
});
test("unsafe dimensions are clamped and nonfinite settings use defaults",()=>{
  assert.deepEqual(normalizeAppearance({ballSize:-1,panelWidth:900,panelHeight:NaN,fontSize:Infinity,spacing:1,extra:"ignored"}),
    {ballSize:48,panelWidth:640,panelHeight:600,fontSize:14,spacing:50});
});
