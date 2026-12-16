# kingdom101

Two-player card match to 101 damage. Shared deck, alternate turns, units run the field.

- Rules: [`shared/rules.md`](shared/rules.md)
- Protocol: [`shared/protocol.md`](shared/protocol.md)
- Handoff / build notes: [`handoff.md`](handoff.md)

## Play (Client2 + server)

One command from the repo root:

```bash
./scripts/play.sh
```

Windows:

```powershell
.\scripts\play.ps1
```

Then open `http://127.0.0.1:5173`, leave **Сервер** empty, click **Играть с ботом**.
Vite proxies `/wsjs` to the Java server on `:8080`.

## Layout

| Path | Role |
|------|------|
| `Client2/` | Browser Three.js client (recommended) |
| `Client/` | Godot client |
| `Client3/` | three.js web client (snapshots only) |
| `Server/` | Java server (Maven wrapper inside) |
| `shared/` | Field, cards, protocol, rules |

## Server only

```powershell
cd Server
.\mvnw -q -DskipTests compile
.\mvnw -q spring-boot:run
```

Tests (from repo root after compile):

```powershell
java -cp "Server\target\classes;Server\target\test-classes" com.gridtactics.server.game.CardMatchTest
java -cp "Server\target\classes;Server\target\test-classes" com.gridtactics.server.sim.MotionStepTest
java -cp "Server\target\classes;Server\target\test-classes" com.gridtactics.server.game.MatchSimulatorTest
java -cp "Server\target\classes;Server\target\test-classes" com.gridtactics.server.game.MatchSimulator 1000
```

## Godot client

Open `Client/` in Godot. WebSocket: `ws://127.0.0.1:8080/ws`.
