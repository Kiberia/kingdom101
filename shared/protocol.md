# Match protocol

Two players. The client sends intent. The server owns the cards, the units, and the damage.

Matchmaking is unchanged: the client sends `/app/join` and `/app/queue/ping`. The server replies on `/topic/room-assign/{playerId}`. `"vsBot": true` on join starts a match against a bot. The bot is player 2. On its turn it waits a random time from 3 to 7 seconds, then plays one legal card from its hand using tag-aware priority: while covering `sixChain > 0`, it chains another coverable six else cashes in on high-unit non-`peaceful` waves (`9`/`8`) → `10` (`peasant`) → `king` → `7`/`ace` → `jack` → `queen`; otherwise `7` / red `king` → active `rally` `king` (≥3 same-color allies on field) → `ace` → coverable `6` (rarest color first) → heavy non-`peaceful` (`9`/`8`) → `king` → `jack` (`blink`) → `peaceful` (`10`) → `queen` last (except at `<5` self damage with 2 cards left and opponent holding ≥2 cards, where it plays `queen` second-to-last so finishing on the other card still triggers rebellion damage). A queen orders red if holding `infiltrator`, else an `agitator`'s color, else a `saboteur`'s color, else `green` (`medic`) when damage ≥70, else a `rally` king's color with ≥2 same-color allies on field, else the color held most (non-`peaceful` tiebreak). If the hand has no legal card, it draws one and plays when that card is legal. If it still has no legal card, the turn passes. The wait is shown as `turnDeadlineMs`. The bot does not draw a second card on that turn.

```json
{
  "roomId": "room_ab12cd34",
  "players": [{ "playerId": "p", "name": "ada", "playerNumber": 1 }],
  "minX": 0,
  "maxX": 12,
  "minY": -3,
  "maxY": 3,
  "cell": 0.5,
  "radius": 0.05,
  "speed": 0.4,
  "fastSpeed": 1.8,
  "marchMs": 5000,
  "decelMs": 3000,
  "stepMs": 250,
  "gateY": [-2, 0, 2],
  "waveGapMs": 250,
  "streamKey": "secret",
  "vsBot": false
}
```

The client builds the field from these numbers. It does not keep its own copy of the width or the paces. Presentation is a top-down field: red is faster, green heals, yellow is shielded, blue weaves. Server collision stays a circle of `radius` on the 2D plane. Assign and snapshots also carry `gateY` and `waveGapMs`.

Sockets: SockJS stays on `/wsjs`. Godot connects to the raw WebSocket `/ws` and speaks STOMP. After room-assign, the room stays in phase `LOADING` with `turnDeadlineMs` 0 until every seat sends `/app/loadingComplete` (the bot seat is marked ready immediately). Only then does the server deal, run `openMatch`, start the field tick, and open the hourglass / bot wait. After subscribing to `/topic/room/{roomId}/{streamKey}`, the client sends `/app/loadingComplete` once warmup is done, then `/app/sync` so a snapshot that raced the subscription is sent again.

`/app/loadingComplete`

```json
{ "roomId": "room_ab12cd34", "playerId": "p", "streamKey": "secret" }
```

## Cards

One 36-card deck, defined in `shared/cards.json`. Four colors: `yellow`, `green`, `blue`, `red`. Nine ranks. A card's `units` value is how many people it releases.

The 36 cards are one shared deck. Each player is dealt 4 cards, and the other 28 stay in that deck. Player 1 opens the match: the server automatically plays `hand[0]` (`MatchFlow.openMatch`). A legal card matches the top discard's color or rank. A queen is always legal. Later rounds open with an empty discard, so the opener may play any card from hand.

