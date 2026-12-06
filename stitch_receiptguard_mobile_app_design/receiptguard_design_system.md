---
name: "ReceiptGuard Design System"
description: "A crisp, iOS-inspired local-first purchase-protection design system for Android, pairing System Blue clarity with clean grouped gray surfaces and disciplined protection-status semantics in both light and dark themes."
---

## Overview

ReceiptGuard is a local-first purchase-protection application built for everyday consumers, electronics buyers, families, and privacy-conscious users. Its visual identity communicates **trust, protection, simplicity, and reliability**—avoiding the cold density of accounting spreadsheets or the clutter of enterprise tools.

The aesthetic blends **iOS-inspired clarity** with **clean grouped surfaces**: System Blue (`#0066CC` primary / `#007AFF` brand accent) anchors primary interactive authority and navigation, crisp Grouped Gray (`#F2F2F7`) and pure white cards create an effortless, glare-free canvas for reading receipts and deadlines, and disciplined semantic accents—System Green (`#34C759`), System Orange (`#FF9500`), and System Red (`#FF3B30`)—communicate coverage and urgency without visual noise or anxiety.

Do's and Don'ts:
- **Do** use tonal surface stepping (`surface-container-low` → `surface-container-lowest` elevated cards) and generous whitespace before adding borders.
- **Do** pair every status color with an icon and a clear text label so urgency is never conveyed by color alone.
- **Do** use `tabular-nums` for all currency amounts, countdowns, dates, and serial/order numbers.
- **Don't** use `backdrop-blur`, glassmorphism, excessive gradients, or pure `#000000` backgrounds in dark mode.
- **Don't** use decorative pulsing dots, `border-l-4` accent stripes on cards, or nested containers more than two levels deep.

## Colors

The palette anchors on **System Blue** (`#0066CC` / `#007AFF`) for primary actions and trust, **Grouped Gray** (`#F2F2F7`) for clean surface hierarchy, **System Green** (`#34C759`) for active coverage and verified states, **System Orange** (`#FF9500`) for upcoming deadlines, and **System Red** (`#FF3B30`) for urgent or overdue items. Both light and dark themes are supported with WCAG AA (≥ 4.5:1) contrast pairs.

```yaml
colors:
  brand-blue: "#007AFF"
  brand-grouped: "#F2F2F7"
  brand-green: "#34C759"
  brand-amber: "#FF9500"
  brand-red: "#FF3B30"
  light:
    primary: "#0066CC"
    on-primary: "#FFFFFF"
    primary-container: "#0066CC"
    on-primary-container: "#FFFFFF"
    secondary: "#006E28"
    on-secondary: "#FFFFFF"
    secondary-container: "#6FFB85"
    on-secondary-container: "#00732A"
    tertiary: "#894D00"
    on-tertiary: "#FFFFFF"
    tertiary-container: "#AC6300"
    on-tertiary-container: "#FFFBFF"
    error: "#C0000A"
    on-error: "#FFFFFF"
    error-container: "#FFDAD5"
    on-error-container: "#930005"
    warning: "#8C5000"
    on-warning: "#FFFFFF"
    warning-container: "#FFDCBF"
    on-warning-container: "#2D1600"
    success: "#006E28"
    on-success: "#FFFFFF"
    success-container: "#72FE88"
    on-success-container: "#002107"
    background: "#F2F2F7"
    on-background: "#1A1C1F"
    surface: "#F2F2F7"
    surface-dim: "#D9DADE"
    surface-bright: "#FFFFFF"
    surface-container-lowest: "#FFFFFF"
    surface-container-low: "#F2F2F7"
    surface-container: "#E9E9EF"
    surface-container-high: "#E2E2E8"
    surface-container-highest: "#DADAE0"
    on-surface: "#1A1C1F"
    surface-variant: "#DDE2F4"
    on-surface-variant: "#414755"
    outline: "#666C7A"
    outline-variant: "#C6C6CC"
    inverse-surface: "#2E3034"
    inverse-on-surface: "#F0F0F5"
    inverse-primary: "#ADC6FF"
  dark:
    primary: "#ADC6FF"
    on-primary: "#002E69"
    primary-container: "#4B8EFF"
    on-primary-container: "#001435"
    secondary: "#53E16F"
    on-secondary: "#003911"
    secondary-container: "#05B046"
    on-secondary-container: "#003A11"
    tertiary: "#FFB874"
    on-tertiary: "#4B2800"
    tertiary-container: "#D47B00"
    on-tertiary-container: "#241100"
    error: "#FFB4AA"
    on-error: "#690003"
    error-container: "#930005"
    on-error-container: "#FFDAD5"
    warning: "#FFB874"
    on-warning: "#4B2800"
    warning-container: "#6A3B00"
    on-warning-container: "#FFDCBF"
    success: "#53E16F"
    on-success: "#003911"
    success-container: "#00531C"
    on-success-container: "#72FE88"
    background: "#111317"
    on-background: "#E2E2E7"
    surface: "#111317"
    surface-dim: "#111317"
    surface-bright: "#37393D"
    surface-container-lowest: "#0C0E12"
    surface-container-low: "#1A1C1F"
    surface-container: "#1E2023"
    surface-container-high: "#282A2E"
    surface-container-highest: "#333539"
    on-surface: "#E2E2E7"
    surface-variant: "#414755"
    on-surface-variant: "#C1C6D7"
    outline: "#8B90A0"
    outline-variant: "#414755"
    inverse-surface: "#E2E2E7"
    inverse-on-surface: "#2E3034"
    inverse-primary: "#005BC1"
```

