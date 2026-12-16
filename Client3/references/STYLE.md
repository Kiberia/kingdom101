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

Units are **bind-pose** sprites (T-pose-like), not action poses. One base picture per rank lives in `public/units/rank-*.jpg` with a **red** belly; the client recolors that belly to the card color. There is no team disc and no gold rim. The sprite is anchored on the belly center, and the whole token flips toward `destX` for now.

### Bind pose (required)

Draw every rank in the same neutral rest pose so limbs can be cut out and animated later:

- Face slightly right (¾). Same light from the upper left.
- **Gloves** float at mid-belly height, one on the left of the sphere and one on the right — arms of a T. Open palms or loose fists. Do not stack both gloves on the leading side.
- **Boots** sit parallel under the sphere, both pointing right, with a clear gap under the belly. No stride, no plant-and-push.
- **Weapon / prop** rests neutrally: held down beside one glove, strapped across the belt, or upright at the hip. No swing, thrust, or flourish.
- Keep head, gloves, boots, and prop **visually separable** from the belly (dark outline, little overlap) so a later pass can split layers.
- Magenta key `#FF00FF`. Pixel shading with volume on the sphere.

### Rank identities

| Rank | Role cue | Neutral prop | Belly finish |
|------|----------|--------------|--------------|
| `6` | vanguard / herald | trumpet or horn at the hip | clean cloth, no patches |
| `7` | raider / saboteur | short dagger at the hip | smooth dark cloth / leather look, no patches |
| `8` | footman | spear upright beside the body | clean cloth or light padding, no patches |
| `9` | legion | rectangular shield at one side | clean cloth, studded belt OK, no patches |
| `10` | peasant | pitchfork upright beside the body | **only rank with burlap patches + rope** |
| `jack` | blink knight | sword point-down at the hip | clean padded cloth, no patches |
| `queen` | saint / queen | scepter upright beside the body | fine cloth, no patches |
| `king` | marshal / bannerman | banner pole upright beside the body | clean officer cloth, no patches |
| `ace` | juggernaut | axe head resting by the hip | sturdy cloth / hide, studded belt OK, **no patches** |

Shared body language: round belly, rank hat, white gloves, brown boots. **Cloth patches are peasant-only** — do not copy the patched burlap from `style-peasant.png` onto soldiers, assassins, royals, or the viking ace. Shipped rank bases stay red so recolor works.

Motion still lerps in a straight line across one server tick (`stepMs`). A repeated `step` only corrects the target. A removal is walked to its point, then erased.

## What not to drift

- Do not put the camera behind a castle. This client is the reference's left-versus-right court.
- Do not recolor a whole army to one team color. Card color stays on the face.
- The unit body is the circular pixel picture. Do not replace it with a capsule, a flat icon, or a stretched ellipse.
- Do not ship action poses. Bind pose only until limbs are split for animation.
- Do not put stitched cloth patches on non-peasant ranks (no viking/assassin/knight with peasant patches).
- Do not invent motion. Lerp toward the latest snapshot across one tick, and walk a removal to its point before erasing it.

## Next (animation)

Bind-pose masters also sit in `references/bind-poses/`. A later pass should cut each rank into layers (belly, head, gloveL, gloveR, bootL, bootR, prop) and drive walk / attack from those parts instead of flipping a single sprite.
