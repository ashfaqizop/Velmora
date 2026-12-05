<script lang="ts">
  // A button that follows the interface: Material's m3e-button, or the
  // Reimagined kit button. Pages that are the same in both use this instead
  // of keeping two copies of every action row.
  import type { Snippet } from "svelte";
  import { ui } from "../lib/ui.svelte";
  import Button from "../reimagined/kit/Button.svelte";

  let {
    children,
    variant = "tonal",
    icon,
    filled = false,
    disabled = false,
    size,
    danger = false,
    class: cls = "",
    onclick,
  }: {
    children?: Snippet;
    /** filled is the main action (shimmer in Reimagined), tonal the rest, text the quiet ones. */
    variant?: "filled" | "tonal" | "outlined" | "text";
    icon?: string;
    /** A filled icon in Material. */
    filled?: boolean;
    disabled?: boolean;
    size?: "small" | "medium";
    /** Destructive (red) in Reimagined. */
    danger?: boolean;
    class?: string;
    onclick?: (e: MouseEvent) => void;
  } = $props();

  const RX = { filled: "shimmer", tonal: "glass", outlined: "glass", text: "ghost" } as const;
</script>

{#if ui.reimagined}
  <Button variant={danger ? "danger" : RX[variant]} class={cls} {icon} {disabled} size={size === "small" ? "sm" : "md"} {onclick}>{@render children?.()}</Button>
{:else}
  <m3e-button class="{cls} {danger ? 'danger' : ''}" {variant} {disabled} size={size ?? undefined} {onclick}>
    {#if icon}<m3e-icon slot="icon" name={icon} {filled}></m3e-icon>{/if}{@render children?.()}
  </m3e-button>
{/if}
