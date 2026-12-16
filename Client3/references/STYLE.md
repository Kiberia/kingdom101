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
- **No arms. No legs. No sleeves. No calves.** Only floating white gloves and floating boots — Rayman cutouts. Do not grow limbs between the body and the gloves/boots.
- **Queen:** body is a **round gown** — same circular footprint as other units (matches collider / belly anchor), but clothed as a dress (bodice on top of a circular skirt volume), not a slim column and not a bare fat belly. Still red for recolor. Floating gloves + royal shoes.
- **Gloves** float at mid-belly height, left and right, clear magenta gap to the belly.
- **Boots** float under the belly the same way, wide stance, clear magenta gap. Boot *shape* differs by rank (see table), but keep them small simple footwear — do not redesign the whole unit when changing boots.
- **Weapon / prop** rests neutrally: held down beside one glove, strapped across the belt, or upright at the hip. No swing, thrust, or flourish.
- Keep head, gloves, boots, and prop **visually separable** from the belly (dark outline, little overlap) so a later pass can split layers.
- Magenta key `#FF00FF`. Pixel shading with volume on the sphere.

### Rank identities

| Rank | Role cue | Neutral prop | Clothes | Boots (must differ by rank) |
|------|----------|--------------|---------|------------------------------|
| `10` | peasant | pitchfork at the hip | coarse rough cloth, rope belt | rough laced work boots, muddy/scuffed |
| `6` | vanguard / herald | trumpet at the hip | simple dyed cloth, plain belt | plain soft leather ankle boots |
| `7` | raider / saboteur | dagger at the hip | dark leather wrap | soft dark wrap shoes / quiet slippers |
| `8` | footman | spear upright | quilted gambeson | tall soldier boots with shin strap |
| `9` | legion | scutum at one side | heavier padding, studs | Roman caligae — strapped sandal-boots |
| `jack` | blink knight | sword point-down | fine armored padding | metal sabatons / plated toe boots |
| `queen` | saint / queen | scepter upright | **round gown** — circular dress volume matching the unit collider circle; velvet/silk + gold, reads as a gown not a fat person | fine soft royal shoes, gold buckle |
| `king` | marshal / bannerman | banner + gold braid | officer cloth + sash | polished tall black officer boots |
| `ace` | juggernaut | axe at the hip | plated hide armor | heavy fur-lined war boots with iron toe |

Shared body language: round belly, rank hat, white gloves. Clothes **and boots** must read the rank — do **not** reuse the same brown work boots on every unit. **No square cloth patches.** Belly fill stays mostly red so recolor works. `style-peasant.png` is shape reference only.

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
