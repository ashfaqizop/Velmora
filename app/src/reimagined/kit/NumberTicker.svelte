<script lang="ts">
  // Number Ticker (Magic UI) / Count Up (React Bits): counts to its value
  // on a spring once it's on screen, and again whenever the value changes.
  import { inview, motionFull } from "./actions";
  let {
    value,
    decimals = 0,
    duration = 1400,
    prefix = "",
    suffix = "",
    class: cls = "",
  }: { value: number; decimals?: number; duration?: number; prefix?: string; suffix?: string; class?: string } = $props();

  let shown = $state(0);
  let seen = $state(false);
  let raf = 0;
  const fmt = (n: number) => n.toLocaleString(undefined, { minimumFractionDigits: decimals, maximumFractionDigits: decimals });

  $effect(() => {
    const to = value;
    if (!seen) return;
    cancelAnimationFrame(raf);
    if (!motionFull()) {
      shown = to;
      return;
    }
    const from = shown;
    const t0 = performance.now();
    const step = (now: number) => {
      const p = Math.min(1, (now - t0) / duration);
      const e = 1 - Math.pow(1 - p, 4);
      shown = from + (to - from) * e;
      if (p < 1) raf = requestAnimationFrame(step);
    };
    raf = requestAnimationFrame(step);
    return () => cancelAnimationFrame(raf);
  });
</script>

<span class="ticker {cls}" use:inview={() => (seen = true)} aria-label="{prefix}{fmt(value)}{suffix}">{prefix}{fmt(shown)}{suffix}</span>

<style>
  .ticker {
    font-variant-numeric: tabular-nums;
    letter-spacing: -0.02em;
  }
</style>
