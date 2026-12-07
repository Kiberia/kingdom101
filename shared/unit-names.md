# Unit Naming Candidates (Replacing Card Ranks `6..ace`)

Notes:
- The **King** is the player controlling the castle, so the `king` rank should use a military/noble title (`marshal`, `lord`, `bannerman`) rather than `king`.
- `units` stays visible as the squad size on the card; matching by rank becomes matching by unit type (e.g. `knight` on `knight` of any color).

## Variant 2 — «Восстание и трон» (Rebellion & Throne)

| Current rank | Units | Current tags | EN | RU |
|--------------|-------|--------------|----|----|
| `6` | 1 | `vanguard` | `spark` / `herald` | Искра / Вестник |
| `7` | 1 | `agitator`, `saboteur` | `rebels` / `insurgents` | Мятежники / Повстанцы |
| `8` | 8 | — | `pikemen` / `soldiers` | Копейщики / Солдаты |
| `9` | 9 | — | `battalion` / `guards` | Батальон / Гвардейцы |
| `10` | 10 | `peaceful` | `peasant` | Крестьяне |
| `jack` | 2 | `blink` | `sentinels` / `rogues` | Стражи / Разбойники |
| `queen` | 1 | `trendsetter`, `saint` | `saintess` / `queen` | Святая / Королева |
| `king` | 4 | `rally`, `retinue` (+ `infiltrator` on red) | `lord` / `bannerman` | Лорд / Знаменосец |
| `ace` | 1 | `saboteur`, `juggernaut` | `juggernaut` / `executioner` | Джаггернаут / Палач |

## Variant 3 — Short One-Word IDs (Preferred)

| Current rank | Units | Current tags | EN (`id`) | RU |
|--------------|-------|--------------|-----------|----|
| `6` | 1 | `vanguard` | `vanguard` | Застрельщик |
| `7` | 1 | `agitator`, `saboteur` | `raider` | Налётчик |
| `8` | 8 | — | `footman` | Пехотинец |
| `9` | 9 | — | `legion` | Легион |
| `10` | 10 | `peaceful` | `peasant` | Крестьянин |
| `jack` | 2 | `blink` | `knight` / `assassin` | Рыцарь / Ассасин |
| `queen` | 1 | `trendsetter`, `saint` | `queen` / `empress` | Королева / Императрица |
| `king` | 4 | `rally`, `retinue` (+ `infiltrator` on red) | `marshal` | Маршал |
| `ace` | 1 | `saboteur`, `juggernaut` | `champion` | Чемпион |

## Candidates for `6` (`units: 1`, `vanguard`: must be covered, buffs covering wave by `+0.5` per stack)

- `herald` — **Вестник** / **Глашатай** (opens the charge, heralds the main wave)
- `drummer` — **Барабанщик** (beats the march, can't fight alone, empowers the following squad)
- `bugler` — **Горнист** (sounds the charge, rallies the next play)
- `squire` — **Оруженосец** (runs ahead, prepares/boosts the follow-up attack)
- `harbinger` — **Предвестник** (starts the chain reaction)
- `vanguard` — **Застрельщик** / **Авангард** (literal match to the role/tag)
- `captain` / `officer` — **Сотник** / **Офицер** (leads out and boosts the squad behind him)
