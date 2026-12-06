# Match protocol

Two players. The client sends intent. The server owns the cards, the units, and the damage.

Matchmaking is unchanged: the client sends `/app/join` and `/app/queue/ping`. The server replies on `/topic/room-assign/{playerId}`. `"vsBot": true` on join starts a match against a bot. The bot is player 2. On its turn it waits a random time from 3 to 7 seconds, then plays one legal card from its hand with priority: seven or red king, then ace, then six (only when it can cover that six, or a six is the only legal play), then other ranks, queen last. Among several legal sixes it plays the color held least first. A queen orders red if the hand holds the red king, else a seven's color, else an ace's color, else the color held most. If the hand has no legal card, it draws one and plays when that card is legal. If it still has no legal card, the turn passes. The wait is shown as `turnDeadlineMs`. The bot does not draw a second card on that turn.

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
  "speed": 0.6,
  "slowSpeed": 0.4,
  "fastSpeed": 1.8,
  "stepMs": 500,
  "streamKey": "secret",
  "vsBot": false
}

The client builds the field from these numbers. It does not keep its own copy of the width or the paces. Presentation is isometric 3D capsules; server collision stays a circle of `radius` on the 2D plane. Assign and snapshots also carry `gateY`, `waveGapMs`, and `spawnMode` (`gates` or `wall`).
```

Sockets: SockJS stays on `/wsjs`. Godot connects to the raw WebSocket `/ws` and speaks STOMP. After subscribing to `/topic/room/{roomId}/{streamKey}`, the client sends `/app/sync` so a snapshot that raced the subscription is sent again.

## Cards

One 36-card deck, defined in `shared/cards.json`. Four colors: `yellow`, `green`, `blue`, `red`. Nine ranks. A card's `units` value is how many people it releases.

The 36 cards are one shared deck. Each player is dealt 4 cards, and the other 28 stay in that deck. Player 1 goes first. A legal card matches the top discard's color or rank. A queen is always legal. The first card of the match may be any card in hand.

As soon as one hand is empty while the other still has cards, the round closes (`notice` is `truce`, `roundClosed` is true), even if the shared deck still has cards. The cards left in the other hand are spent: half of their possible damage (the sum of their `units`, integer-divided by 2) goes to the player who held them. The shared deck is discarded and deals no damage. Units run at `1.8` per second, and neither player may play or draw (`round_closed`) until the field and any pending gate waves are empty. If a player reaches 101+ damage during an open round, the round also closes immediately (`roundClosed` is true, units run at `1.8`) so remaining units and pending waves finish running first. Match end (`101+` damage) is evaluated only once the field and pending waves are empty: if both players are at `101+`, the match is a draw; if only one is at `101+`, the other wins; if neither is at `101+` (for example after a returning green healed back below 101), a new round is dealt from a fresh 36-card deck (`notice` is `round`). If the field is already empty when truce closes the round without ending the match, one snapshot with `notice` `truce` is still sent before the next deal. The player who emptied their hand opens that next round (`turn`). Player 1 opens the first round of the match. Damage carries over.

When the shared deck runs out during an open round, all cards in the discard pile beneath the top discard card (every card not in either player's hand or on top of the discard) are shuffled back into the shared deck. The top discard card stays on the table, and the round continues.

## Play

`/app/play`

```json
{ "roomId": "room_ab12cd34", "playerId": "p", "streamKey": "secret", "color": "yellow", "rank": "6" }
```

The server looks for that color and rank in the player's hand. A card that is only in the deck is rejected. A legal play moves the card onto the discard and spawns that many units for the player who played it. A queen also sends `"orderColor": "green"`.

Two ranks have an effect on top of that (`opponentDraws` and `skipsOpponent` in `shared/cards.json`):

- A `7` makes the opponent take the top two cards of the shared deck into their hand, or as many as are left. The turn then passes to them as usual (`notice` is `seven`). These cards do not count as their one draw for the turn.
- An `ace` makes the opponent skip their next turn: the player who played it moves again, with a fresh turn and candle (`notice` is `ace`).

- A `6` must be covered (`mustCover`). The player who played it keeps the turn, with a fresh candle, and must play again: a card of the six's color or another six (`notice` is `six`, snapshot field `mustCover` is true). While covering, a player with no legal card draws from the shared deck one card at a time, as many as it takes; the one-draw limit does not apply. Drawing while a legal card is in hand is rejected with `must_play`, so a drawn card that fits has to be played. When the candle burns out, the server draws until a card fits and plays it. A six covered by another six must be covered again. A cover that is a `7`, an `ace`, or the red `king` has its own effect. A player whose hand is empty after a six still has to cover it, so the round does not close until they do. If the deck runs out and nothing fits, the turn passes (`notice` is `passed`).

- A `queen` orders the color of the next card (`ordersColor`). The play must carry `"orderColor"`, one of the four colors; without it the play is rejected with `choose_color`. A queen may be played on any card, including an ordered color and a six that must be covered. After it, the next card must be of the ordered color or another queen (`notice` is `queen`, snapshot field `orderedColor` holds the color). The next card played clears the order. The bot orders red if it holds the red king, else a seven's color, else an ace's color, else the color it holds most of.

One card has its own effect (`cardEffects` in `shared/cards.json`): the red `king` makes the opponent take the top five cards of the shared deck, or as many as are left, and the turn passes to them as usual (`notice` is `red_king`). Like the seven, these cards do not count as their one draw. Other kings have no effect.

No other card has an effect.

`/app/draw`

```json
{ "roomId": "room_ab12cd34", "playerId": "p", "streamKey": "secret" }
```

Moves the top card of the shared deck into their hand. It does not spawn units, does not end the turn, and does not move `turnDeadlineMs`. A second draw in the same turn is `already_drew`. The snapshot field `drew` is true after that one card.

The player whose turn it is has 20 seconds (`turnSeconds` in `shared/cards.json`). The snapshot carries `turnDeadlineMs`, a unix epoch millisecond. If they have not played when that moment arrives, they take the top card of their deck only when they have not drawn yet, and the turn passes (`notice` is `timeout`). If their hand has no legal card and they have already drawn or the deck is empty, the turn passes at once (`notice` is `passed`). Units keep walking through the candle.

Rejected actions come back as `{ "error": "missing_card" }` on the player's room topic. Codes: `not_your_turn`, `unknown_card`, `missing_card`, `illegal_card`, `empty_deck`, `already_drew`, `must_play`, `choose_color`, `round_closed`, `match_over`.

## Units

Player 1's people run in a straight line from `(0, ay)` to `(12, by)`. Player 2's run from `(12, ay)` to `(0, by)`. Destination `by` is in `[-3, 3]`. Spawn mode is `spawnMode` on room-assign and each snapshot (`gates` or `wall`, default from `shared/field.json`).

- **`gates`:** `ay` is one of `gateY` (default −2, 0, 2). At most one unit leaves each gate per wave; further units wait `waveGapMs` (default 500).
- **`wall`:** every unit of the card appears at once; `ay` is any free y in `[-3, 3]`.

People from one card keep their order. A unit collides as a circle of radius 0.05 on the field plane, and only with a unit of the other player. Same-side units pass through each other. Yellow units start with two hits and survive one collision with a non-yellow; yellow vs yellow both die. Red units move at `redSpeed` (1.5). Blue units follow a sine offset of `blueAmplitude` (0.25). Green units that reach the enemy wall emit `turn` (no heal, no wall damage), run home, then despawn with `exit` and heal their owner by `greenHeal` (1) with no wall damage. Other `exit` wall damage is 1 (0.5 for yellow). Damage values on the snapshot are floating-point. The client shows each unit as a capsule.

Join may send `"spawnMode": "wall"` (or `"gates"`); the first joiner's choice sets the room.

A played card releases its people at that moment. For the first 10 seconds of a turn they walk at `0.4` per second, then at `0.6`. The opponent's thinking does not stop them. Every `stepMs` (`500`) the server moves them by half a second of their current pace. A player with no legal card passes the turn once they have taken their one card or the deck is empty (`notice` is `passed`). Nobody gets an extra step for that. A card still in the deck is drawn into the hand first, at most once per turn; it cannot be played from the deck. A unit that reaches the other player's wall is removed (`exit`) and deals color-based wall damage (1 by default, 0.5 for yellow, 0 for green). Reaching 101+ damage closes the round so remaining units finish running; once the field and pending waves are empty, `101+` loses the match, and both at `101+` is a draw.

Each message is a full snapshot for one player. `hand` is only that player's cards. `deck` is how many cards remain in the shared deck, not the cards themselves. The opponent's hand is a count.

```json
{
  "phase": "BATTLE",
  "step": 3,
  "turn": 1,
  "you": 1,
  "yourTurn": true,
  "canPlay": true,
  "mustCover": false,
  "damage1": 0,
  "damage2": 1,
  "losingDamage": 101,
  "hand": [{ "color": "yellow", "rank": "6", "units": 6 }],
  "deck": 28,
  "opponentHand": 5,
  "opponentDeck": 12,
  "discard": { "color": "blue", "rank": "king", "units": 4 },
  "orderedColor": null,
  "notice": "played",
  "minX": 0,
  "maxX": 12,
  "minY": -3,
  "maxY": 3,
  "cell": 0.5,
  "radius": 0.05,
  "speed": 0.6,
  "slowSpeed": 0.4,
  "fastSpeed": 1.8,
  "stepMs": 500,
  "units": [
    { "id": "p1-1", "player": 1, "color": "yellow", "radius": 0.05, "x": 0, "y": 0.4, "vx": 0.05, "vy": 0.0, "destX": 12, "destY": 1.2 }
  ],
  "removed": [],
  "winner": null,
  "matchResult": null
}
```

`removed` lists the units the server took off the field since the previous snapshot: `{ "id", "player", "reason", "x", "y" }`. `reason` is `collision` or `exit`, and `x`, `y` is the point where it happened. A unit missing from `units` is dead and never comes back. The client walks it to that point and only then erases it. Snapshots that follow a play, draw, or pass may carry an empty `removed`; that does not revive anyone.

`phase` is `BATTLE` or `GAMEOVER`. `winner` is `"1"`, `"2"`, or `"draw"`. `notice` is `played`, `queen`, `six`, `seven`, `red_king`, `ace`, `drew`, `passed`, `timeout`, `truce`, or `round`. On `GAMEOVER`, `matchResult` is `WIN`, `LOSS`, or `DRAW` for the player who holds that stream key.

Field numbers live in `shared/field.json`. Card numbers live in `shared/cards.json`.
