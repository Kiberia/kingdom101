# Client3

Dumb three.js client. It draws the authoritative match snapshot and sends play / draw intent. Cards, damage, and unit motion belong to the server (`shared/rules.md`, `shared/protocol.md`).

The court follows `references/battlefield.jpg`: green field, crimson gate on the left, azure gate on the right, magenta meter. Units are round-belly rank sprites in a T-pose-like bind pose (`public/units/rank-*.jpg`); the client recolors the red belly to the card color. Keep new art inside `references/STYLE.md`.

Socket: `ws://127.0.0.1:8080/ws` (STOMP `v12.stomp`), same path as the Godot client.

```powershell
cd Client3
npm install
npm run dev
```

`npm run build` writes the static web build to `Client3/dist`.

Before a match the field shows a style sample. **Против бота** starts a real match against the server bot. The local seat is always the left gate.
