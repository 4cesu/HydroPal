# HydroPal design

Approved 2026-12-23. Style A, soft and playful. Reference: `mockups/app-screens.html`.
The real screens are built in Jetpack Compose from these rules. The HTML is a drawing, not app code.

## Colours

| Role | Light | Dark | Used for |
|---|---|---|---|
| Background | `#DDF4F1` | `#0C2A32` | Screen, small buttons on cards |
| Card | `#FFFFFF` | `#143C47` | Panels, bottom bar, sheets |
| Ink | `#12454F` | `#E4F7F5` | Main text |
| Soft ink | `#4A6D75` | `#A9C9CD` | Secondary text, goal line |
| Teal | `#0B7285` | `#7FDBE4` | Selected items, text buttons. Text on it uses Card |
| Bar | `#1F93A6` | `#4BB9C8` | Chart bars, progress |
| Line | `#CFE6E4` | `#2A5661` | Dividers |
| Danger | `#A3341C` | `#FFB4A0` | Delete actions |
| Accent | `#FFAB7E` | `#FFAB7E` | Main button, one per screen. Text on it is `#12454F` |

Droplet, the same in both themes: water `#54C5D2`, back wave `#8EDFE3`, body and outline `#FFFFFF`,
face `#12454F`, cheeks `#FFAB7E`. Undo message: `#12454F` with white text.

Theme follows the device by default. Settings can fix it to light or dark.

## Type

Baloo 2, bundled in the app so it works offline (SIL Open Font License).

| Use | Size | Weight |
|---|---|---|
| Amount left | 44 sp | 800 |
| Onboarding number | 72 sp | 800 |
| Screen title | 28 sp | 700 |
| Main button | 21 sp | 700 |
| Body and lists | 17 sp | 500 to 700 |
| Small text | 15 sp | 500 |
| Bottom bar | 13 sp | 600, selected 800 |

## Spacing and shape

- Screen edge 20 dp. Panel padding 18 dp. Gap between small buttons 8 dp.
- Main button 60 dp tall, fully rounded. Small buttons 48 dp tall, fully rounded.
- Panels and sheets 28 dp corners. List rows 58 dp.
- Home's lower panel has a curved top, like water, and overlaps the droplet.
- No shadows. Depth comes from overlap and colour.

## Droplet moods

Thirsty, okay, happy, celebrating, sleeping. The water level always shows the real progress.

## Home

"950 ml to go" is the largest text. Below it, one cup icon per usual cup left, with the count in words.
Undo appears at the top, so it never covers the buttons. With more than 10 cups left, show one icon and the number.

## App icon

Happy droplet on accent peach.

## Charts

One bar colour. The selected bar uses Teal with an accent outline. A tick above a bar means goal met.
The goal is a dashed line with its number. Tapping a bar shows its exact figures in words.

## Motion

- Water rises when a drink is added. The droplet celebrates once when the goal is reached.
- Nothing loops. With reduced motion on, changes are instant.
