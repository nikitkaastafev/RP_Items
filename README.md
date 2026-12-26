# RP-Items — NeoForge 1.21.1, Java 21

- **Билет Метро** (`rp_items:metro_ticket`) — Creative tab **RP-Items**.
- **Валидатор билетов** (`rp_items:ticket_validator`) — Creative tab **RP-Items**.
  - Right-click with an unused ticket: ticket becomes *used*, you get the gray `Пассажир` prefix
    (chat / name tag / tab list), a green `-1 поездка` message and the XP-pickup sound (only you).
  - Right-click again with any item, an empty hand or even a used ticket: the prefix is removed.
  - Right-click with an already-used ticket while you have no prefix: red
    `Этим билетом уже кто-то воспользовался`, nothing else happens.
  - First successful use grants the advancement **Приятной поездки! <3** (own "RP-Items" tab).
  - Removing the prefix sends a gray `Роль снята, хорошего дня!`.
  - Lamp (one pixel on the front, block state `lamp` = gray/green/red): gray by default, green for 2.5 s after a
    successful use, red for 2.5 s (plus an error sound for that player) after an already-used ticket.
  - A ticket is single-use. "Used" is a data component (`rp_items:used`) on that one item stack,
    so fresh tickets stay usable, and the state survives inventory moves, drops and relog.

The prefix is a scoreboard team (`tt_passenger`); if the player was already in a team it is restored on removal.
Block textures are placeholders: `assets/rp_items/textures/block/ticket_validator_{front,front_green,front_red,side,top}.png`.
- **Касса** (`rp_items:cash_register`) — empty-hand right-click: buy one ticket for 100 ₽.
- **Терминал** (`rp_items:terminal`) — the player who placed it Shift+right-clicks to become the seller, then
  sets the price or withdraws; others pay the price with a right-click.
- **Крафт**: валидатор и касса собираются из компонентов (провод, пластик, микросхема, экранчик, сердечники).

Requires **RP Tools 0.1.3+** on the server and the client.

## Build the jar
First put one RP Tools jar (0.1.3 or newer) into `libs/`.
Requires JDK 21 and internet access.

    ./gradlew build          # Windows: gradlew.bat build

Output: `build/libs/RP-Items-0.1.3.jar` → drop into `mods/`.
