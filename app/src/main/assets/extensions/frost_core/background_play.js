// Prevents video/audio sites from pausing playback when the browser runs in background
Object.defineProperty(document, "hidden", { value: false, writable: false });
Object.defineProperty(document, "visibilityState", { value: "visible", writable: false });

window.addEventListener("visibilitychange", (event) => {
  event.stopImmediatePropagation();
}, true);
