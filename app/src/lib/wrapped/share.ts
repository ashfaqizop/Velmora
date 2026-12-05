// Share images: any story card, drawn at full size as a PNG.
//
// The background is the card's own engine, run off screen at the export size
// for a moment and then read; the rest is drawn with the 2D canvas in the
// preset's type and colours, so the image matches the story without copying
// the page. Pictures load with CORS (TMDB and Google's image hosts allow it);
// one that won't is left out rather than spoiling the export.

import { invoke } from "@tauri-apps/api/core";
import { save } from "@tauri-apps/plugin-dialog";
import { asciiSettings, mountAscii } from "../../reimagined/kit/gl/ascii";
import { heatwaveSettings, mountHeatwave } from "../../reimagined/kit/gl/heatwave";
import { mountSilk, silkSettings } from "../../reimagined/kit/gl/silk";
import type { Engine } from "../../reimagined/kit/gl/common";
import { animalOf } from "../avatars";
import { bgProps, type Preset } from "./presets";
import type { Art, Card, Row } from "./story";

export type Size = "portrait" | "landscape" | "square";
export const SIZES: Record<Size, { w: number; h: number; name: string; hint: string }> = {
  portrait: { w: 1080, h: 1920, name: "Portrait", hint: "1080 × 1920 · stories" },
  landscape: { w: 1920, h: 1080, name: "Landscape", hint: "1920 × 1080 · desktop, posts" },
  square: { w: 1080, h: 1080, name: "Square", hint: "1080 × 1080 · feeds" },
};

export interface Me {
  avatar: string;
  name: string;
  username?: string;
}

export interface ShareInput {
  card: Card;
  index: number;
  preset: Preset;
  size: Size;
  me: Me;
  /** "Wrapped" or "That's a Wrap". */
  brand: string;
  /** The Wrapped's range, e.g. "November 2026". */
  label: string;
}

// ── Background ─────────────────────────────────────────────────────────────

const frames = (n: number) =>
  new Promise<void>((done) => {
    let left = n;
    const step = () => (--left <= 0 ? done() : requestAnimationFrame(step));
    requestAnimationFrame(step);
  });

async function background(preset: Preset, index: number, w: number, h: number): Promise<HTMLCanvasElement | null> {
  const host = document.createElement("div");
  // On screen (so the engine runs) but invisible and behind everything.
  Object.assign(host.style, { position: "fixed", left: "0", top: "0", width: `${w}px`, height: `${h}px`, opacity: "0", pointerEvents: "none", zIndex: "-1" });
  const canvas = document.createElement("canvas");
  Object.assign(canvas.style, { position: "absolute", inset: "0", width: "100%", height: "100%" });
  host.append(canvas);
  document.body.append(host);
  const raw = { ...bgProps(preset, index), intro: false, dpr: 1, mouseInteraction: false };
  let engine: Engine | null = null;
  try {
    // eslint-disable-next-line @typescript-eslint/no-explicit-any
    const p = raw as any;
    if (preset.bg === "heatwave") {
      const s = heatwaveSettings(p);
      engine = mountHeatwave(host, canvas, () => s);
    } else if (preset.bg === "silk") {
      const s = silkSettings(p);
      engine = mountSilk(host, canvas, () => s);
    } else {
      const s = asciiSettings(p);
      engine = mountAscii(host, canvas, () => s);
    }
    if (!engine) return null;
    engine.wake();
    // Let it run a little (shaders compile, the pattern moves off its first frame).
    await frames(30);
    const out = document.createElement("canvas");
    out.width = w;
    out.height = h;
    const ctx = out.getContext("2d");
    if (!ctx) return null;
    ctx.fillStyle = "#050409";
    ctx.fillRect(0, 0, w, h);
    // Read in the same task as the draw: the WebGL buffer isn't kept after.
    engine.draw();
    ctx.drawImage(canvas, 0, 0, w, h);
    return out;
  } catch (e) {
    console.warn("wrapped: background for export", e);
    return null;
  } finally {
    engine?.destroy();
    host.remove();
  }
}

