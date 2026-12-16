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
- **Gloves** float at mid-belly height, one on the left of the sphere and one on the right — arms of a T. Open palms or loose fists. Do not stack both gloves on the leading side. Leave a clear empty gap between each glove and the belly (same cutout language as boots).
- **Boots** match the gloves: two separate floating boots under the sphere in a **wide stance** (nearly as wide as the glove span), left and right with empty magenta between them, both pointing right, and a clear empty gap under the belly — never tucked into or fused with the sphere. No stride, no plant-and-push.
- **Weapon / prop** rests neutrally: held down beside one glove, strapped across the belt, or upright at the hip. No swing, thrust, or flourish.
- Keep head, gloves, boots, and prop **visually separable** from the belly (dark outline, little overlap) so a later pass can split layers.
- Magenta key `#FF00FF`. Pixel shading with volume on the sphere.

### Rank identities

| Rank | Role cue | Neutral prop | Clothes (match rank value) |
|------|----------|--------------|----------------------------|
| `10` | peasant | pitchfork at the hip | cheapest: coarse rough cloth, rope belt, no gold |
| `6` | vanguard / herald | trumpet at the hip | simple dyed cloth, plain leather belt |
| `7` | raider / saboteur | dagger at the hip | dark leather wrap, thin strap belt, no ornaments |
| `8` | footman | spear upright | quilted gambeson padding, plain buckle |
| `9` | legion | scutum at one side | heavier padded cloth, studded belt, small metal trim |
| `jack` | blink knight | sword point-down | fine padded armor cloth, metal belt plate |
| `queen` | saint / queen | scepter upright | rich velvet/silk sheen, gold cord belt, subtle embroidery |
| `king` | marshal / bannerman | banner pole upright | officer cloth with gold braid / sash, polished buckle |
| `ace` | juggernaut | axe at the hip | thick hide / armored plates on the sphere, heavy studded belt |

Shared body language: round belly, rank hat, white gloves, brown boots. Clothes quality must **read the rank's worth** — peasant cheapest, ace / royals richest. **No square cloth patches.** Belly fill stays mostly red so recolor works; gold / metal / leather accents can sit on top. `style-peasant.png` is shape reference only.

Motion still lerps in a straight line across one server tick (`stepMs`). A repeated `step` only corrects the target. A removal is walked to its point, then erased.

## What not to drift

- Do not put the camera behind a castle. This client is the reference's left-versus-right court.
- Do not recolor a whole army to one team color. Card color stays on the face.
- The unit body is the circular pixel picture. Do not replace it with a capsule, a flat icon, or a stretched ellipse.
- Do not ship action poses. Bind pose only until limbs are split for animation.
- Do not put square cloth patches on any rank. Differ ranks with hat and prop only.
- Do not invent motion. Lerp toward the latest snapshot across one tick, and walk a removal to its point before erasing it.

## Next (animation)

Bind-pose masters also sit in `references/bind-poses/`. A later pass should cut each rank into layers (belly, head, gloveL, gloveR, bootL, bootR, prop) and drive walk / attack from those parts instead of flipping a single sprite.
