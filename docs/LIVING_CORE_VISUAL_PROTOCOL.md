# Living Core UI — Visual Protocol LC-01

Status: approved visual reference, implementation baseline
Branch: `feature/living-core-ui-rebuild`

This document defines the non-negotiable visual language for Aidroid Remaster. New UI work must follow it. Existing feature behavior and persisted data remain independent from this visual layer.

## 1. Reference identity

The approved reference is the dark monochrome Aidroid concept with:
- near-black backgrounds;
- charcoal and graphite glass surfaces;
- restrained pearl/white highlights;
- low-saturation smoke-silver reflections;
- a single floating pill navigation dock;
- a sculpted, monochrome Living Core orb;
- dense but calm typography and compact, intentional controls.

Do not add rainbow gradients, saturated violet, cyan, pink, orange, or teal surfaces. Do not replace the design with default Material components.

## 2. Locked palette

| Token | Hex | Use |
|---|---|---|
| background/core | `#060708` | App background |
| surface/base | `#101216` | Main panels |
| surface/elevated | `#15191F` | Elevated controls |
| surface/variant | `#1D2229` | Secondary surfaces |
| surface/highlight | `#252B33` | Selected/pressed graphite |
| text/primary | `#F4F5F7` | Primary text |
| text/pearl | `#D9DDE3` | Selected states |
| text/secondary | `#B3B9C3` | Secondary labels |
| text/muted | `#9097A2` | Supporting copy |
| text/subdued | `#6E7682` | Tertiary metadata |
| outline | `#56606D` | Focused borders |
| outline/soft | `#343B45` | Quiet borders |
| reflection | `#A9A4B4` | Optional cool reflection, low alpha only |

Large surfaces remain grayscale. The word “gradient” means a small tonal graphite transition or a restrained pearl optical reflection, never a multicolor fill.

## 3. Surface and layout rules

- Keep the background near-black with very slow, barely visible smoke-silver ambient fields.
- Cards use translucent graphite with a thin neutral edge. Avoid nested square host backgrounds behind rounded panels.
- Glass must not obscure content. No full-screen blur during route changes.
- The top rail and bottom dock remain separate floating rounded surfaces.
- The bottom dock must not have a full-width rectangular backing behind its capsule.
- Preserve safe-area insets and clip animated page content to the measured viewport.
- Keep interactive targets at least 48dp where practical.
- Text must use explicit line-height and bounded line counts when a row can truncate. No horizontal overflow or forced mid-word clipping.

## 4. Buttons and controls

### Primary action
- Graphite tonal gradient, pearl edge, white/pearl label.
- Minimum height: 48dp.
- Corner radius: 18–20dp.
- Press scale: 0.972 with a spring response.
- Optional moving sheen: white peak alpha no higher than 0.13 and a multi-second cycle.
- Disabled state reduces contrast and glow; it does not look active.

### Secondary action
- Transparent or very dark glass fill.
- 1dp quiet border.
- Neutral icon and label; no saturated tint.

### Selection controls
- Selected state uses a graphite fill plus pearl text/outline.
- Unselected state remains transparent/low-contrast.
- State changes animate color and shape, not just the label.

## 5. Navigation dock

- One floating glass capsule with no outside rectangular backing.
- Selected indicator is a moving graphite/pearl pill inside the capsule.
- Indicator position uses a damped spring; icons scale modestly.
- Hold-and-drag navigation is preserved. During drag, update only the dock preview; commit screen navigation on release.
- Haptic feedback happens when crossing a tab boundary, not every pointer pixel.
- Labels remain single-line and must fit the smallest supported width.

## 6. Motion language

Motion should feel fluid and deliberate, not bouncy for its own sake. Each destination has a distinct entry/exit profile, but all use the same family of easing/spring behavior.

| Area | Motion |
|---|---|
| Home | Slow orb breathing, subtle orbital drift, soft fade/scale entrance |
| Chats | Directional horizontal reveal |
| Conversation | Short, directional content transition; keep composer stable |
| Agent | Vertical rise with restrained spring; task progress animates locally |
| Models | Horizontal glide with a small depth/scale cue |
| Profile | Gentle vertical reveal; no dramatic zoom |
| Primary buttons | Spring press-scale plus low-energy pearl sheen |
| Dock | Spring-driven selected pill and icon scale; drag preview commits on release |

- Ambient movement should be implemented in Canvas/draw layers where possible, not by triggering full-screen recomposition every frame.
- Respect system reduced-motion settings where the API/component supports it.
- Avoid heavy blur, repeated nested shadows, or large offscreen layers on every frame.

## 7. Change-control rule

Any deliberate palette/layout/motion deviation from this protocol requires a new approved visual reference and a versioned protocol update. A bug fix must not be used as a reason to quietly change the visual language.

## 8. Validation checklist

Before calling a visual change complete:
- [ ] All visible controls use the Living Core palette.
- [ ] No saturated old-theme gradients remain in dark UI.
- [ ] No square rectangular spill appears behind rounded glass.
- [ ] All labels fit without clipping at narrow phone widths.
- [ ] Touch targets remain usable.
- [ ] Bottom dock has no rectangular backing and drag still works.
- [ ] Route transitions do not double-animate an already-open conversation.
- [ ] No animations restart continuously while scrolling.
- [ ] JVM tests pass.
- [ ] Debug APK assembles.
- [ ] Physical-device visual/performance verification is explicitly recorded separately from CI.