// ── Pictures ───────────────────────────────────────────────────────────────

function load(url: string | null | undefined): Promise<HTMLImageElement | null> {
  if (!url) return Promise.resolve(null);
  return new Promise((done) => {
    const img = new Image();
    img.crossOrigin = "anonymous";
    img.referrerPolicy = "no-referrer";
    const t = setTimeout(() => done(null), 8000);
    img.onload = () => (clearTimeout(t), done(img));
    img.onerror = () => (clearTimeout(t), done(null));
    img.src = url;
  });
}

const avatarUrl = (v: string) => animalOf(v)?.src ?? v;

// ── Drawing helpers ────────────────────────────────────────────────────────

type Ctx = CanvasRenderingContext2D;
type Kind = "display" | "body" | "mono";

class Pen {
  constructor(
    readonly ctx: Ctx,
    readonly p: Preset,
  ) {}

  font(px: number, kind: Kind, weight?: number) {
    const f = this.p.font;
    const family = kind === "display" ? f.display : kind === "mono" ? f.mono : f.body;
    const w = weight ?? (kind === "display" ? f.weight : kind === "mono" ? 500 : 450);
    const italic = kind === "display" && f.italic ? "italic " : "";
    this.ctx.font = `${italic}${w} ${px}px ${family}`;
    this.ctx.letterSpacing = kind === "display" ? `${f.tracking * px}px` : kind === "mono" ? `${px * 0.12}px` : "0px";
  }

  text(t: string, kind: Kind) {
    return kind === "display" && this.p.font.upper ? t.toUpperCase() : kind === "mono" ? t.toUpperCase() : t;
  }

  /** Lines of `t` that fit `w` at the current font, at most `max` (the last one ellipsised). */
  wrap(t: string, w: number, max: number): string[] {
    const words = t.split(/\s+/).filter(Boolean);
    const lines: string[] = [];
    let cur = "";
    for (const word of words) {
      const next = cur ? `${cur} ${word}` : word;
      if (this.ctx.measureText(next).width <= w || !cur) cur = next;
      else {
        lines.push(cur);
        cur = word;
      }
    }
    if (cur) lines.push(cur);
    if (max >= 99) return lines;
    if (lines.length > max) {
      const kept = lines.slice(0, max);
      kept[max - 1] = this.clip(`${kept[max - 1]} ${lines.slice(max).join(" ")}`, w);
      return kept;
    }
    return lines.map((l) => this.clip(l, w));
  }

  clip(t: string, w: number): string {
    if (this.ctx.measureText(t).width <= w) return t;
    let s = t;
    while (s.length > 1 && this.ctx.measureText(`${s}…`).width > w) s = s.slice(0, -1);
    return `${s.trimEnd()}…`;
  }

  /** The biggest size from `max` down to `min` at which `t` fits `w` in `lines` lines. */
  fit(t: string, kind: Kind, w: number, max: number, min: number, lines: number): number {
    for (let px = max; px > min; px -= 2) {
      this.font(px, kind);
      const ls = this.wrap(t, w, 99);
      // A single long word can be wider than the line on its own.
      if (ls.length <= lines && ls.every((l) => !l.endsWith("…") && this.ctx.measureText(l).width <= w)) return px;
    }
    return min;
  }
}

function rounded(ctx: Ctx, x: number, y: number, w: number, h: number, r: number) {
  ctx.beginPath();
  ctx.roundRect(x, y, w, h, Math.min(r, w / 2, h / 2));
}

function cover(ctx: Ctx, img: HTMLImageElement, x: number, y: number, w: number, h: number, r: number) {
  ctx.save();
  rounded(ctx, x, y, w, h, r);
  ctx.clip();
  const s = Math.max(w / img.naturalWidth, h / img.naturalHeight);
  const iw = img.naturalWidth * s;
  const ih = img.naturalHeight * s;
  ctx.drawImage(img, x + (w - iw) / 2, y + (h - ih) / 2, iw, ih);
  ctx.restore();
}

