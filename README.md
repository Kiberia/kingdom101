# kingdom101

Two-player card match to 101 damage. Shared deck, alternate turns, units run the field.

- Rules: [`shared/rules.md`](shared/rules.md)
- Protocol: [`shared/protocol.md`](shared/protocol.md)
- Handoff / build notes: [`handoff.md`](handoff.md)

## Layout

| Path | Role |
|------|------|
| `Client/` | Godot client |
| `Server/` | Java server (Maven wrapper inside) |
| `shared/` | Field, cards, protocol, rules |

## Server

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

## Client

Open `Client/` in Godot. WebSocket: `ws://127.0.0.1:8080/ws`.
