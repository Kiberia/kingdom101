# Kingdom101 game rules

Canonical high-level rules. Numbers and card tables: `field.json`, `cards.json`. Wire format: `protocol.md`. Implementation brief: [`handoff.md`](../handoff.md). If code disagrees with this file, change the code (or update this file deliberately).

## Match vs round

- A **match** is a series of rounds. Damage accumulates toward **101**. At 101 (or more) that player loses the match.
- A **round** is one deal from the shared 36-card deck: alternate turns, plays summon units, units fight, then the round closes.
- Match `GAMEOVER` is only after lives/damage rules say so — not merely because the field emptied.

### Match outcomes

Damage of **101+** is checked only after the round is fully resolved (field and pending gate waves empty). If a player reaches 101+ damage during an open round (before truce), the round closes immediately (`roundClosed`, fast resolve `1.8`, no more plays/draws) so all remaining units and pending waves finish running first; truce rebellion damage likewise waits for the field to clear.

| Situation after field clears | Result |
|-----------|--------|
| One player is at 101+ damage, the other is not | That other player wins |
| Both are at 101+ damage | **Draw** |
| Neither is at 101+ (e.g. a returning green healed back below 101) | Deal the next round; damage carries over |

## Turns

- Players act **in alternating turns**. Only the player to move may play or draw (within draw rules).
- **Spawn lock**: after a play, gate waves may still be queued (`spawning`). Nobody may play or draw until those waves finish.
- **Concurrent march**: the next seat's hourglass / bot wait starts as soon as spawn unlocks. Units keep running for `marchMs` (currently 5 s at `speed` 0.4) in parallel — that player may act before the countdown ends. When the march window ends and no new play has opened one, pace eases linearly to `think` (`0.01`) over `decelMs` (3 s) — never a hard stop at 0.
- **Round opener**: player 1 starts the match by automatically playing `hand[0]` (`MatchFlow.openMatch`). Later rounds are opened by the **winner of the previous round** (the player who emptied their hand on truce), who chooses any legal card (with an empty discard, any card in hand). There is no simultaneous card play.
- Every turn handoff (play, pass, timeout, skip) opens a march window. Field units move during that window (or fast resolve when the round is closed); afterward they crawl at `thinkSpeed` until the next handoff. The next seat's hourglass runs during the march.

## Cards