## Typography

ReceiptGuard pairs **Wix Madefor Display** for crisp, confident headlines with **Instrument Sans** for ultra-legible mobile UI copy, and **Source Code Pro** for serial numbers, order IDs, amounts, and OCR-extracted fields. Every level above `32px` includes a `-mobile` counterpart.

```yaml
typography:
  display-lg:
    fontFamily: "Wix Madefor Display"
    fontSize: 40px
    fontWeight: 700
    lineHeight: 46px
    letterSpacing: -0.5px
  display-lg-mobile:
    fontFamily: "Wix Madefor Display"
    fontSize: 30px
    fontWeight: 700
    lineHeight: 36px
    letterSpacing: -0.3px
  headline-lg:
    fontFamily: "Wix Madefor Display"
    fontSize: 34px
    fontWeight: 600
    lineHeight: 40px
    letterSpacing: -0.25px
  headline-lg-mobile:
    fontFamily: "Wix Madefor Display"
    fontSize: 24px
    fontWeight: 600
    lineHeight: 30px
    letterSpacing: -0.2px
  headline-md:
    fontFamily: "Wix Madefor Display"
    fontSize: 20px
    fontWeight: 600
    lineHeight: 26px
    letterSpacing: -0.1px
  title-lg:
    fontFamily: "Instrument Sans"
    fontSize: 18px
    fontWeight: 600
    lineHeight: 24px
    letterSpacing: 0px
  title-md:
    fontFamily: "Instrument Sans"
    fontSize: 16px
    fontWeight: 600
    lineHeight: 22px
    letterSpacing: 0px
  title-sm:
    fontFamily: "Instrument Sans"
    fontSize: 14px
    fontWeight: 600
    lineHeight: 20px
    letterSpacing: 0.1px
  body-lg:
    fontFamily: "Instrument Sans"
    fontSize: 16px
    fontWeight: 400
    lineHeight: 24px
    letterSpacing: 0px
  body-md:
    fontFamily: "Instrument Sans"
    fontSize: 14px
    fontWeight: 400
    lineHeight: 20px
    letterSpacing: 0.1px
  body-sm:
    fontFamily: "Instrument Sans"
    fontSize: 12px
    fontWeight: 400
    lineHeight: 16px
    letterSpacing: 0.2px
  label-lg:
    fontFamily: "Instrument Sans"
    fontSize: 14px
    fontWeight: 600
    lineHeight: 18px
    letterSpacing: 0.1px
  label-md:
    fontFamily: "Instrument Sans"
    fontSize: 12px
    fontWeight: 600
    lineHeight: 16px
    letterSpacing: 0.2px
  label-sm:
    fontFamily: "Instrument Sans"
    fontSize: 11px
    fontWeight: 500
    lineHeight: 14px
    letterSpacing: 0.3px
  mono-md:
    fontFamily: "Source Code Pro"
    fontSize: 14px
    fontWeight: 500
    lineHeight: 20px
    letterSpacing: 0px
  mono-sm:
    fontFamily: "Source Code Pro"
    fontSize: 12px
    fontWeight: 500
    lineHeight: 16px
    letterSpacing: 0px
```

