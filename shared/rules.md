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
- **Round opener**: player 1 starts round 1. Later rounds are opened by the **winner of the previous round** (the player who emptied their hand on truce). There is no simultaneous card play.
- Field units keep moving on the server tick while turns happen; card actions do not move units by themselves.

## Cards

- One **shared** deck of 36. Each player is dealt a hand (`HAND_SIZE`, currently 4). Play only from the hand.
- When the shared deck runs out during an open round, all cards in the discard pile except the current top discard card (every card not held in players' hands or on top of the discard) are shuffled back to form the new shared deck.
- A legal play matches the discard top by color or rank (first card of the round: any). Special ranks: six (must cover), seven / red king (opponent draws), ace (skip / extra turn), queen (order color). Details: `handoff.md` and `MatchFlow`.
- Playing a card summons that card’s `units` onto the field (`UnitSpawner`). Spawn mode (`shared/field.json` `spawnMode`, overridable on `/app/join`):
  - **`gates` (default):** leave the three fixed gates (`gateY` −2/0/2); more than three go in waves every `waveGapMs`.
  - **`wall`:** all units of the card appear at once at random points on the home wall.

## Round close (truce)

- When **one** player’s hand becomes empty, that player declares a **truce**. The opponent does not get another turn this round.
- **Rebellion**: the opponent’s remaining hand is discarded and deals **half the sum of those cards’ `units`** (integer division) as damage **to that opponent**. The shared deck is discarded without damage.
- Speed goes to fast resolve; no more plays/draws this round (`roundClosed`).
- When the field and any pending gate spawn waves are empty, deal the next round (unless the match already ended on damage).

Truce does **not** require an empty deck — empty hand alone closes the round (`MatchFlow.truce`). Running out of cards in the shared deck does not close the round; the discard pile beneath the top card is reshuffled back into the deck.

## Combat

- Opposing units that touch: both take a hit; a unit with no hits left is removed. Exception: **yellow vs yellow** both die immediately; yellow vs other colors — yellow has two hits (survives one). No life damage from collisions.
- Unit reaches the enemy wall (`exit`): wall damage and optional heal depend on color (see below).
- Same-side units from one card do not cross each other’s paths (`UnitSpawner` pairing of start/dest order).

### Color traits

| Color | Effect |
|-------|--------|
| Red | Moves at **1.5×** normal speed |
| Green | Touches enemy wall with **no** damage, runs home; on home wall heals owner by **1** and despawns. Still collides on the way (e.g. chased by red, or head-on into an enemy green) |
| Yellow | Survives **one** hit vs a non-yellow (other dies); **yellow vs yellow** both die; exit deals **0.5** wall damage |
| Blue | Path is a sine wave (amplitude **0.25**) across the centerline to the destination |

## Vocabulary

| Term | Meaning |
|------|---------|
| Match | Fight to 101 damage |
| Round | One deal / truce cycle |
| Turn | One player’s action; players alternate |
| Truce | Active player’s hand hit 0 |
| Rebellion | Opponent’s leftover hand → half `units` damage to them |
| Exit | Reach enemy wall → 1 damage |
| Collision | Opposing touch → hits applied (yellow shield / yellow×yellow both die); no life damage |
