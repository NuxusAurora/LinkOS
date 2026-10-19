/** Transient viewer controls only. Media state remains owned by each viewer. */
export function createViewerChrome(root: HTMLElement) {
  let timer: ReturnType<typeof setTimeout> | undefined;
  let disposed = false;
  const hide = () => { delete root.dataset.controls; };
  const reveal = () => {
    if (disposed) return;
    root.dataset.controls = "visible";
    clearTimeout(timer);
    timer = setTimeout(hide, 1800);
  };
  root.addEventListener("pointermove", reveal);
  root.addEventListener("pointerdown", reveal);
  root.addEventListener("focusin", reveal);
  root.addEventListener("pointerleave", hide);
  reveal();
  return () => {
    disposed = true;
    clearTimeout(timer);
    root.removeEventListener("pointermove", reveal);
    root.removeEventListener("pointerdown", reveal);
    root.removeEventListener("focusin", reveal);
    root.removeEventListener("pointerleave", hide);
  };
}
