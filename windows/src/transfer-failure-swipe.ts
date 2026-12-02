/** Presentation-only dismissal of the currently displayed failed transfer. */
export function bindFailureSwipe(
  island: HTMLElement,
  currentFailure: () => string | undefined,
  dismiss: (key: string) => void,
) {
  let drag: { pointer: number; key: string; x: number; y: number; horizontal: boolean } | undefined;
  let exit: Animation | undefined;
  let suppressClick = false;
  const reduced = () => matchMedia("(prefers-reduced-motion: reduce)").matches;

  function reset() {
    const pointer = drag?.pointer;
    drag = undefined;
    if (pointer !== undefined && island.hasPointerCapture(pointer)) island.releasePointerCapture(pointer);
    exit?.cancel();
    exit = undefined;
    island.style.removeProperty("transform");
  }
  function close(key: string, dx: number) {
    reset();
    if (reduced()) { dismiss(key); return; }
    const offscreen = Math.sign(dx) * (window.innerWidth + island.offsetWidth) / 2;
    exit = island.animate([
      { transform: `translateX(${dx}px)`, opacity: 1 },
      { transform: `translateX(${offscreen}px)`, opacity: 0 },
    ], { duration: 200, easing: "ease-in", fill: "forwards" });
    exit.onfinish = () => { if (key === currentFailure()) dismiss(key); reset(); };
  }
  function restore(dx: number) {
    reset();
    if (dx && !reduced()) {
      exit = island.animate([{ transform: `translateX(${dx}px)` }, { transform: "none" }],
        { duration: 210, easing: "cubic-bezier(.22,1,.36,1)" });
      exit.onfinish = () => { exit = undefined; };
    }
  }
  island.addEventListener("pointerdown", event => {
    const key = currentFailure();
    if (!key || !event.isPrimary || event.button !== 0 || exit) return;
    suppressClick = false;
    drag = { pointer: event.pointerId, key, x: event.clientX, y: event.clientY, horizontal: false };
  });
  island.addEventListener("pointermove", event => {
    if (!drag || drag.pointer !== event.pointerId) return;
    const dx = event.clientX - drag.x, dy = event.clientY - drag.y;
    if (!drag.horizontal) {
      if (Math.max(Math.abs(dx), Math.abs(dy)) < 6) return;
      if (Math.abs(dx) <= Math.abs(dy)) { reset(); return; }
      drag.horizontal = true;
      island.setPointerCapture(event.pointerId);
    }
    island.style.transform = `translateX(${dx}px)`;
  });
  island.addEventListener("pointerup", event => {
    if (!drag || drag.pointer !== event.pointerId) return;
    const dx = event.clientX - drag.x;
    const key = drag.key;
    if (!drag.horizontal) { reset(); return; }
    suppressClick = true;
    if (Math.abs(dx) >= Math.min(96, island.offsetWidth * .28)) close(key, dx);
    else restore(dx);
  });
  island.addEventListener("pointercancel", () => restore(drag?.horizontal ? new DOMMatrixReadOnly(getComputedStyle(island).transform).m41 : 0));
  island.addEventListener("lostpointercapture", () => { if (drag) reset(); });
  island.addEventListener("click", event => {
    if (suppressClick && event.detail) { event.preventDefault(); event.stopImmediatePropagation(); }
    suppressClick = false;
  }, true);
  island.addEventListener("keydown", event => {
    const key = currentFailure();
    if (key && event.key === "Escape") { event.preventDefault(); reset(); dismiss(key); }
  });
  return reset;
}
