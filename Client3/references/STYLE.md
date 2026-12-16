# Client3 visual style

Composition reference: `battlefield.jpg` (the pixel court this client is drawn from).

The picture is a top-down court. Grass fills the frame. A stone gatehouse with a crimson banner is on the left, a stone gatehouse with an azure banner is on the right. Armies stand on the grass between them, mixed red / blue / gold bodies, not one color per side. A black meter with a magenta stroke and a center numeral sits on the top edge. Small magenta chevrons mark the outer stone.

Client3 keeps that layout. Units are shaded pixel people in the peasant picture (`peasant.jpg`): a round belly, a cap, gloves, and little boots. The belly is the body and sits on the server position. Weapons and boots stick out of it. The server still removes an enemy pair when their centers are within `radius` (0.05). Same-side units pass through.

## Camera

- March (server `x`) runs left to right. Lanes (server `y`) run up and down the screen.
- The local seat is always the left, crimson gate. Mirror server `x` when `you` is 2.
- Steep orthographic camera so the tokens stay circles. Banners are painted on the gatehouse tops, which read as the tall side strips in the reference.

## Palette

| Role | Hex |
|------|-----|
| Grass | `#73b84a`, clover `#4f8e32`, center path `#d5e68a` |
| Stone | `#7d8798` bricks, mortar `#5c6574` |
| Crimson banner / your ring | `#d6252e` |
| Azure banner / enemy ring | `#2a4ad0` |
| Magenta chevron | `#f25cad` |
| Gold ornament | `#f0d48a`, deep `#a56b22` |
| Obsidian | `#24180f` |
| Meter bar | `#120810`, stroke `#e14cff` |
| Yellow token | `#f2c726` |
| Green token | `#40b852` |
| Blue token | `#407aeb` |
| Red token | `#db3d38` |

Token fills match the Godot field colors. The ring and the banner say which army. The face says the card color.

## Units

The peasant rank is the round-bellied pitchfork figure in `peasant.jpg`. Other ranks use the same body: a circle belly, cap, gloves, and boots, with a sword, shield, axe, or bow in the card color. There is no team disc and no gold rim. The sprite is anchored on the belly, and it flips toward `destX`.

| Color | Line picture |
|-------|----------------|
| Yellow | Round belly, shield and spear |
| Green | Round belly, bow |
| Blue | Round belly, horned cap, axe |
| Red | Round belly, sword |

- `peasant` — pitchfork, the reference picture
- `line`, `commander`, and `juggernaut` — the weapon picture, the same belly size

The belly is a full circle, lifted clear of the grass. Head, hands, weapon, and boots stay on the leading side, toward `destX`.

Motion lerps in a straight line across one server tick (`stepMs`). A repeated `step` only corrects the target. A removal is walked to its point, then erased.

## What not to drift

- Do not put the camera behind a castle. This client is the reference's left-versus-right court.
- Do not recolor a whole army to one team color. Card color stays on the face.
- The unit body is the circular pixel picture. Do not replace it with a capsule, a flat icon, or a stretched ellipse.
- Do not invent motion. Lerp toward the latest snapshot across one tick, and walk a removal to its point before erasing it.
