/** @typedef {{version:string,text:string}} ReleaseNote */
/** @param {string} source */
export function releaseNoteText(source) {
  return source.replace(/^\uFEFF/, '').trim().replace(/^# LinkOS [^\n]+\n?/, '').trim()
    .replace(/\[([^\]]+)\]\([^\s)]+\)/g, '$1')
    .replace(/^#{1,6}\s+/gm, '').replace(/^- /gm, '• ');
}
/** Read-only release documents. Never interpret announcement text as HTML.
 * @param {Record<string,unknown>} documents
 * @returns {ReleaseNote[]}
 */
export function releaseNotes(documents) {
  return Object.entries(documents).flatMap(([path, source]) => {
    const version = /(?:^|\/)(\d+\.\d+\.\d+)\.md$/.exec(path)?.[1];
    if (!version || typeof source !== 'string') return [];
    const lines = source.replace(/^\uFEFF/, '').trim().split(/\r?\n/);
    const title = lines.shift()?.trim();
    if (title !== `# LinkOS ${version}` && !title?.startsWith(`# LinkOS ${version} · `)) return [];
    const text = releaseNoteText(lines.join('\n'));
    return text ? [{version, text}] : [];
  }).sort((a, b) => {
    const av = a.version.split('.').map(Number), bv = b.version.split('.').map(Number);
    return bv[0] - av[0] || bv[1] - av[1] || bv[2] - av[2];
  });
}

/** @param {HTMLElement} host @param {ReleaseNote[]} notes */
export function mountReleaseNotes(host, notes) {
  host.replaceChildren();
  const section = document.createElement('section');
  section.className = 'release-notes';
  section.setAttribute('aria-label', '更新公告');
  const heading = document.createElement('h3');
  heading.textContent = '更新公告';
  section.append(heading);
  if (!notes.length) {
    const empty = document.createElement('p');
    empty.textContent = '暂无更新公告';
    section.append(empty);
  }
  notes.forEach((note, index) => {
    const item = document.createElement('details');
    item.open = index === 0;
    const title = document.createElement('summary');
    title.textContent = `LinkOS ${note.version}`;
    const body = document.createElement('p');
    body.className = 'release-notes-body';
    body.textContent = note.text;
    item.append(title, body);
    section.append(item);
  });
  host.append(section);
}
