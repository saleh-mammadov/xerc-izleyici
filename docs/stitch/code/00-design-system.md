---
name: "Xərc izləyici — AMOLED Material 3 Dark"
description: "Pure black (#000000) AMOLED Material 3 dark design system for the Xərc izləyici personal expense tracker Android app in Azerbaijani."
---

## Overview

**Xərc izləyici** is a minimal, modern Android personal expense tracker built for effortless daily money awareness on AMOLED displays. The interface pairs a true `#000000` black canvas with crisp white typography, calm Material 3 tonal surfaces, and high-signal semantic accents (`#3DDC84` for remaining budget, `#FF5C5C` for spent amounts) so financial figures are scannable at a glance without eye strain.

## Colors

The palette is strictly dark-mode AMOLED. True black (`#000000`) serves as the primary background and surface, while subtle neutral surface containers (`#121212` to `#2E2E2E`) separate cards, bottom sheets, and interactive controls without harsh borders. Category hues are preserved verbatim for instant visual recognition across charts and lists.

```yaml
colors:
  background: "#000000"
  on-background: "#FFFFFF"
  surface: "#000000"
  surface-container-lowest: "#0A0A0A"
  surface-container-low: "#121212"
  surface-container: "#1A1A1A"
  surface-container-high: "#242424"
  surface-container-highest: "#2E2E2E"
  on-surface: "#FFFFFF"
  on-surface-variant: "#A3A3A3"
  outline: "#6E6E6E"
  outline-variant: "#262626"

  primary: "#3DDC84"
  on-primary: "#00391C"
  primary-container: "#00522B"
  on-primary-container: "#66FEA2"

  secondary: "#99D4A8"
  on-secondary: "#00391C"
  secondary-container: "#18512F"
  on-secondary-container: "#B5F0C3"

  error: "#FF5C5C"
  on-error: "#000000"
  error-container: "#3B1010"
  on-error-container: "#FFB4AB"

  warning: "#D28E05"
  on-warning: "#000000"
  warning-container: "#261A00"
  on-warning-container: "#FFD980"

  remaining-green: "#3DDC84"
  spent-red: "#FF5C5C"

  cat-erzaq: "#338CED"
  cat-abunelik: "#D28E05"
  cat-kafe: "#E76624"
  cat-neqliyyat: "#00A888"
  cat-kateqoriyasiz: "#8A8A8A"
  cat-saglamliq: "#0AAC23"
  cat-diger: "#EB6263"
```

## Typography

**Alata** provides clean geometric clarity for screen titles and hero budget numbers. **Instrument Sans** handles all functional UI labels, category rows, and settings copy with generous x-height and full Azerbaijani (`ə`, `ğ`, `ı`, `ö`, `ş`, `ü`, `ç`) legibility. **Red Hat Mono** is available for tabular reference codes and backup identifiers. All numeric currency values use `tabular-nums`.

```yaml
typography:
  display-lg:
    fontFamily: "Alata"
    fontSize: 44px
    fontWeight: 700
    lineHeight: 52px
    letterSpacing: -0.5px
  display-lg-mobile:
    fontFamily: "Alata"
    fontSize: 32px
    fontWeight: 700
    lineHeight: 40px
    letterSpacing: -0.25px
  display-md:
    fontFamily: "Alata"
    fontSize: 36px
    fontWeight: 700
    lineHeight: 44px
    letterSpacing: -0.25px
  display-md-mobile:
    fontFamily: "Alata"
    fontSize: 28px
    fontWeight: 700
    lineHeight: 34px
    letterSpacing: -0.25px
  headline-lg:
    fontFamily: "Alata"
    fontSize: 24px
    fontWeight: 600
    lineHeight: 30px
    letterSpacing: -0.2px
  headline-md:
    fontFamily: "Alata"
    fontSize: 20px
    fontWeight: 600
    lineHeight: 26px
    letterSpacing: 0px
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
    letterSpacing: 0px
  label-lg:
    fontFamily: "Instrument Sans"
    fontSize: 14px
    fontWeight: 600
    lineHeight: 20px
    letterSpacing: 0.1px
  label-md:
    fontFamily: "Instrument Sans"
    fontSize: 12px
    fontWeight: 500
    lineHeight: 16px
    letterSpacing: 0.2px
  label-sm:
    fontFamily: "Instrument Sans"
    fontSize: 11px
    fontWeight: 500
    lineHeight: 14px
    letterSpacing: 0.2px
  mono-md:
    fontFamily: "Red Hat Mono"
    fontSize: 14px
    fontWeight: 500
    lineHeight: 20px
    letterSpacing: 0px
```

## Layout & Spacing

Mobile-first single-column **Fluid Grid** tailored for 390px Android viewports, with 16px horizontal page margins (`page-margin`) and a strict 4px/8px spacing rhythm. Generous vertical breathing room separates the primary budget summary, donut chart, and category list without visual crowding.

```yaml
spacing:
  gutter-xs: 4px
  gutter-sm: 8px
  gutter-md: 12px
  gutter-lg: 16px
  gutter-xl: 24px
  section: 32px
  page-margin: 16px
```

## Elevation & Depth

On `#000000` AMOLED surfaces, drop shadows are invisible and avoided. Depth is communicated exclusively through **Material 3 tonal surface steps** (`surface` `#000000` → `surface-container-low` `#121212` → `surface-container` `#1A1A1A` → `surface-container-high` `#242424`) and subtle 1px `outline-variant` (`#262626`) hairlines only where interactive boundaries need extra definition.

## Shapes

Modern Material 3 rounded geometry: pill-shaped (`full`) buttons, filter chips, and FABs; `16px` (`lg`) for cards and banners; `24px` (`xl`) for modal sheets and keypad containers.

```yaml
rounded:
  sm: 8px
  DEFAULT: 12px
  md: 12px
  lg: 16px
  xl: 24px
  full: 9999px
```

## Motion & Micro-interaction

Fast, crisp tactile feedback suited to daily financial logging. Chip selections and keypad taps respond within `100ms`, while bottom sheets and screen transitions decelerate smoothly over `220ms`. Respects `prefers-reduced-motion` and animates only `transform`, `opacity`, and color.

```yaml
motion:
  state-change:
    duration: 100ms
    delay: 0ms
    timingFunction: ease-out
  surface-enter:
    duration: 220ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
  surface-exit:
    duration: 150ms
    delay: 0ms
    timingFunction: cubic-bezier(0.3, 0, 1, 1)
```

## Voice & Content Strategy

All UI copy is in **Azerbaijani**, written in a clear, concise, everyday tone. Sentence case is used for headings, labels, and buttons (`Ümumi büdcəni daxil et`, `Yadda saxla`, `Bu həftə`). Currency amounts use comma as the decimal separator followed by a space and `₼` (e.g., `612,40 ₼`). Action buttons use direct verbs (`Başla`, `Yadda saxla`, `Düzəlt`).

## Components

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Button** → `@components/button.html` — `button-primary`, `button-icon`, `button-with-icon`
- **Card** → `@components/card.html` — `card-elevated`, `card-action`, `card-interactive`, `card-interactive-2`
- **Chip** → `@components/chip.html` — `chip-action`, `chip-input`, `chip-with-icon`
- **Input Field** → `@components/input-field.html` — `input-field-text`, `input-field-icon`
- **List** → `@components/list.html` — `list-single`, `list-two-line`, `list-leading-icon`, `list-trailing-action`, `list-interactive`, `list-interactive-2`
- **Toggle** → `@components/toggle.html` — `toggle-standard`, `toggle-label`, `toggle-description`