- One **shared** deck of 36. Each player is dealt a hand (`HAND_SIZE`, currently 4). Play only from the hand.
- When the shared deck runs out during an open round, all cards in the discard pile except the current top discard card (every card not held in players' hands or on top of the discard) are shuffled back to form the new shared deck.
- A legal play matches the discard top by color or rank (empty discard: any card in hand). The match itself opens by auto-playing player 1's `hand[0]`. Card and color abilities are assigned via **tags** defined in `shared/cards.json` (see Tag table below). Details: `handoff.md` and `MatchFlow`.
- Playing a card summons that card’s `units` onto the field (`UnitSpawner`), except when closing a round on a `saint` card (queen as last card): units leave the three fixed gates (`gateY` −2/0/2); more than three go in waves every `waveGapMs`.

## Round close (truce)

- When **one** player’s hand becomes empty, that player declares a **truce**. The opponent does not get another turn this round.
- **Rebellion**: the opponent’s remaining hand is discarded and deals **half the sum of non-`peaceful` cards’ `units`** (integer division) as damage **to that opponent** (cards tagged `peaceful`, such as `10` / `peasant`, contribute 0 to rebellion damage). The shared deck is discarded without damage.
- **Bonus (`saint`, queen as last card)**: instead of ordering a color, spawning her own unit, or dealing rebellion damage to the opponent, the card simply heals the player who emptied their hand by **`20 + 5 × sixChain`** (clamped at 0 damage); the opponent's remaining hand is discarded with **0** rebellion damage.
- Speed goes to fast resolve; no more plays/draws this round (`roundClosed`).
- When the field and any pending gate spawn waves are empty, deal the next round (unless the match already ended on damage).

Truce does **not** require an empty deck — empty hand alone closes the round (`MatchFlow.truce`). Running out of cards in the shared deck does not close the round; the discard pile beneath the top card is reshuffled back into the deck.

## Combat

- Opposing units that touch fight until at least one has no hits left. Each clash deals **1 hit**, except **`shielded` × `shielded`** (yellow vs yellow), which deals **2 hits** to each (so normal yellow 2 HP vs normal yellow 2 HP both die immediately, while a yellow juggernaut 3 HP survives with 1 HP vs a normal yellow). No life damage from collisions.
- Unit reaches the enemy wall (`exit`): wall damage and optional heal depend on the unit's tags and power (see below).
- Same-side units from one card do not cross each other’s paths (`UnitSpawner` pairing of start/dest order).

### Tags (`shared/cards.json`)

All card and color rules are bound to tags rather than hardcoded ranks/colors:

| Tag (`id` / RU) | Assigned to | Effect |
|-----------------|-------------|--------|
| `vanguard` (Застрельщик) | `6` | Must be covered (`mustCover`); spawns **1 unit** (`1` hit, `1` power) and increments `sixChain`; each tag in the chain adds **+0.5 power** to every unit of the covering card (including `medic` heal) |
| `agitator` (Агитатор) | `7` | Forces opponent to draw **2 cards** from the shared deck |
| `saboteur` (Диверсант) | `7`, `ace` | Opponent skips their next turn (active player moves again) |
| `peaceful` (Мирный) | `10` (`peasant`) | Contributes **0** rebellion damage if left in hand on `truce`, and spawns units with **half** base power (`0.5`, or `0.25` if `shielded`) |
| `blink` (Скачок) | `jack` | Once per unit: when an enemy enters radius **`0.25`**, leaps **`0.5`** forward along its path (for `evasive` blue units, also shifts the sine wave angle by **180°**) |
| `infiltrator` (Инфильтратор) | `red` `king` | Forces opponent to draw **5 cards** from the shared deck |
| `rally` (Знаменосец) | `king` | Buffs all allied units of the **same color** already on the field by **+0.5 power** (including `medic` heal) |
| `retinue` (Свита) | `king` | Spawns **3 escort units** in the first wave (all 3 gates, normal color traits), then **1 commander** (normal color traits with **+1 power**: `2` power, or `1.5` if `shielded`) from the center gate (`y = 0`) on the next wave; the entire formation converges on one target point (`±0.25`) within `[-2.5, 2.5]` |
| `trendsetter` (Трендосетер) | `queen` | Playable on any card (including ordered color and uncovered `vanguard`); orders the next card's color |
| `saint` (Святой) | `queen` | When played as the **last card in hand** to close the round: skips color order, unit spawn, and opponent truce rebellion damage — simply heals owner by **`20 + 5 × sixChain`** |
| `juggernaut` (Джаггернаут) | `ace` | Spawns **1 unit** with **2 hits** (**3 hits** if also `shielded`) and **3 power** (wall damage 3, or home heal 3 if `medic`) |
| `swift` (Стремительный) | `red` | Moves at **1.5×** normal speed |
| `medic` (Медик) | `green` | Touches enemy wall with **no** damage, runs home; on home wall heals owner by its `power` (base **1**) and despawns. Still collides on the way |
| `shielded` (Щитоносец) | `yellow` | Base **2 hits** and **0.5** exit wall damage; **`shielded` × `shielded`** deals **2 hits** per clash |
| `evasive` (Изворотливый) | `blue` | Path is a sine wave (amplitude **0.25**) across the centerline |

## Vocabulary

| Term | Meaning |
|------|---------|
| Match | Fight to 101 damage |
| Round | One deal / truce cycle |
| Turn | One player’s action; players alternate |
| Truce | Active player’s hand hit 0 |
| Rebellion | Opponent’s leftover non-`peaceful` hand → half `units` damage to them (skipped on `saint` finish) |
| Exit | Reach enemy wall → deal `power` damage (or `turn` and heal owner on home return for `medic`) |
| Collision | Opposing touch → hits applied (yellow shield / yellow×yellow both die); no life damage |