## Layout & Spacing

Mobile-first Android layout designed for comfortable one-handed operation on 390px viewports, with safe-area padding for Android status bars, display cutouts, and gesture navigation bars. Uses a 4px micro-step and 8px base rhythm. Touch targets for all interactive controls are at least `48px` (`min-h-[48px]`).

```yaml
spacing:
  gutter-xs: 4px
  gutter-sm: 8px
  gutter-md: 12px
  gutter-lg: 16px
  gutter-xl: 24px
  section: 28px
  page-margin: 16px
  nav-height: 72px
```

## Elevation & Depth

Hierarchy is established primarily through **iOS-inspired tonal surface stepping** (`surface-container-low` grouped gray `#F2F2F7` with borderless `surface-container-lowest` `#FFFFFF` elevated cards in light mode, and `#111317` with `#1E2023` cards in dark mode) paired with soft ambient shadows (`0 1px 3px rgba(0, 0, 0, 0.04)`) and `1px` `outline-variant` hairline dividers inside inset grouped lists. Floating action pills and bottom sheets use a soft ambient shadow (`0 4px 16px rgba(0, 0, 0, 0.12)`). No glassmorphism or backdrop blur is used.

## Shapes

Friendly, structured geometry with consistent corner radii: nested elements step down by `4px`–`8px` relative to their parent container.

```yaml
rounded:
  xs: 6px
  sm: 8px
  DEFAULT: 12px
  md: 14px
  lg: 16px
  xl: 24px
  full: 9999px
```

## Motion & Micro-interaction

Motion is crisp, calm, and purposeful—never decorative or bouncy. State changes land within 120ms; bottom sheets and modals decelerate smoothly on entry (`240ms`) and exit quickly (`160ms`). All motion respects `prefers-reduced-motion` and animates only `transform`, `opacity`, and `color`.

```yaml
motion:
  state-change:
    duration: 120ms
    delay: 0ms
    timingFunction: ease-out
  surface-enter:
    duration: 240ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
  surface-exit:
    duration: 160ms
    delay: 0ms
    timingFunction: cubic-bezier(0.3, 0, 1, 1)
```

## Voice & Content Strategy

- **Tone of voice:** Calm, reassuring, plain-spoken, and practical. Never alarmist ("CRITICAL FAILURE!") and never robotic ("Record #4021"). Example: *"Return window closes in 3 days"* or *"All 14 receipts are backed up locally."*
- **Capitalisation:** Sentence case for all headings, labels, chips, and button copy. Title case only for proper nouns and brand names.
- **Terminology:** Use *Purchase*, *Receipt*, *Return window*, *Warranty*, *Claim*, and *Vault*. Avoid accounting terms like *Ledger*, *Expense*, *Invoice*, or *SKU*.
- **Button & action labels:** Verb-led outcome phrases (*Scan receipt*, *Save purchase*, *Start a claim*, *Export backup*). Never generic *OK* or *Submit*.
- **Empty, loading, and error states:** Empty states explain the benefit in one sentence and offer a single clear action. Errors explain what happened in plain words and offer a concrete recovery action.
- **Numbers, dates, and units:** Use `tabular-nums` everywhere. Dates use `MMM D, YYYY` (e.g., `Dec 1, 2026`); countdowns use human units (`3 days left`, `Expires today`, `Overdue by 2 days`).

## Components

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Badge** → `@components/badge.html` — `badge-numeric`, `badge-dot`
- **Button** → `@components/button.html` — `button-primary`, `button-icon`, `button-with-icon`
- **Card** → `@components/card.html` — `card-elevated`, `card-action`, `card-interactive`, `card-interactive-2`
- **Input Field** → `@components/input-field.html` — `input-field-text`, `input-field-icon`
- **Typography** → `@components/typography.html` — `typography-display`, `typography-body`, `typography-label`