function artBox(ctx: Ctx, p: Preset, img: HTMLImageElement | null, shape: Art["shape"], x: number, y: number, w: number, h: number) {
  const r = p.style === "terminal" ? 4 : shape === "round" ? w / 2 : Math.min(w, h) * 0.12;
  if (img) cover(ctx, img, x, y, w, h, r);
  else {
    ctx.save();
    rounded(ctx, x, y, w, h, r);
    const g = ctx.createLinearGradient(x, y, x + w, y + h);
    g.addColorStop(0, p.accent);
    g.addColorStop(1, p.panel);
    ctx.fillStyle = g;
    ctx.globalAlpha = 0.55;
    ctx.fill();
    ctx.restore();
  }
  ctx.save();
  rounded(ctx, x, y, w, h, r);
  ctx.strokeStyle = "rgb(255 255 255 / 16%)";
  ctx.lineWidth = 2;
  ctx.stroke();
  ctx.restore();
}

/** Art size for a shape that fits in `w` × `h`. */
function shapeSize(shape: Art["shape"], w: number, h: number): [number, number] {
  const ratio = shape === "poster" ? 2 / 3 : shape === "wide" ? 16 / 9 : 1;
  return w / h > ratio ? [h * ratio, h] : [w, w / ratio];
}

// ── Layout ─────────────────────────────────────────────────────────────────

interface Block {
  h: number;
  draw: (y: number) => void;
}

