# kingdom101 sprites — «Ночной двор» + pixel units

Подключены через `KingdomSprites` → card layout / back, `field_view`, иконки песочных часов/колоды в `main.tscn`.

## ranks/ — портреты на лицо карты (Variant 3)

| файл | rank | RU |
|------|------|----|
| `rank_vanguard.jpg` | 6 | Застрельщик |
| `rank_raider.jpg` | 7 | Налётчик |
| `rank_footman.jpg` | 8 | Пехотинец |
| `rank_legion.jpg` | 9 | Легион |
| `rank_peasant.jpg` | 10 | Крестьянин |
| `rank_knight.jpg` | jack | Рыцарь |
| `rank_queen.jpg` | queen | Королева |
| `rank_marshal.jpg` | king | Маршал |
| `rank_champion.jpg` | ace | Чемпион |

## ui/

- `card_back.jpg` — рубашка
- `ui_hourglass.jpg` — иконка песочных часов
- `ui_deck.jpg` — иконка колоды

## field/

- `field_court.jpg` / `field_court_topdown.jpg` — старый top-down двор
- `field_lanes_pixel.jpg` — pixel backdrop (свой замок снизу → враг сверху)
- `wall_home_pixel.png` — своя стена (на клиенте полупрозрачная)
- `wall_enemy_pixel.png` — стена соперника
- `gate_portal_pixel.png` — арка ворот
- `gate_portal.jpg` / `wall_tower_*.jpg` — запасной арт

## units/

Pixel токены (один силуэт, palette-swap по цвету):

- `unit_yellow_pixel.png`
- `unit_green_pixel.png`
- `unit_blue_pixel.png`
- `unit_red_pixel.png`

Старые top-down медальоны (`unit_*.jpg`) оставлены как запасной арт.
