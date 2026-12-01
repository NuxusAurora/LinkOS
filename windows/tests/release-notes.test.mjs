import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync,readdirSync} from 'node:fs';
import {releaseNotes,releaseNoteText} from '../src/release-notes.mjs';

test('release announcements sort numerically and reject mismatched or empty documents',()=>{
  const notes=releaseNotes({
    '/0.2.9.md':'# LinkOS 0.2.9 · 首次发布\n\n旧版本',
    '/0.2.18.md':'\uFEFF# LinkOS 0.2.18\r\n\r\n## Windows\r\n- [更新](https://example.com/)\r\n<script>alert(1)</script>',
    '/0.2.19.md':'# LinkOS 0.2.18\n错误标题',
    '/0.2.20.md':'# LinkOS 0.2.20\n',
    '/README.md':'unversioned',
  });
  assert.deepEqual(notes.map(n=>n.version),['0.2.18','0.2.9']);
  assert.equal(notes[0].text,'Windows\n• 更新\n<script>alert(1)</script>');
});

test('every bundled version uses the canonical website announcement',()=>{
  const root=new URL('../../docs/releases/',import.meta.url);
  const documents=Object.fromEntries(readdirSync(root).filter(n=>n.endsWith('.md')).map(n=>[n,readFileSync(new URL(n,root),'utf8')]));
  const notes=releaseNotes(documents);
  assert.equal(notes.length,Object.keys(documents).length);
  assert.equal(notes[0].version,JSON.parse(readFileSync(new URL('../package.json',import.meta.url),'utf8')).version);
  assert.equal(notes[0].text,releaseNoteText(documents[notes[0].version+".md"]));
  assert(notes.find(n=>n.version==='0.2.13')?.text.includes('麦克风驱动'));
});
