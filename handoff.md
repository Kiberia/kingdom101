# kingdom101 — бриф для следующей модели

Репозиторий: весь проект здесь. Клиент и сервер лежат рядом. Игрок — Danil, говорит по-русски, интерфейс игры русский. Не коммитить, пока явно не попросит.

Канон правил (коротко): `shared/rules.md`. Контракт: `shared/protocol.md`, `shared/field.json`, `shared/cards.json`.

## Жёсткие ограничения

- `Client/` — Godot 4.x, только GDScript, табы. Поле изометрическое 3D (`field_view.gd`), не спрайты юнитов.
- `Server/` — Java 21, Spring Boot 3.4.5, отступ 4 пробела. Каталог именно `Server`, не `server`.
- `shared/` — контракт. Менять его первым, потом клиент и сервер.
- Сервер владеет состоянием. Клиент показывает снимок и шлёт намерение.
- Не искать Godot, JDK и примеры вне репозитория. Не открывать профиль, `AppData`, `Program Files`.
- Сборка только из `Server/`: `mvn -q -DskipTests compile` или `.\mvnw`. POM: `Server/pom.xml`. Из корня репозитория Maven не запускать.
- Тесты — это `main()`, не JUnit. Запускать из корня репозитория:

```
java -cp "Server\target\classes;Server\target\test-classes" com.gridtactics.server.game.CardMatchTest
java -cp "Server\target\classes;Server\target\test-classes" com.gridtactics.server.sim.MotionStepTest
java -cp "Server\target\classes;Server\target\test-classes" com.gridtactics.server.game.MatchSimulatorTest
java -cp "Server\target\classes;Server\target\test-classes" com.gridtactics.server.game.MatchSimulator 1000
```

Full-match sim: `MatchSimulator` — both sides play like the bot (`randomLegal` + one draw), field ticks on a virtual clock. Not wired into live `RoomService`.
Bot pick order: seven / red king → ace → six (only if coverable, or a six is the only legal play) → other → queen last. Among legal sixes, play the rarer color first (majority color last, when that six is legal). Queen orders: red if holding red king, else a seven's color, else an ace's color, else most-held color.
```

- PowerShell: нет `&&`. Classpath с `;` заключать в кавычки.
- Состояние матча в памяти. Учётных записей, Postgres и Flyway нет.
- Сокет клиента: `ws://127.0.0.1:8080/ws`, субпротокол STOMP `v12.stomp`. Кадр бинарный и заканчивается сырым байтом `0`. В GDScript нельзя класть NUL в `String`. Терминатор только в `PackedByteArray`.
- После правки сервера убить процесс на порту 8080 и снова `mvn -q spring-boot:run` из `Server/`. После правки GDScript перезагрузить сцену.
- Не возвращать: отдельные колоды игроков, ход картой прямо из колоды, шаг юнитов только у того, кому нечем ходить, растянутые эллипсы вместо кругов, spatial hash в столкновениях, минимальный радиус 7px, бота, который за одну паузу выгребает всю колоду.

## Что это за игра

Два игрока, 36 карт, 4 цвета: `yellow`, `green`, `blue`, `red`. Ранги 6–10, jack, queen, king, ace. Число юнитов карты — поле `units` в `shared/cards.json`: 6–10 по номиналу, валет 2, дама 3, король 4, туз 11.

Ходы **по очереди**. Первый раунд открывает игрок 1; дальше — победитель прошлого раунда (кто опустошил руку на truce). Человек — игрок 1, бот — игрок 2.

Особые карты: семёрка — соперник берёт 2 из общей колоды (`notice = seven`). Красный король — 5 (`notice = red_king`). Туз — соперник пропускает ход (`notice = ace`). Шестёрка — надо покрыть (`mustCover`). Дама заказывает цвет (`orderColor`). Подробности в `MatchFlow` и `shared/protocol.md`.