export async function renderShare(input: ShareInput): Promise<Blob> {
  const { card, preset: p, size, me } = input;
  const { w: W, h: H } = SIZES[size];
  const land = size === "landscape";
  const unit = Math.min(W, H) / 1080;
  const M = Math.round(84 * unit);

  const f = p.font;
  await Promise.all(
    [`${f.italic ? "italic " : ""}${f.weight} 80px ${f.display}`, `450 40px ${f.body}`, `650 40px ${f.body}`, `500 30px ${f.mono}`].map((s) => document.fonts.load(s).catch(() => [])),
  );

  const urls = [card.hero?.url, ...(card.rows ?? []).map((r) => r.art?.url)];
  const [bg, avatar, ...pics] = await Promise.all([background(p, input.index, W, H), load(avatarUrl(me.avatar)), ...urls.map(load)]);
  const heroImg = pics[0] ?? null;
  const rowImgs = pics.slice(1);

  const canvas = document.createElement("canvas");
  canvas.width = W;
  canvas.height = H;
  const ctx = canvas.getContext("2d");
  if (!ctx) throw new Error("No canvas");
  const pen = new Pen(ctx, p);
  ctx.textBaseline = "alphabetic";

  // Background and scrim.
  ctx.fillStyle = "#050409";
  ctx.fillRect(0, 0, W, H);
  if (bg) ctx.drawImage(bg, 0, 0);
  const s = p.scrim;
  const vg = ctx.createRadialGradient(W / 2, H * 0.45, Math.min(W, H) * 0.25, W / 2, H * 0.45, Math.max(W, H) * 0.75);
  vg.addColorStop(0, "rgb(4 3 8 / 0)");
  vg.addColorStop(1, `rgb(4 3 8 / ${Math.min(0.85, s * 1.3)})`);
  ctx.fillStyle = vg;
  ctx.fillRect(0, 0, W, H);
  const lg = ctx.createLinearGradient(0, 0, 0, H);
  lg.addColorStop(0, `rgb(4 3 8 / ${s * 0.9})`);
  lg.addColorStop(0.2, "rgb(4 3 8 / 0)");
  lg.addColorStop(0.72, "rgb(4 3 8 / 0)");
  lg.addColorStop(1, `rgb(4 3 8 / ${Math.min(0.9, s * 1.2)})`);
  ctx.fillStyle = lg;
  ctx.fillRect(0, 0, W, H);

  // Hero cards put their words low, over the brightest part: a soft dark band behind them.
  if (card.layout === "hero" && !land) {
    // The art is drawn over it, so it can start high.
    const vy = H * 0.3;
    const veil = ctx.createLinearGradient(0, vy, 0, H);
    veil.addColorStop(0, "rgb(4 3 8 / 0)");
    veil.addColorStop(0.28, `rgb(4 3 8 / ${0.5 + s * 0.5})`);
    veil.addColorStop(1, `rgb(4 3 8 / ${0.45 + s * 0.4})`);
    ctx.fillStyle = veil;
    ctx.fillRect(0, vy, W, H - vy);
  }

  const center = p.style === "editorial";
  const terminal = p.style === "terminal";

  // Header: brand left, range right.
  pen.font(Math.round(26 * unit), "mono");
  ctx.fillStyle = p.accent;
  ctx.textAlign = "left";
  ctx.fillText(pen.text(`Velmora · ${input.brand}`, "mono"), M, M + 22 * unit);
  ctx.fillStyle = p.sub;
  ctx.textAlign = "right";
  ctx.fillText(pen.text(input.label, "mono"), W - M, M + 22 * unit);

  // Footer: you, and where it came from.
  const fy = H - M;
  const av = Math.round(76 * unit);
  if (avatar) cover(ctx, avatar, M, fy - av, av, av, av / 2);
  ctx.textAlign = "left";
  pen.font(Math.round(30 * unit), "body", 650);
  ctx.fillStyle = p.ink;
  ctx.fillText(pen.clip(me.name, W * 0.45), M + av + 20 * unit, fy - av / 2 + (me.username ? -2 : 10) * unit);
  if (me.username) {
    pen.font(Math.round(22 * unit), "mono");
    ctx.fillStyle = p.sub;
    ctx.fillText(`@${me.username}`, M + av + 20 * unit, fy - av / 2 + 32 * unit);
  }
  pen.font(Math.round(22 * unit), "mono");
  ctx.fillStyle = p.sub;
  ctx.textAlign = "right";
  ctx.fillText("MADE WITH VELMORA", W - M, fy - av / 2 + 8 * unit);

  if (terminal) {
    ctx.strokeStyle = p.accent;
    ctx.lineWidth = 3;
    ctx.globalAlpha = 0.8;
    const k = 40 * unit;
    const i = M * 0.55;
    for (const [x, y, dx, dy] of [
      [i, i, 1, 1],
      [W - i, i, -1, 1],
      [i, H - i, 1, -1],
      [W - i, H - i, -1, -1],
    ]) {
      ctx.beginPath();
      ctx.moveTo(x, y + dy * k);
      ctx.lineTo(x, y);
      ctx.lineTo(x + dx * k, y);
      ctx.stroke();
    }
    ctx.globalAlpha = 1;
  }

  // Body area.
  const top = M + 90 * unit;
  const bottom = fy - av - 60 * unit;

  const kickerBlock = (t: string, x: number, w: number): Block => {
    const px = Math.round(26 * unit);
    return {
      h: px * 1.3,
      draw: (y) => {
        pen.font(px, "mono");
        ctx.fillStyle = p.accent;
        ctx.textAlign = center ? "center" : "left";
        ctx.shadowColor = "rgb(0 0 0 / 60%)";
        ctx.shadowBlur = 18 * unit;
        ctx.fillText(pen.clip(pen.text(terminal ? `> ${t}` : t, "mono"), w), center ? x + w / 2 : x, y + px);
        ctx.shadowBlur = 0;
      },
    };
  };
  const displayBlock = (t: string, x: number, w: number, max: number, min: number, lines: number, color = p.ink): Block => {
    const px = pen.fit(pen.text(t, "display"), "display", w, max, min, lines);
    pen.font(px, "display");
    const ls = pen.wrap(pen.text(t, "display"), w, lines);
    const lh = px * (f.display.includes("Instrument") ? 0.98 : 0.95);
    return {
      h: lh * ls.length + px * 0.12,
      draw: (y) => {
        pen.font(px, "display");
        ctx.fillStyle = color;
        ctx.textAlign = center ? "center" : "left";
        ctx.shadowColor = "rgb(0 0 0 / 55%)";
        ctx.shadowBlur = 48 * unit;
        ls.forEach((l, i) => ctx.fillText(l, center ? x + w / 2 : x, y + lh * (i + 1) - px * 0.12));
        ctx.shadowBlur = 0;
      },
    };
  };
  const bodyBlock = (t: string, x: number, w: number, px: number, lines: number, color = p.sub): Block => {
    pen.font(px, "body");
    const ls = pen.wrap(t, w, lines);
    return {
      h: px * 1.45 * ls.length,
      draw: (y) => {
        pen.font(px, "body");
        ctx.fillStyle = color;
        ctx.textAlign = center ? "center" : "left";
        ctx.shadowColor = "rgb(0 0 0 / 65%)";
        ctx.shadowBlur = 22 * unit;
        ls.forEach((l, i) => ctx.fillText(l, center ? x + w / 2 : x, y + px * 1.45 * (i + 1) - px * 0.4));
        ctx.shadowBlur = 0;
      },
    };
  };
  const bigBlock = (value: number, u: string, x: number, w: number, max: number): Block => {
    const v = value.toLocaleString();
    const px = pen.fit(v, "display", w * 0.95, max, 80 * unit, 1);
    const upx = Math.round(Math.max(26, px * 0.14));
    return {
      h: px * 0.86 + upx * 1.9,
      draw: (y) => {
        pen.font(px, "display");
        ctx.textAlign = center ? "center" : "left";
        const g = ctx.createLinearGradient(0, y, 0, y + px * 0.86);
        g.addColorStop(0.3, p.ink);
        g.addColorStop(1, p.accent);
        ctx.fillStyle = g;
        ctx.fillText(v, center ? x + w / 2 : x, y + px * 0.8);
        pen.font(upx, "mono");
        ctx.fillStyle = p.sub;
        ctx.fillText(pen.text(u, "mono"), center ? x + w / 2 : x, y + px * 0.86 + upx * 1.4);
      },
    };
  };
  const artBlock = (a: Art, img: HTMLImageElement | null, x: number, w: number, maxW: number, maxH: number): Block => {
    const [aw, ah] = shapeSize(a.shape, maxW, maxH);
    return {
      h: ah,
      draw: (y) => {
        const ax = center || land ? x + (w - aw) / 2 : x;
        ctx.save();
        ctx.shadowColor = p.accent;
        ctx.shadowBlur = 120 * unit;
        rounded(ctx, ax, y, aw, ah, a.shape === "round" ? aw / 2 : 24 * unit);
        ctx.fillStyle = "rgb(0 0 0 / 50%)";
        ctx.fill();
        ctx.restore();
        artBox(ctx, p, img, a.shape, ax, y, aw, ah);
      },
    };
  };
  const rowsBlock = (rows: Row[], imgs: (HTMLImageElement | null)[], x: number, w: number, rowH: number): Block => {
    const gap = rowH * 0.18;
    return {
      h: rows.length * rowH + (rows.length - 1) * gap,
      draw: (y) => {
        rows.forEach((r, i) => {
          const ry = y + i * (rowH + gap);
          ctx.save();
          if (terminal) {
            ctx.strokeStyle = p.accent;
            ctx.globalAlpha = 0.45;
            ctx.setLineDash([8 * unit, 8 * unit]);
            ctx.beginPath();
            ctx.moveTo(x, ry + rowH);
            ctx.lineTo(x + w, ry + rowH);
            ctx.stroke();
          } else {
            rounded(ctx, x, ry, w, rowH, rowH * 0.28);
            ctx.fillStyle = p.panel;
            ctx.fill();
            ctx.strokeStyle = "rgb(255 255 255 / 10%)";
            ctx.lineWidth = 2;
            ctx.stroke();
          }
          ctx.restore();
          const pad = rowH * 0.16;
          let cx = x + pad;
          // Rank.
          const rpx = Math.round(rowH * 0.46);
          pen.font(rpx, "display");
          ctx.textAlign = "center";
          ctx.fillStyle = i === 0 ? p.accent : p.ink;
          ctx.fillText(terminal ? String(i + 1).padStart(2, "0") : String(i + 1), cx + rowH * 0.32, ry + rowH / 2 + rpx * 0.35);
          cx += rowH * 0.7;
          if (r.art) {
            const box = rowH - pad * 2;
            const [aw, ah] = shapeSize(r.art.shape, box * (r.art.shape === "wide" ? 1.8 : 1), box);
            artBox(ctx, p, imgs[i] ?? null, r.art.shape, cx, ry + (rowH - ah) / 2, aw, ah);
            cx += aw + pad;
          }
          // Value on the right.
          let right = x + w - pad;
          if (r.value) {
            pen.font(Math.round(rowH * 0.22), "mono");
            ctx.textAlign = "right";
            ctx.fillStyle = p.sub;
            ctx.fillText(pen.text(r.value, "mono"), right, ry + rowH / 2 + rowH * 0.08);
            right -= ctx.measureText(pen.text(r.value, "mono")).width + pad;
          }
          const tw = right - cx;
          ctx.textAlign = "left";
          pen.font(Math.round(rowH * 0.3), "body", 650);
          ctx.fillStyle = p.ink;
          ctx.fillText(pen.clip(r.name, tw), cx, ry + rowH / 2 + (r.sub ? -rowH * 0.02 : rowH * 0.1));
          if (r.sub) {
            pen.font(Math.round(rowH * 0.22), "body");
            ctx.fillStyle = p.sub;
            ctx.fillText(pen.clip(r.sub, tw), cx, ry + rowH / 2 + rowH * 0.28);
          }
        });
      },
    };
  };
  const chipsBlock = (chips: NonNullable<Card["chips"]>, x: number, w: number): Block => {
    const px = Math.round(24 * unit);
    const ch = px * 2.3;
    pen.font(px, "body");
    const items = chips.map((c) => {
      pen.font(px, "body", 650);
      const vw = ctx.measureText(c.value).width;
      pen.font(px, "body");
      const lw = ctx.measureText(c.label).width;
      return { c, vw, lw, cw: vw + lw + px * 1.9 };
    });
    // Lay out in lines.
    const lines: (typeof items)[] = [[]];
    let lineW = 0;
    for (const it of items) {
      if (lineW + it.cw > w && lines[lines.length - 1].length) {
        lines.push([]);
        lineW = 0;
      }
      lines[lines.length - 1].push(it);
      lineW += it.cw + px * 0.6;
    }
    return {
      h: lines.length * ch + (lines.length - 1) * px * 0.6,
      draw: (y) => {
        lines.forEach((line, li) => {
          const total = line.reduce((n, it) => n + it.cw, 0) + (line.length - 1) * px * 0.6;
          let cx = center ? x + (w - total) / 2 : x;
          const cy = y + li * (ch + px * 0.6);
          for (const it of line) {
            ctx.save();
            rounded(ctx, cx, cy, it.cw, ch, terminal ? 4 : ch / 2);
            ctx.fillStyle = p.panel;
            ctx.fill();
            ctx.strokeStyle = "rgb(255 255 255 / 12%)";
            ctx.lineWidth = 2;
            ctx.stroke();
            ctx.restore();
            ctx.textAlign = "left";
            pen.font(px, "body", 650);
            ctx.fillStyle = p.ink;
            ctx.fillText(it.c.value, cx + px * 0.95, cy + ch / 2 + px * 0.36);
            pen.font(px, "body");
            ctx.fillStyle = p.sub;
            ctx.fillText(it.c.label, cx + px * 1.3 + it.vw, cy + ch / 2 + px * 0.36);
            cx += it.cw + px * 0.6;
          }
        });
      },
    };
  };
  const barsBlock = (bars: NonNullable<Card["bars"]>, x: number, w: number, h: number): Block => ({
    h: h + 40 * unit,
    draw: (y) => {
      const n = bars.values.length;
      const gap = w * 0.008;
      const bw = (w - gap * (n - 1)) / n;
      bars.values.forEach((v, i) => {
        const bh = Math.max(h * 0.03, v * h);
        const bx = x + i * (bw + gap);
        const peak = i === bars.peak;
        ctx.save();
        const g = ctx.createLinearGradient(0, y + h - bh, 0, y + h);
        g.addColorStop(0, peak ? p.accent : p.ink);
        g.addColorStop(1, "rgb(255 255 255 / 8%)");
        ctx.fillStyle = g;
        ctx.globalAlpha = peak ? 1 : 0.75;
        if (peak) {
          ctx.shadowColor = p.accent;
          ctx.shadowBlur = 40 * unit;
        }
        rounded(ctx, bx, y + h - bh, bw, bh, terminal ? 0 : Math.min(10 * unit, bw / 2));
        ctx.fill();
        ctx.restore();
        if (bars.labels[i]) {
          pen.font(Math.round(18 * unit), "mono");
          ctx.textAlign = "center";
          ctx.fillStyle = p.sub;
          ctx.fillText(bars.labels[i].toUpperCase(), bx + bw / 2, y + h + 30 * unit);
        }
      });
    },
  });

  /** Stack blocks centred in [y0, y1]. What doesn't fit is left off from the end, never drawn over the footer. */
  const stack = (blocks: (Block | null)[], y0: number, y1: number, gap: number) => {
    const list = blocks.filter((b): b is Block => !!b);
    const height = () => list.reduce((n, b) => n + b.h, 0) + gap * (list.length - 1);
    while (list.length > 1 && height() > y1 - y0) list.pop();
    const total = height();
    let y = y0 + Math.max(0, (y1 - y0 - total) / 2);
    for (const b of list) {
      b.draw(y);
      y += b.h + gap;
    }
  };

  const x = M;
  const w = W - M * 2;
  const g = 30 * unit;
  const bh = bottom - top;
  const rowH = Math.round((land ? 104 : size === "square" ? 92 : 120) * unit);
  const rows = (card.rows ?? []).slice(0, size === "square" ? 4 : 5);

  switch (card.layout) {
    case "number":
      stack(
        [kickerBlock(card.kicker, x, w), displayBlock(card.title, x, w, 92 * unit, 48 * unit, 2), bigBlock(card.big!.value, card.big!.unit, x, w, (land ? 300 : 340) * unit), card.sub ? bodyBlock(card.sub, x, w * 0.9, 34 * unit, 3) : null],
        top,
        bottom,
        g,
      );
      break;
    case "hero": {
      const a = card.hero!;
      if (land) {
        const half = w * 0.44;
        stack([artBlock(a, heroImg, x, half, half, bh)], top, bottom, 0);
        const tx = x + half + 80 * unit;
        const tw = w - half - 80 * unit;
        stack([kickerBlock(card.kicker, tx, tw), bodyBlock(card.title, tx, tw, 40 * unit, 2, p.sub), displayBlock(a.name, tx, tw, 130 * unit, 56 * unit, 3, p.accent), a.sub ? bodyBlock(a.sub, tx, tw, 32 * unit, 2) : null], top, bottom, g);
      } else {
        const artH = size === "square" ? bh * 0.48 : bh * 0.5;
        stack(
          [artBlock(a, heroImg, x, w, w * 0.85, artH), kickerBlock(card.kicker, x, w), bodyBlock(card.title, x, w, 38 * unit, 2, p.sub), displayBlock(a.name, x, w, 120 * unit, 52 * unit, 2, p.accent), a.sub ? bodyBlock(a.sub, x, w, 30 * unit, 2) : null],
          top,
          bottom,
          g * 0.8,
        );
      }
      break;
    }
    case "list":
      if (land) {
        const lw = w * 0.4;
        stack([kickerBlock(card.kicker, x, lw), displayBlock(card.title, x, lw, 110 * unit, 52 * unit, 4), card.chips ? chipsBlock(card.chips, x, lw) : null], top, bottom, g);
        stack([rowsBlock(rows, rowImgs, x + lw + 70 * unit, w - lw - 70 * unit, rowH)], top, bottom, 0);
      } else {
        stack([kickerBlock(card.kicker, x, w), displayBlock(card.title, x, w, 96 * unit, 50 * unit, 2), rowsBlock(rows, rowImgs, x, w, rowH), card.chips ? chipsBlock(card.chips, x, w) : null], top, bottom, g);
      }
      break;
    case "bars":
      stack(
        [kickerBlock(card.kicker, x, w), displayBlock(card.title, x, w, 92 * unit, 48 * unit, 2), barsBlock(card.bars!, x, w, (land ? 340 : size === "square" ? 300 : 520) * unit), bodyBlock(card.bars!.caption.toUpperCase(), x, w, 24 * unit, 2), card.sub ? bodyBlock(card.sub, x, w * 0.9, 30 * unit, 3) : null],
        top,
        bottom,
        g,
      );
      break;
    case "persona":
      stack(
        [kickerBlock(card.kicker, x, w), bodyBlock(card.title, x, w, 40 * unit, 1), displayBlock(card.persona!.name, x, w, (land ? 220 : 200) * unit, 80 * unit, land ? 2 : 3, p.accent), bodyBlock(card.persona!.line, x, w * 0.85, 36 * unit, 3)],
        top,
        bottom,
        g,
      );
      break;
    case "summary": {
      const persona = card.persona ? displayBlock(card.persona.name, x, land ? w * 0.42 : w, 104 * unit, 48 * unit, 2, p.accent) : null;
      if (land) {
        const lw = w * 0.42;
        stack([kickerBlock(card.title, x, lw), persona, card.big ? bigBlock(card.big.value, card.big.unit, x, lw, 220 * unit) : null], top, bottom - 110 * unit, g);
        stack([rowsBlock(rows, rowImgs, x + lw + 70 * unit, w - lw - 70 * unit, Math.round(92 * unit))], top, bottom - 110 * unit, 0);
        if (card.chips) stack([chipsBlock(card.chips, x, w)], bottom - 80 * unit, bottom, 0);
      } else {
        stack(
          [
            kickerBlock(card.title, x, w),
            persona,
            card.big ? bigBlock(card.big.value, card.big.unit, x, w, (size === "square" ? 150 : 230) * unit) : null,
            rowsBlock(rows.slice(0, size === "square" ? 3 : 5), rowImgs, x, w, Math.round((size === "square" ? 76 : 104) * unit)),
            card.chips && size !== "square" ? chipsBlock(card.chips, x, w) : null,
          ],
          top,
          bottom,
          g * 0.9,
        );
      }
      break;
    }
    default:
      stack([kickerBlock(card.kicker, x, w), displayBlock(card.title, x, w, 140 * unit, 60 * unit, 3), card.sub ? bodyBlock(card.sub, x, w * 0.85, 34 * unit, 3) : null], top, bottom, g);
  }

  return new Promise((done, fail) => canvas.toBlob((b) => (b ? done(b) : fail(new Error("Couldn't make the image"))), "image/png"));
}

// ── Saving ─────────────────────────────────────────────────────────────────

const b64 = (s: string) => btoa(String.fromCharCode(...new TextEncoder().encode(s)));

/** Ask where to save, then write the PNG. Returns the path, or null if cancelled. */
export async function savePng(blob: Blob, name: string): Promise<string | null> {
  const safe = name.replace(/[<>:"/\\|?*]+/g, "").replace(/\s+/g, " ").trim() || "Velmora Wrapped";
  const path = await save({ defaultPath: `${safe}.png`, filters: [{ name: "PNG image", extensions: ["png"] }] });
  if (!path) return null;
  const file = /\.png$/i.test(path) ? path : `${path}.png`;
  const bytes = new Uint8Array(await blob.arrayBuffer());
  await invoke("wrapped_save_png", bytes, { headers: { "x-path": b64(file) } });
  return file;
}

export const revealPng = (path: string) => invoke<void>("wrapped_reveal", { path });
