'use strict';
function plainDocument(text) {
  // Preserve the full text verbatim under 原文, reflow hard wraps for reading.
  return text.replace(/^={6,}$/gm, '\n\n======\n\n')
      .trim()
      .split(/\n\s*\n/)
      .map(block => {
        const t = block.trim();
        if (t.startsWith('* ')) {
          const items =
              t.split(/\n\s*\* /)
                  .map(item => `<li>${esc(item.replace(/^\* /, '').replace(/\n\s+/g, ' '))}</li>`);
          return `<ul>${items.join('')}</ul>`;
        }
        if (/^(\d+\. |GNU GENERAL PUBLIC LICENSE|Preamble$|TERMS AND CONDITIONS|END OF TERMS|How to Apply|Apache License|Third-party software licenses)/
                .test(t) &&
            t.length < 180)
          return `<h2>${esc(t)}</h2>`;
        if (/^=+$/.test(t)) return '<hr>';
        const lines = t.split('\n');
        return '<p>' +
            lines
                .map((line, i) => {
                  const part = esc(line.trim());
                  if (/^={5,}$/.test(part)) return '';
                  if (/^(https?:|\* |Copyright | - )/.test(part)) return (i ? '<br>' : '') + part;
                  return (i ? ' ' : '') + part;
                })
                .join('') +
            '</p>';
      })
      .join('');
}
function showDocument(i, from = '', raw = false) {
  const source = Object.values(cmod.docs)[i];
  const mode = `${raw ? 'doc' : 'docRaw'}:${i}:${from}`;
  sheet(
      headings[i],
      raw ? `<pre class="document">${esc(source)}</pre>` :
            `<article class="reading">${cmod.rendered[i] || plainDocument(source)}</article>`,
      'legal:' + from);
  dialog.classList.add('reader');
  $('#sheet-title')
      .insertAdjacentHTML(
          'afterend', `<button class="accent sm" data-do="${mode}">${raw ? '排版' : '原文'}</button>`);
  dialog.scrollTop = 0;
}
document.querySelector('dialog').addEventListener('click', e => {
  const ref = e.target.closest('.citation');
  if (!ref) return;
  const previous = dialog.querySelector('.address');
  const same = previous?.previousElementSibling === ref;
  previous?.remove();
  if (!same) {
    const el = document.createElement('span');
    el.className = 'address';
    el.textContent = ref.dataset.address;
    ref.after(el)
  }
});