As soon as one hand is empty while the other still has cards, the round closes (`notice` is `truce`, `roundClosed` is true), even if the shared deck still has cards. Normally the cards left in the other hand are spent: half of the sum of non-`peaceful` cards' `units` (integer-divided by 2) goes to the player who held them (`peaceful` cards contribute 0; closing on a `saint` queen skips opponent rebellion damage completely and heals the emptier by `20 + 5 × sixChain`). The shared deck is discarded and deals no damage. Units run at `1.8` per second, and neither player may play or draw (`round_closed`) until the field and any pending gate waves are empty. If a player reaches 101+ damage during an open round, the round also closes immediately (`roundClosed` is true, units run at `1.8`) so remaining units and pending waves finish running first. Match end (`101+` damage) is evaluated only once the field and pending waves are empty: if both players are at `101+`, the match is a draw; if only one is at `101+`, the other wins; if neither is at `101+` (for example after a returning green healed back below 101), a new round is dealt from a fresh 36-card deck (`notice` is `round`). If the field is already empty when truce closes the round without ending the match, one snapshot with `notice` `truce` is still sent before the next deal. The player who emptied their hand opens that next round (`turn`). Player 1 opens the first round of the match. Damage carries over.

When the shared deck runs out during an open round, all cards in the discard pile beneath the top discard card (every card not in either player's hand or on top of the discard) are shuffled back into the shared deck. The top discard card stays on the table, and the round continues.

## Play

`/app/play`

```json
{ "roomId": "room_ab12cd34", "playerId": "p", "streamKey": "secret", "color": "yellow", "rank": "6" }
```

The server looks for that color and rank in the player's hand. A card that is only in the deck is rejected. A legal play moves the card onto the discard and spawns that many units for the player who played it. A queen also sends `"orderColor": "green"`.

Card abilities are driven by **tags** in `shared/cards.json` (`tags`, `colorTags`, `ranks[].tags`, `cardTags`):

- `agitator` (Агитатор) + `saboteur` (Диверсант, on `7`): `agitator` makes the opponent take the top two cards of the shared deck into their hand (or as many as are left); `saboteur` makes the opponent skip their next turn so the active player moves again with a fresh turn and hourglass (`notice` is `seven`).
- `peaceful` (Мирный, on `10` / `peasant`): deals 0 rebellion damage if left in hand when the opponent declares a `truce`, and spawns units with half base power (`0.5` for red/blue/green, `0.25` for yellow, before any `sixChain` or `rally` bonus).
- `blink` (Скачок, on `jack`): once per unit, when an enemy unit enters radius `0.25`, the unit leaps `0.5` forward along its path (for blue `evasive` units, also shifts the sine wave angle by `180°` / `π`) and emits a `blink` entry in `removed`.
- `infiltrator` (Инфильтратор, on red `king`): makes the opponent take the top five cards of the shared deck into their hand, or as many as are left, and the turn passes to them as usual (`notice` is `red_king`). These cards do not count as their one draw. Other kings do not carry this tag.
- `rally` (Знаменосец) + `retinue` (Свита, on `king`, `units: 4`): `rally` buffs all allied units of the **same color** already on the field by `+0.5` power (wall damage, or home heal for `medic`; does not buff the king's own newly spawned formation). `retinue` spawns 3 escort units across the 3 gates in wave 0 (normal color traits), followed 1 wave (`waveGapMs`) later by 1 commander (normal color traits with `+1` power: `2.0`, or `1.5` if `shielded`, plus any `sixChain` bonus) from the center gate (`y = 0`); all 4 units converge onto one focal point (`±0.25`) in `[-2.5, 2.5]`.
- `saboteur` (Диверсант) + `juggernaut` (Джаггернаут, on `ace`): `saboteur` makes the opponent skip their next turn (the player moves again with a fresh turn and hourglass, `notice` is `ace`); `juggernaut` spawns 1 unit (`hits = 2`, or `3` if also `shielded`; `power = 3`, dealing 3 wall damage or healing 3 on home return if `medic`).
- `vanguard` (Застрельщик, on `6`): must be covered (`mustCover`). Spawns 1 unit (`hits = 1`, `power = 1`) and increments `sixChain` by 1. The player keeps the turn, with a fresh hourglass, and must play again: a card of the six's color or another six (`notice` is `six`, snapshot field `mustCover` is true, `sixChain` holds the count of consecutive sixes). Each stack of `sixChain` adds `+0.5` to the `power` (wall damage, or home heal for `medic`) of every unit spawned by the covering card (e.g. `6 → 9` spawns 9 units of power `1.5`; `6 → 6 → 9` spawns 9 units of power `2.0`; `6 → 10` spawns 10 peaceful units of power `1.0`), then resets `sixChain` to 0. While covering, a player with no legal card draws from the shared deck one card at a time, as many as it takes; the one-draw limit does not apply. Drawing while a legal card is in hand is rejected with `must_play`, so a drawn card that fits has to be played. When the hourglass runs out, the server draws until a card fits and plays it. A six covered by another six must be covered again. A player whose hand is empty after a six still has to cover it, so the round does not close until they do. If the deck runs out and nothing fits, the turn passes (`notice` is `passed`) and `sixChain` resets to 0.
- `trendsetter` (Трендосетер) + `saint` (Святой, on `queen`):
  - `trendsetter` may be played on any card, including an ordered color and an uncovered `vanguard`. Normally the play must carry `"orderColor"`, one of the four colors (without it the play is rejected with `choose_color`), and the next card must match `orderedColor` or be another `trendsetter` (`notice` is `queen`, snapshot field `orderedColor` holds the color). The next card played clears the order. The bot orders red if it holds an `infiltrator`, else an `agitator`'s color, else a `saboteur`'s color, else `green` (`medic`) when damage ≥70, else a `rally` king's color with ≥2 same-color allies on field, else the color it holds most of (preferring non-`peaceful` cards on ties).
  - `saint`: when played as the **last card in hand** (emptying the hand to close the round), `"orderColor"` is not required (`orderedColor` is null), no unit is spawned, and on `truce` it heals the player who emptied their hand by **`20 + 5 × sixChain`** (clamped at 0 damage) without dealing rebellion damage to the opponent's remaining hand.

Color unit traits are also tags (`colorTags` in `shared/cards.json`): `swift` (Стремительный, red), `medic` (Медик, green), `shielded` (Щитоносец, yellow), `evasive` (Изворотливый, blue).

`/app/draw`

```json
{ "roomId": "room_ab12cd34", "playerId": "p", "streamKey": "secret" }
```

Moves the top card of the shared deck into their hand. It does not spawn units, does not end the turn, and does not move `turnDeadlineMs`. A second draw in the same turn is `already_drew`. The snapshot field `drew` is true after that one card.

The player whose turn it is has 20 seconds (`turnSeconds` in `shared/cards.json`). The snapshot carries `turnDeadlineMs`, a unix epoch millisecond. If they have not played when that moment arrives, they take the top card of the shared deck only when they have not drawn yet, and the turn passes (`notice` is `timeout`). If their hand has no legal card and they have already drawn or the shared deck is empty, the turn passes at once (`notice` is `passed`). Every turn handoff (play, pass, timeout) opens a march window: units march for `marchMs` (5 s at `speed` 0.4) while that next seat's hourglass / bot wait runs in parallel; when the march window ends with no new play, pace eases to `thinkSpeed` (`0.01`) over `decelMs` (3 s) — never a hard freeze at 0.

Rejected actions come back as `{ "error": "missing_card" }` on the player's room topic. Codes: `not_your_turn`, `unknown_card`, `missing_card`, `illegal_card`, `empty_deck`, `already_drew`, `must_play`, `choose_color`, `spawning`, `round_closed`, `match_over`.

After a play, gate waves may still be queued (`spawning`) — plays/draws are rejected until they finish. The march window (`marching`, `marchMs` ms at `speed` 0.4) then runs in parallel with the next seat's hourglass / bot wait (`marchUntilMs` on the snapshot); that player may act before it ends. Pass and timeout open the same march window. When the window closes with no new play, pace eases over `decelMs` to `thinkSpeed` (`0.01`).

## Units

Player 1's people run in a straight line from `(0, ay)` to `(12, by)`. Player 2's run from `(12, ay)` to `(0, by)`. Destination `by` is in `[-2.5, 2.5]` (`destMinY`..`destMaxY`), and `ay` is one of `gateY` (default −2, 0, 2). At most one unit leaves each gate per wave; further units wait `waveGapMs` (default 250).

People from one card keep their order. A unit collides as a circle of radius 0.05 on the field plane, and only with a unit of the other player. Same-side units pass through each other. Opposing contacts fight until at least one unit runs out of hits: each clash deals 1 hit, except yellow vs yellow which deals 2 hits to each (so normal yellow 2 HP vs normal yellow 2 HP both die, while a yellow ace 3 HP survives with 1 HP vs a normal yellow). Base yellow units start with 2 hits and 0.5 power; red units move at `redSpeed` (1.5); blue units follow a sine offset of `blueAmplitude` (0.25); green units that reach the enemy wall emit `turn` (no heal, no wall damage), run home, then despawn with `exit` and heal their owner by their `power` (base 1, scaled by ace/six-chain) with no wall damage. Aces spawn 1 juggernaut (2 hits, or 3 for yellow; power 3). Sixes spawn 1 unit (1 hit, 1 power) and add `+0.5` power per six in the chain to the covering card's units. Damage values on the snapshot are floating-point. The client shows each unit as a pixel `Sprite3D`.

A played card releases its people at that moment, then they run for `marchMs` (5000) at `0.4` per second (spawn waves may still be releasing at the start). The next seat may already be thinking or playing during that window. After it ends with no new play, pace eases to 0 over `decelMs` (3000) until the next play. Every `stepMs` (`250`) the server moves them by a quarter of a second of the current pace (0 when not marching). A player with no legal card passes the turn once they have taken their one card or the deck is empty (`notice` is `passed`). Nobody gets an extra step for that. A card still in the deck is drawn into the hand first, at most once per turn; it cannot be played from the deck. A unit that reaches the other player's wall is removed (`exit`) and deals color-based wall damage (1 by default, 0.5 for yellow, 0 for green). Reaching 101+ damage closes the round so remaining units finish running at `1.8`; once the field and pending waves are empty, `101+` loses the match, and both at `101+` is a draw.

Each message is a full snapshot for one player. `hand` is only that player's cards. `deck` is how many cards remain in the shared deck, not the cards themselves. The opponent's hand is a count.

```json
{
  "phase": "BATTLE",
  "step": 3,
  "turn": 1,
  "you": 1,
  "yourTurn": true,
  "canPlay": true,
  "spawning": false,
  "marching": false,
  "marchUntilMs": 0,
  "mustCover": false,
  "sixChain": 0,
  "roundClosed": false,
  "damage1": 0,
  "damage2": 1,
  "losingDamage": 101,
  "hand": [{ "color": "yellow", "rank": "6", "units": 1 }],
  "deck": 28,
  "opponentHand": 5,
  "opponentDeck": 28,
  "discard": { "color": "blue", "rank": "king", "units": 4 },
  "orderedColor": null,
  "notice": "played",
  "minX": 0,
  "maxX": 12,
  "minY": -3,
  "maxY": 3,
  "cell": 0.5,
  "radius": 0.05,
  "speed": 0.4,
  "fastSpeed": 1.8,
  "marchMs": 5000,
  "decelMs": 3000,
  "stepMs": 250,
  "gateY": [-2, 0, 2],
  "waveGapMs": 250,
  "units": [
    { "id": "p1-1", "player": 1, "color": "yellow", "rank": "6", "radius": 0.05, "x": 0, "y": 0.0, "vx": 0.05, "vy": 0.0, "destX": 12, "destY": 1.2, "hits": 2, "power": 0.5, "returning": false, "blinkReady": false, "bluePhase": 0.0 }
  ],
  "removed": [],
  "winner": null,
  "matchResult": null
}
```

Each unit's `rank` is the card that released it (`6`, `7`, `8`, `9`, `10`, `jack`, `queen`, `king`, `ace`). A queen's people keep her card color. `orderColor` binds only the next card.

`removed` lists unit events since the previous snapshot: `{ "id", "player", "reason", "x", "y", "color", "power" }`. `reason` is `collision`, `exit`, `turn` (green bounced off enemy wall and is heading home), or `blink` (jack leaped forward from `x`, `y`). A unit missing from `units` is dead and never comes back. The client walks it to that point and only then erases it. Snapshots that follow a play, draw, or pass may carry an empty `removed`; that does not revive anyone.

`phase` is `BATTLE` or `GAMEOVER`. `winner` is `"1"`, `"2"`, or `"draw"`. `notice` is `played`, `queen`, `six`, `seven`, `red_king`, `ace`, `drew`, `passed`, `timeout`, `truce`, or `round`. On `GAMEOVER`, `matchResult` is `WIN`, `LOSS`, or `DRAW` for the player who holds that stream key.

Field numbers live in `shared/field.json`. Card numbers live in `shared/cards.json`.
