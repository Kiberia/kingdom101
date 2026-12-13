# Client2 — Kingdom101 (Three.js)

Браузерный 3D-клиент: воксельные юниты 64³, анимация ходьбы, поле в духе Clash of Clans, правила Kingdom101 через существующий Java-сервер.

## Запуск

```bash
# терминал 1 — сервер
cd Server && ./mvnw -q spring-boot:run

# терминал 2 — клиент
cd Client2 && npm install && npm run dev
```

Откройте `http://127.0.0.1:5173`, нажмите **Играть с ботом**.

SockJS: `http://127.0.0.1:8080/wsjs` (в меню можно сменить URL; Vite проксирует `/wsjs` на 8080).
