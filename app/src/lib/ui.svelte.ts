// Which interface Velmora draws: Reimagined (app/src/reimagined), the
// default, or Material 3 (the @m3e/web components). Settings → Appearance
// switches it.
//
// The choice sits on <html data-ui>, set before the first frame, so the
// Reimagined tokens (reimagined/tokens.css) apply from the start.

export type UiKind = "material" | "reimagined";

const KEY = "velmora.ui";

function read(): UiKind {
  try {
    return localStorage.getItem(KEY) === "material" ? "material" : "reimagined";
  } catch {
    return "reimagined";
  }
}

function apply(kind: UiKind) {
  if (typeof document !== "undefined") document.documentElement.dataset.ui = kind;
}

class Ui {
  kind = $state<UiKind>(read());

  get reimagined() {
    return this.kind === "reimagined";
  }

  /**
   * Switch interfaces. With a point (the click), the new one opens as a
   * circle growing from it, when the browser and the Motion setting allow.
   */
  set(kind: UiKind, from?: { x: number; y: number }) {
    if (kind === this.kind) return;
    try {
      localStorage.setItem(KEY, kind);
    } catch {
      // Not remembered.
    }
    const swap = () => {
      this.kind = kind;
      apply(kind);
    };
    const root = document.documentElement;
    const still = root.dataset.motion !== "full";
    if (!from || still || !("startViewTransition" in document)) return swap();

    const r = Math.hypot(Math.max(from.x, innerWidth - from.x), Math.max(from.y, innerHeight - from.y));
    root.dataset.vt = "ui";
    const vt = document.startViewTransition(swap);
    vt.ready
      .then(() => {
        root.animate(
          { clipPath: [`circle(0px at ${from.x}px ${from.y}px)`, `circle(${r}px at ${from.x}px ${from.y}px)`] },
          { duration: 760, easing: "cubic-bezier(0.65, 0, 0.2, 1)", pseudoElement: "::view-transition-new(root)" },
        );
      })
      .catch(() => {});
    vt.finished.finally(() => {
      if (root.dataset.vt === "ui") delete root.dataset.vt;
    });
  }
}

export const ui = new Ui();
apply(ui.kind);