Раздача: одна общая колода. Каждому по 4 карты (`CardCatalog.HAND_SIZE`), в колоде 28. Играть только из руки. Когда колода заканчивается в открытом раунде, сброс под верхней картой (все карты, кроме рук игроков и верхней карты сброса) перемешивается и снова становится общей колодой.

## Перемирие / закрытие раунда (актуально)

Как только **одна** рука пуста, а другая нет — `MatchFlow.truce`: даже если общая колода ещё не пуста. Оставшаяся рука списывается; урон = половина суммы `units` (целое деление) **держателю** этих карт. Колода сбрасывается без урона. `roundClosed`, скорость `FAST_SPEED` (1.8). Ходить/брать нельзя. Если кто-то набрал ≥101 в открытом раунде, раунд тоже сразу закрывается (`roundClosed`, скорость `1.8`). Проверка порога ≥101 выполняется только после полной очистки поля и ожидающих волн ворот: оба ≥101 → ничья, один ≥101 → победа другого, оба <101 → `nextRound`, урон копится.

Шестёрка последней картой не закрывает раунд, пока её не покрыли (или в колоде и сбросе больше нет карт для добора).

## Темп юнитов

Поле: x 0…12, y −3…3, радиус 0.05, `STEP = 0.05`, `STEP_MS = 500`. Скорости: `SLOW_SPEED = 0.4`, `SPEED = 0.6`, `FAST_SPEED = 1.8`. Спавн: default `gates` (ворота −2/0/2, волны `waveGapMs`); режим `wall` — все юниты карты сразу в любой точке своей стены. `spawnMode` в `field.json` и опционально в `/app/join`.

```java
double stepPerSecond = FieldRules.STEP / (FieldRules.STEP_MS / 1000.0); // 0.1
double steps = room.getSpeed() / stepPerSecond;
MotionStep.advance(room.getUnits(), steps);
```

## Столкновения

`MotionStep.advance` — sweep по парам противоположных игроков. Жёлтые живут 2 хита vs не-жёлтый; жёлтый×жёлтый оба падают сразу; остальные — с одного хита. До стены — `exit`: урон стене 1 (жёлтые 0.5; зелёные 0). Зелёные на вражеской стене — `turn` (без хила), бегут домой; дома `exit` + heal владельцу 1. Красные ×1.5; синие — синус 0.25. Урон матча — `double`.

Клиент: смерть только с сервера. `removed` доводит юнита до точки снятия; живые интерполируют к снимку и не обгоняют сервер.

## Ходы и свечка

Свечка человека — 20 с. Бот думает 3–7 с. За ход одна карта из колоды (`already_drew`), кроме покрытия шестёрки. Взятие не двигает дедлайн и не спавнит юнитов.

## Что уже починено (не открывать заново без регресса)

- Пустая рука закрывает раунд при непустой колоде (`emptyHandClosesRoundWhileDeckHasCards`).
- Клиент читает `removed` и доводит смерть до точки (`field_view.show_units(..., removed, speed)`).

## Что не трогать без новой просьбы

- Бот не думает второй раз, чтобы добрать колоду.
- Свечка не сбрасывается взятием карты.
- Больше одной карты за ход нельзя (кроме покрытия шестёрки).
- Урон между раундами копится, матч кончается на 101.

## Карта файлов

- `Server/.../game/MatchFlow.java` — раздача, ход, взятие, таймаут, пас, `truce`, `settle`, `march`.
- `Server/.../game/UnitSpawner.java` — выпуск юнитов с карты (`gates` волны / `wall` разом).
- `Server/.../model/PendingSpawn.java` — очередь волн для режима `gates`.
- `Server/.../service/RoomService.java` — тик 500 мс, свечка, бот, `resolveStuck`.
- `Server/.../sim/MotionStep.java` — sweep.
- `Server/.../sim/CircleSpawner.java` — только для `MotionStepTest` openings, не live-матч.
- `Client/scripts/field_view.gd` — изометрия и интерполяция.
- `Client/scripts/match.gd` — стол, ошибки, свечка.
- `shared/rules.md` — канон правил для агента и людей.
