'use strict';
// Keep both live page trees visible throughout a horizontal drag. The bottom bar stays fixed.
const reducedMotion = matchMedia('(prefers-reduced-motion: reduce)');
let swipe = null, sliding = false;
const originalGo = go;
function makePane(index) {
  const pane = document.createElement('div');
  pane.className = 'swipe-pane';
  pane.setAttribute('inert', '');
  pane.setAttribute('aria-hidden', 'true');
  pane.innerHTML = [home, proxy, config, settings][index]();
  pane.scrollTop = scroll[index];
  return pane;
}
function mountSlide(target) {
  const from = document.createElement('div');
  from.className = 'swipe-pane';
  while (main.firstChild) from.append(main.firstChild);
  from.scrollTop = main.scrollTop;
  const to = makePane(target), direction = target > page ? 1 : -1;
  main.classList.add('sliding');
  main.append(from, to);
  return {from, to, direction, target, width: main.clientWidth};
}
function paintSlide(state, delta) {
  state.from.style.transform = `translateX(${delta}px)`;
  state.to.style.transform = `translateX(${delta + state.direction * state.width}px)`;
}
function finishSlide(state, commit) {
  const savedScroll = state.from.scrollTop;
  // Restore the original nodes before rendering to retain listeners and scroll on cancellation.
  main.replaceChildren(...state.from.childNodes);
  main.classList.remove('sliding');
  main.scrollTop = savedScroll;
  sliding = false;
  if (commit) originalGo(state.target);
}
async function settleSlide(state, commit) {
  sliding = true;
  const delta = commit ? -state.direction * state.width : 0;
  const options = {duration: reducedMotion.matches ? 0 : 230, easing: 'cubic-bezier(.2,.75,.2,1)', fill: 'forwards'};
  const animations = [
    state.from.animate([{transform: state.from.style.transform}, {transform: `translateX(${delta}px)`}], options),
    state.to.animate([{transform: state.to.style.transform}, {transform: `translateX(${delta + state.direction * state.width}px)`}], options)
  ];
  await Promise.all(animations.map(animation => animation.finished.catch(() => {})));
  animations.forEach(animation => animation.cancel());
  finishSlide(state, commit);
}
go = function(index) {
  if (index === page || sliding || swipe || logView || dialog.open || reducedMotion.matches) {
    if (!sliding && !swipe) originalGo(index);
    return;
  }
  const state = mountSlide(index);
  paintSlide(state, 0);
  settleSlide(state, true);
};
main.addEventListener('pointerdown', event => {
  if (sliding || swipe || logView || dialog.open || !event.isPrimary || event.button !== 0 ||
      event.target.closest('input,select,textarea,.strip,.chart,.nodes')) return;
  swipe = {id: event.pointerId, x: event.clientX, y: event.clientY, time: performance.now(), delta: 0};
});
main.addEventListener('pointermove', event => {
  if (!swipe || swipe.id !== event.pointerId) return;
  const dx = event.clientX - swipe.x, dy = event.clientY - swipe.y;
  if (!swipe.state) {
    if (Math.abs(dy) > 10 && Math.abs(dy) > Math.abs(dx)) { swipe = null; return; }
    if (Math.abs(dx) < 12 || Math.abs(dx) < Math.abs(dy) * 1.3) return;
    const target = page + (dx < 0 ? 1 : -1);
    if (target < 0 || target >= pages.length) { swipe = null; return; }
    scroll[page] = main.scrollTop;
    swipe.state = mountSlide(target);
    main.setPointerCapture(event.pointerId);
  }
  event.preventDefault();
  const state = swipe.state;
  swipe.delta = state.direction > 0 ? Math.max(-state.width, Math.min(0, dx)) : Math.min(state.width, Math.max(0, dx));
  paintSlide(state, swipe.delta);
}, {passive: false});
for (const type of ['pointerup', 'pointercancel', 'lostpointercapture']) main.addEventListener(type, event => {
  if (!swipe || swipe.id !== event.pointerId) return;
  const current = swipe;
  swipe = null;
  if (!current.state) return;
  const elapsed = performance.now() - current.time;
  const commit = type === 'pointerup' && (Math.abs(current.delta) > current.state.width * .28 ||
      Math.abs(current.delta) > 45 && Math.abs(current.delta) / elapsed > .5);
  settleSlide(current.state, commit);
});
// Swiping over a button must never activate it on release.
main.addEventListener('click', event => {
  if (sliding) { event.preventDefault(); event.stopImmediatePropagation(); }
}, true);
window.addEventListener('message', event => {
  if (event.source !== parent || !event.data || event.data.type !== 'clashmod-demo') return;
  const command = event.data.command;
  if (!['sceneSet:0', 'sceneSet:1', 'sceneSet:2', 'theme', 'page:0', 'page:1', 'page:2', 'page:3'].includes(command)) return;
  if (sliding || swipe) return;
  if (logView) action('logBack');
  if (dialog.open) { action('close'); if (dialog.open) return; }
  action(command);
});
