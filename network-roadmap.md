# MidnightRPG – Network Roadmap

> Written: 2026-12-11
> Goal: turn the single-player client into a client of an authoritative game server, built on Netty, without
> losing anything that can be done today, and adding usernames, accounts and player chat.

---

## Contents

- [Where we start](#where-we-start)
- [Target architecture](#target-architecture)
- [Connection lifecycle](#connection-lifecycle)
- [Phases](#phases)
  - [N0 – Decisions and groundwork](#n0--decisions-and-groundwork)
  - [N1 – Extract the cache module and the standalone cache tool](#n1--extract-the-cache-module-and-the-standalone-cache-tool)
  - [N2 – Separate the game rules from the client](#n2--separate-the-game-rules-from-the-client)
  - [N3 – Server skeleton, protocol and handshake](#n3--server-skeleton-protocol-and-handshake)
  - [N4 – Cache validation and update](#n4--cache-validation-and-update)
  - [N5 – Accounts: register and login](#n5--accounts-register-and-login)
  - [N6 – The authoritative world](#n6--the-authoritative-world)
  - [N7 – Players, usernames and chat](#n7--players-usernames-and-chat)
  - [N8 – Hardening](#n8--hardening)
- [Packet catalogue (first draft)](#packet-catalogue-first-draft)
- [Server-side validation rules](#server-side-validation-rules)
- [Parity checklist](#parity-checklist)
- [Testing strategy](#testing-strategy)
- [Open decisions](#open-decisions)

---

## Where we start

| Area | Today | What it means for networking |
|------|-------|------------------------------|
| Modules | `MidnightRPG` (game) and `MidnightEngine` (a git submodule holding the engine **and** the cache **and** the JavaFX cache tool) | The cache and the tool must come out of the engine before a headless server can use the cache. |
| Cache access | `CacheReader` singleton (15 direct `getInstance()` calls in the game); it decodes images with AWT and returns engine `Texture`s. `NPCDefinition` imports the engine's `Direction`. | Split pure data (definitions, rows) from client-side decoding (images, animation frames). |
| Game loop | Engine `GameLoop` at 60 updates/s; game ticks are 36 updates (0.6 s), `GameTick`. | The server keeps the same clock, so timings stay identical. |
| Game rules | Combat, skilling, drops, shops, bank, tutorial and NPC behaviour run inside `GameScreen`, `Player`, `NPC` and friends, mixed with rendering and UI. | The largest job: these rules must run on the server without a window. |
| Movement | Free pixel movement from held keys, with hitbox collision against the tile map. | **Decided:** replace with tile-based, point-and-click movement on game ticks. The server paths and steps; the client only animates between tiles. |
| World | Ten regions from the cache; one region loaded around the player; NPC state per region. | Server keeps every occupied region live; clients only hear about the region they are in. |
| Saving | Local SQLite save (`saves/`), one profile, written by `SaveManager`. | Moves to the server; the client stores nothing about the player. |
| Identity | One hard-coded player name on a new game. | Replaced by accounts with unique usernames. |

---

## Target architecture

```
                 ┌────────────────────┐
                 │   midnight-cache   │  definitions, DatabaseManager, CacheManager,
                 │   (pure Java)      │  data-only CacheReader, CRC manifest
                 └─────────┬──────────┘
          ┌────────────────┼──────────────────────────┐
          │                │                          │
┌─────────▼────────┐ ┌─────▼──────────────┐ ┌─────────▼─────────┐
│ midnight-cache-  │ │  midnight-shared   │ │  MidnightEngine   │
│ tool (JavaFX)    │ │  protocol + rules  │ │  render, input,   │
│ standalone app   │ │  (no AWT, no FX)   │ │  window, audio    │
└──────────────────┘ └─────┬───────┬──────┘ └─────────┬─────────┘
                           │       │                  │
                 ┌─────────▼──┐  ┌─▼──────────────────▼─┐
                 │ midnight-  │  │ MidnightRPG (client) │
                 │ server     │  │ presentation + input │
                 │ (Netty)    │  │ + prediction (Netty) │
                 └────────────┘  └──────────────────────┘
```

| Module | Holds | Depends on |
|--------|-------|------------|
| `midnight-cache` | `cache.model.*`, `DatabaseManager`, `CacheManager`, a data-only `CacheReader`, the table CRC manifest | SQLite, SLF4J |
| `midnight-cache-tool` | `cache.Main`, `editors`, `pickers`, `EditorSettings` | `midnight-cache`, JavaFX |
| `midnight-shared` | Packet definitions and codecs; game rules both sides need: collision maps, movement step, combat formulas, item and skill rules, tick constants | `midnight-cache`, Netty (`netty-codec`, `netty-buffer`) |
| `midnight-server` | Netty server, sessions, accounts, world simulation, persistence | `midnight-shared`, `midnight-cache`, Netty |
| `MidnightEngine` | Rendering, camera, input, window, audio, scenes | (no cache any more) |
| `MidnightRPG` | The client: screens, HUDs, sprites, input, prediction, a Netty client | `MidnightEngine`, `midnight-shared`, `midnight-cache` |

The server is the source of truth. The client renders what the server says and sends what the player is trying to
do (intents). Movement is point-and-click on tiles, so the client never predicts: it sends the clicked tile and
smoothly animates each step the server confirms.

---

## Connection lifecycle

Every connection moves through these states in order; a packet that doesn't belong to the current state closes the
connection.

```
 Client                                             Server
   │ ── TCP connect (TLS) ───────────────────────────▶ │  state: HANDSHAKE
   │ ── Handshake(protocolVersion, clientBuild) ─────▶ │  wrong version → HandshakeRejected + close
   │ ◀────────────────────── HandshakeAccepted(nonce) ─ │  state: CACHE_CHECK
   │ ── CacheManifest(table → crc, rows) ────────────▶ │  compare with the server's manifest
   │ ◀──────────── CacheUpdatePlan(tables to replace) ─ │  state: CACHE_UPDATE (or straight to LOGIN)
   │ ◀────────────── CacheChunk(table, seq, bytes) … ── │  client shows progress on the loading screen
   │ ── CacheVerified(new manifest) ─────────────────▶ │  mismatch → resend or reject
   │ ◀──────────────────────────────── CacheReady ───── │  state: LOGIN
   │      (client loads the cache, shows the login page with Register)
   │ ── Register(username, password) / Login(…) ─────▶ │  validate, rate-limit, hash check
   │ ◀────────── LoginResult(ok | reason, playerId) ─── │  state: IN_GAME
   │ ◀─ WorldEnter(region, position, stats, items …) ── │  the session is open; the player is in the world
```

Notes:

- **Validation before authentication.** No credentials are accepted until the protocol version and the cache are
  verified, as asked.
- **Register** creates the account and logs straight in.
- **Timeouts.** Each pre-game state has a deadline (for example 30 s for HANDSHAKE and LOGIN, longer for
  CACHE_UPDATE while chunks are flowing).

---

## Phases

Sizes are rough: **S** about a day, **M** a few days, **L** a week or two, **XL** more than that.

### N0 – Decisions and groundwork

**Size:** S

- Settle the [open decisions](#open-decisions) below.
- Add Netty to the version catalogue, or to the build files: `io.netty:netty-all`, or just `netty-handler`,
  `netty-codec` and `netty-buffer`.
- Write a short protocol document: framing, opcodes and states. The packet catalogue below is the start of it.

**Done when** the module layout and the handful of open decisions are agreed.

### N1 – Extract the cache module and the standalone cache tool

**Size:** M · **Risk:** low · No change in behaviour.

1. Create `midnight-cache`. Move `cache.model.*`, `DatabaseManager` and `CacheManager` into it.
2. Split `CacheReader`:
   - `CacheReader` (in `midnight-cache`) returns definitions and raw sprite bytes only.
   - A client-side `CacheTextures` (or similar) in the engine or game decodes bytes into `BufferedImage`/`Texture`
     and caches them.
3. Remove `NPCDefinition`'s dependency on the engine's `Direction`, either by moving the frame lookup client-side or
   by moving `Direction` into `midnight-cache` or `midnight-shared`.
4. Create `midnight-cache-tool` with `Main`, `editors`, `pickers` and `EditorSettings`, plus its own `application`
   run task. The tool keeps working exactly as today, against `midnight_cache/cache.db`.
5. Drop JavaFX from `MidnightEngine`'s build and its `module-info`.
6. Replace the remaining `CacheReader.getInstance()` calls in the game with the `GameServices` path. The server
   will hold its own instance, so the singleton has to go eventually anyway.
7. Add the **table CRC manifest** to `midnight-cache` now, since it is pure data and easy to test: CRC32 over each
   table's rows in id order, in a canonical encoding.

**Done when:**
- The cache tool runs standalone with `./gradlew :midnight-cache-tool:run`.
- The game runs unchanged.
- The engine has no JavaFX or cache code.
- Every existing test passes, plus tests for the manifest.

### N2 – Separate the game rules from the client

**Size:** XL · **Risk:** high. This is where most of the work is. Do it in small steps, keeping the single-player
game working after each one.

The aim is a headless model of the game that the server can run and the client can draw.

1. **Collision maps.** A headless `CollisionMap` per region, built from the landscape and object PNGs' colours.
   `ImageIO` works headless, so no window is needed. Pathfinding on the server uses it.
2. **Tile-based, point-and-click movement** (decided):
   - Clicking the ground walks to that tile; clicking an NPC, object or ground item walks next to it, then
     interacts.
   - A shared BFS or A* pathfinder over the collision map, with 8 directions and no corner cutting, finds the route.
   - Walking takes one tile per game tick (0.6 s). Running at two tiles a tick can come later.
   - The entity's tile is the truth; the view slides the sprite between tiles over the tick.
   - Keyboard movement goes. The arrow keys could rotate or move the camera later.
   - NPC wandering and chasing step on tiles too.
   - This is done in single-player first. It removes the need for client prediction, which makes N6a much smaller.
3. **World state vs. view.** Split entities into a state part and a view part:
   - State: `PlayerState`, `NpcState`, `GroundItemState`, `ObjectState`, with positions, health, inventory, skills,
     combat target and timers.
   - View: sprites, animation and hitsplat rendering, on the client.
4. **Rules as services over state.** Move these rules so they act on state objects and never touch `GameScreen`:
   - combat (`Combat`, `CombatTimer`, damage formulas)
   - skilling actions (gathering, production, firemaking)
   - drops, shops (`Shop` is already pure), banking, the tutorial steps
   - dialogue flow, including actions like `open_bank` and `open_shop`
5. **Events out, not calls in.** The rules emit events such as "item added to slot 3", "NPC 12 took 4 damage" or
   "dialogue frame X". Single-player applies them locally; later the server turns them into packets.
6. **Ticks.** Keep 60 updates per second and 36-update game ticks. Everything timing-based already uses `GameTick`.

**Done when** the single-player game runs on the state and event layer, with `GameScreen` only drawing state and
forwarding input. The rules have unit tests that run without a window.

### N3 – Server skeleton, protocol and handshake

**Size:** L

- **`midnight-server`:**
  - A Netty `ServerBootstrap` (NIO or epoll), one boss and a few worker threads.
  - A single **game thread** running the 60 updates/s simulation. Netty threads never touch game state: they queue
    decoded packets per session, and the game thread drains each queue once per update.
- **`midnight-shared` protocol:**
  - Framing: `LengthFieldBasedFrameDecoder` (2-byte or 4-byte length), then a 1- or 2-byte opcode and the payload.
    Cap the maximum frame size; anything larger closes the connection.
  - Packets as Java records, `sealed interface ClientPacket` / `ServerPacket`, decoded through a registry keyed by
    opcode and handled with switch patterns.
  - One codec per packet with an encode/decode round-trip test (Netty's `EmbeddedChannel`).
- **Session state machine:** HANDSHAKE → CACHE_CHECK → CACHE_UPDATE → LOGIN → IN_GAME, with per-state timeouts
  (`IdleStateHandler`) and heartbeats while in game.
- **TLS:** Netty's `SslHandler` from the start, because passwords cross the wire. Use a self-signed certificate in
  development, trusted by the dev client.
- **Client:** a Netty `Bootstrap` in `MidnightRPG`. Packets from the server are queued and applied on the engine's
  update thread, never on a Netty thread.
- **Configuration:** host and port, and the server's TLS key path, all come from configuration. Nothing is
  hard-coded.

**Done when** the client connects, completes the handshake and gets a clear message for a wrong protocol version,
covered by an integration test that starts an in-process server.

### N4 – Cache validation and update

**Size:** M

- The server loads its cache read-only at start-up and computes its manifest once.
- The client sends its manifest. The server answers with the tables whose CRC or row count differs.
- **Changed tables are sent whole**, as rows in the canonical encoding, split into chunks of about 64 KB:
  - Compression is worth it for the sprite and map blobs: Netty's `JdkZlibEncoder`, or compress per chunk.
  - Sending rows rather than the raw `cache.db` file makes the comparison stable. SQLite file bytes change with page
    layout, even when the data doesn't.
- **The client writes the update into a copy of `cache.db`** in one transaction. It then recomputes the manifest,
  replies `CacheVerified`, and only after the server's `CacheReady` swaps the copy in. A failed or interrupted
  update never leaves a half-written cache.
- **The loading screen** shows "Checking cache…", "Updating N of M…" and "Loading…" before landing on the login
  page.
- **Server-only tables** are not sent and are left out of the client manifest. Candidates: `npc_drops`, `shops`
  stock, and `npc_spawns`, since the server tells clients what spawns.
- CRC32 is for spotting change, not for security. The TLS connection protects the transfer.

**Done when:**
- A client with an outdated or missing cache updates itself, restarts its cache load, and reaches the login page.
- A client with a current cache goes straight to login.

### N5 – Accounts: register and login

**Size:** M

- **Server `accounts` table:** id, username (unique, case-insensitive), password hash, salt, created_at,
  last_login, banned/muted flags.
- **Passwords:**
  - PBKDF2-HMAC-SHA256 from the JDK (`SecretKeyFactory`): a per-account random salt from `SecureRandom`, and a high
    iteration count (OWASP currently suggests about 600 000). Argon2id is stronger but needs a library.
  - Compare in constant time (`MessageDigest.isEqual`).
  - Passwords are never logged, stored or echoed back. Neither are hashes, salts or session tokens.
- **Usernames:** for example 1–12 characters, letters, digits, spaces and underscores, no leading or trailing space,
  and a reserved-name list. Display names are the usernames.
- **Abuse limits:**
  - Rate-limit attempts per connection and per IP.
  - Back off after repeated failures on one account.
  - One active session per account; a second login either kicks the first or is refused.
- **Client:**
  - The login page gets a **Register** option: username, password, confirm password.
  - Reasons from the server are shown plainly: taken name, invalid name, wrong password, already logged in.
- **Player data:** each account owns one character. The local `SaveManager` tables move to the server keyed by
  account id: profile, position and region, skills, backpack, equipment, bank, tutorial progress.

**Done when:**
- A new player registers, logs in and starts on Tutorial Island.
- A returning player logs in and lands where they saved.
- Wrong passwords and taken names are refused with clear messages.
- Credentials never appear in logs.

### N6 – The authoritative world

**Size:** XL. Ship it as slices, each playable before the next.

| Slice | Server does | Client does |
|-------|-------------|-------------|
| **6a Presence and movement** | Holds every logged-in player's tile. Paths to clicked tiles with the shared pathfinder and steps one tile per tick. Handles region edges (`EdgeCrossing`/`WorldGrid`). Sends each tick's steps for the player's region. | Sends the clicked tile or entity. Animates every entity, its own player included, between the tiles the server sends. Draws other players with their usernames. |
| **6b Items** | Owns backpack, equipment and ground items. Validates pick-up, drop, equip, unequip, use and item-on-item. Ground items are visible only to their dropper for a while, then to everyone in the region. | Sends item intents by slot and item id. Renders the server's inventory updates. |
| **6c NPCs and combat** | Runs NPC behaviour, combat, hits, death, drops and respawns for occupied regions. A region with nobody in it can pause. | Sends Attack/Talk-to/Trade/Bank intents. Draws NPCs, hitsplats and health bars from updates. |
| **6d Objects and skilling** | Runs gathering, production, firemaking, depletion and regrowth. These are shared by everyone in the region, so one player cutting a tree down cuts it for all. | Sends object option intents. Draws object changes. |
| **6e Bank and shops** | Bank per account. **Shop stock is shared by all players**, which is the classic behaviour. | Bank and shop screens become views over server state. Transfers become intents. |
| **6f Dialogue and tutorial** | Drives the dialogue session and runs its actions (`open_bank`, `open_shop`, `leave_tutorial`, …). Owns tutorial progress, locked zones and events. | Shows the frames and choices the server sends, and sends the choice made. |
| **6g Logout and death** | Enforces the combat logout timer and the 5-second cooldown. Saves on logout, on a timer, and on shutdown. Handles respawn in the home region. | Asks to log out and shows the server's answer. |

**Progress:** 6a is done. The server holds every player's tile, checks and steps their routes and crosses region
edges; the client still walks its own player, sends `WalkRoute` and `Place`, and moves to the server's tile when the
two disagree once both have stopped. Other players are drawn with their names but can't be clicked yet.

6b is done. The server keeps each account's backpack, equipment and bank, and sends them to the client as they
change. It checks drops, pick-ups, equipping and unequipping, and owns the ground items. An NPC kill is reported by
the client, and the server rolls the drop. Using items and item-on-item still run in the client's own rules, which
send what they took and gave as a numbered `ItemsChanged` claim. The server takes a claim only if what it takes is
there and what it gives fits; each `ContainerUpdate` names the last claim it includes. These claims, and reported
kills, go once the server runs those rules itself (6c to 6e).

6c is done. The server keeps each account's skills and health, and sends them as they change; it checks wear
requirements. It spawns every NPC from the cache and walks the wandering ones, but only in regions with a player in
them. The client makes its own NPCs from the server's `NpcUpdate`s and moves them where the server has them, so
talking, banking and trading still run in the client against those NPCs until 6e and 6f. Fights run on the server:
the client sends `Attack` and keeps walking its player into reach, and the server attacks in melee, with ammunition
or with the autocast spell and its runes. Hit NPCs fight back and chase, dead ones drop for their killer and respawn,
and the server awards combat experience. The server sends the hits and projectiles in a region, and other players'
health. Eating and drinking are server requests. When a player dies, the server restores their health and tells the
client, which still chooses the home region and places the player there; the server takes that place, as it does for
every `Place`. Gathering and production still run in the client, which claims the experience they give with a
numbered `ExperienceGained`. The server accepts a claim only if one action in the cache could give that much in
that skill.

6d is done. The server knows the objects each region's map puts on each tile, and keeps those that come and go:
trees and rocks that run out turn to their depleted form, or vanish, for everyone until they grow back, and fires
burn on empty tiles for up to five minutes. They change the server's collision map, and each player is sent how
their region differs from its map in an `ObjectUpdate`. Gathering, making, lighting fires and adding logs run on
the server: the client sends `ObjectOption`, `Light` or `Make`, still showing its own make menu, and the server
checks the level, tool, ingredients and room by the same shared rules, then runs the timed attempts. It rolls
success, changes the backpack, gives the experience and sends the messages. Walking, being placed, attacking or
leaving ends the action. What each player trains is sent in their `PlayerSync` and in other players', and drives
the icon and progress bar over their heads. The client hears what was gathered, made or lit through `SkillDone`, for
the tutorial, and steps the player off a fire they lit. All experience now comes from the server, so
`ExperienceGained` is gone. Item claims stay for item-on-item, shops and dialogue rewards, until 6e and 6f.

6e is done. Choosing Bank or Trade on an NPC, or a dialogue that opens one, sends `NpcOption`; once the server has
the player stopped within two tiles of that NPC, and the NPC has the option, it opens the window and says so in
`WindowOpened`. It closes it, with `WindowClosed`, when the player strays more than three tiles from the NPC, and the
client sends `CloseWindow` when the player closes it. While the bank is open the server carries out each
`BankTransfer` and `DepositBackpack`; while a shop is open, each `ShopTrade`, by the same shared `Shop` rules the
game used. Each shop has one stock on the server, for everyone, restocked every ten seconds. Shops stay a
server-only table, so the server sends the shop's name and kind when it opens and the whole stock, with each line's
usual amount, in a `ShopStock` whenever it changes; the client prices Value from that. Item claims are left for
item-on-item and dialogue rewards.

6f is done. The server keeps each account's tutorial progress in its own `tutorial` table. At an account's first
login it copies the progress from the game's save, the only place it was kept before. Gathering, making, lighting a
fire, a kill and opening the bank move it on, by the same shared `TutorialProgress` rules. It is stored as soon as it
moves, and sent to the game in a `TutorialUpdate`. The game only shows that progress and no longer moves it on
itself. Each step a player takes on Tutorial Island is checked against the areas their tutorial hasn't opened yet.
Talk-to is an `NpcOption` like Bank and Trade, with the same reach. The server picks the conversation: a guide's
briefing when the player's step waits on them, Pokey's or the banker's greeting, a guide's reminder of the task (an
`InfoShown`), or the spawn's own dialogue. It sends each line as a numbered `DialogueShown`. The game answers with
`DialogueContinue` or `DialogueChoose` for that number, so a click meant for one line can't move the next on.
`DialogueClosed` ends the conversation. The actions a conversation ends in run on the server: opening the bank or
shop, a briefing heard, and leaving the island, which finishes the tutorial and puts the player at Highmoor's
arrival point. The server checks every conversation when it starts. No conversation gives items, so item claims are
left for item-on-item.

6g is done. The server saves every player's items, skills, health and place once a minute, as they leave, and when it
shuts down. It keeps each account's region and tile in its own `places` table, copied from the game's save at the
account's first login. At login it puts the player there, or a new player at Tutorial Island's arrival point. `Place`
is gone: every `WalkRoute` names its region, and the server ignores one for a region the player has left. The game
follows the server's place with the fade it shows on any journey. A player who dies is sent home by the server,
Highmoor once their tutorial is done and the island before. Logging out is a request: the server answers `LoggedOut`,
or `LogoutRefused` with the seconds left while the player has hit or been hit in the last 5 seconds, to the tick. The
game saves before it asks, and leaves for the login screen only on the server's word. A player whose connection drops
in that time stays in the world until it runs out, and only then leaves and frees the account.

**Done when:** every row of the [parity checklist](#parity-checklist) works against the server, with two clients able
to see each other move, fight and gather in the same region.

### N7 – Players, usernames and chat

**Size:** M

- **Public chat:**
  - Region-local, so everyone in the same region sees it; it could later narrow to a radius.
  - Shown above the speaker for a few seconds and in the chat box.
- **Private messages** by username to any online player. They need a "player is offline" reply, and later perhaps
  a friends and ignore list.
- **Tutorial gate:**
  - Players still on Tutorial Island cannot send public chat or PMs.
  - Whether they can *receive* them is a decision below.
  - The server enforces this using the account's tutorial progress.
- **Limits:**
  - A maximum message length.
  - Rate limits: for example 1 message per second with a small burst.
  - A server-side mute flag.
  - A basic word filter later.
  - Messages are plain text; the client never interprets them as markup.
- The chat log on the server is kept only if there's a moderation need, and never alongside credentials.

**Done when:**
- Two players off the island can chat in a region and send each other PMs.
- A player on the island can't do either.
- Spamming is throttled.

**Progress:** the code for N7 is in; it waits on a playtest. Public chat (`PublicChat`, answered with
`PublicChatMessage`) reaches everyone in the speaker's region who has finished the tutorial, the speaker included.
Private messages (`PrivateMessage`) reach one player anywhere by name, matched as usernames are. The sender gets
`PrivateMessageSent`, and the recipient `PrivateMessageReceived`. A message to a player who is offline or still on the
tutorial gets the same "That player is offline." reply, so nobody can tell who is on the island. Players on the
tutorial can neither send nor receive. A message is at most 80 characters, with control and formatting characters
taken out. Each player gets a burst of three messages, then one a second, shared between public and private. The
`muted` flag on the account stops them sending. Nothing said is logged.

The chat box opens and closes from a drawn speech bubble left of the player's name, and takes typing only while open
and no prompt has the keyboard. Its tabs are All, Public, Private and System, and a dot on the button marks lines that
came while it was closed. Public chat also shows over the speaker's head for five seconds.

The friends list goes beyond the plan above. It holds up to 100 friends per account, in the server's `friends`
table, and is added to and cut with `AddFriend` and `RemoveFriend`. The server sends the whole list as a `FriendList`
whenever it or a friend's status changes. Status is one-way: adding someone shows whether they're online without
their adding you back, and a friend on the tutorial shows offline. A new tab beside the others shows the list,
online first and then A to Z, with a dot for status and a scroll bar. Clicking a name asks for a message to send,
its cross removes them, and "Add friend" asks for a name. The chat and friends icons are drawn in code until the
cache has sprites for them.

### N8 – Hardening

**Size:** L, ongoing.

- **Reconnect:** a short grace period after a dropped connection before the player is logged out. Players in
  combat stay in the world until the combat timer allows logout.
- **Graceful shutdown:** stop taking logins, save everyone, close sessions, then exit.
- **Protection:** per-session packet budgets, maximum frame size, slow-loris timeouts, and IP connection limits.
- **Observability:** sessions online, tick duration, packets in and out per second, and slow-tick warnings.
- **Load testing:** a headless bot client that logs in many accounts and walks around.
- **Versioning:** the protocol version in the handshake, and a client "please update" message.

**Progress:** each part is in; reconnecting and the bots wait on a playtest.

- **Reconnect:** a player whose connection drops without logging out stays in the world for 30 seconds, and until any
  fight they were in is over. Each login gives the game a one-time `ResumeToken`: a random 32-byte secret that is never
  logged or shown. The game holds it in memory. When the connection drops in play, the game goes back to the login
  screen with "Connection lost. Reconnecting...", connects again, and sends `Resume` with the token. The server saves
  the waiting character and loads it straight back, so the player carries on where they stood. The game keeps the
  save it just wrote, which is newer than the server's, and sends it on. Logging in with the password during the
  grace takes the character back the same way, instead of being refused as already logged in. Neither works while the
  character is still in a fight: the player is told how many seconds are left. Taking a character back isn't counted
  as a second login attempt.
- **Graceful shutdown:** the server stops listening, then tells every connection "The server is shutting down. Your
  progress has been saved." and closes it. A save the game had already sent is still kept, and everyone still in the
  world is saved, before the accounts database closes.
- **Protection:** a connection that sends more than 50 packets in a 0.6-second tick is disconnected with a reason, and
  nothing more it sends is queued. Each address may have 4 connections open at once and try 10 logins a minute; both
  are settings in `server.properties` (`connections.perAddress`, `login.attemptsPerMinute`). A connection past the
  limit is closed before any TLS work. The frame size limit, the deadlines for each stage before login, the idle
  timeout, and Netty's 10-second TLS handshake timeout were already in place.
- **Observability:** once a minute the server logs how many players are in the game and connected, the average and
  slowest game update, and packets in and out a second. Any update over 100 ms is warned of.
- **Load testing:** the `midnight-bots` module logs bots in, named `bot1`, `bot2` and so on. It reads the server's
  address and certificate from `config/client.properties`, and computes its cache checksums from
  `midnight_cache/cache.db`. The bots' password comes from the `MIDNIGHT_BOT_PASSWORD` environment variable, never the
  code. Each bot registers, or logs in if it already exists, then walks to a nearby tile every three seconds. A summary
  is logged every ten seconds. Run it with `gradlew :midnight-bots:run --args="50"`, after raising the server's
  per-address limits for this machine.
- **Versioning:** the handshake already turns away a game on another protocol version, telling an older game to
  update. The version stays at 1 until the first public release, and is raised with every packet change after that.

---

## Packet catalogue (first draft)

Opcodes are assigned once the list settles; names are shown here.

**Client → server**

| Packet | State | Fields |
|--------|-------|--------|
| `Handshake` | HANDSHAKE | protocolVersion, clientBuild |
| `CacheManifest` | CACHE_CHECK | list of (table, crc, rowCount) |
| `CacheVerified` | CACHE_UPDATE | list of (table, crc, rowCount) |
| `Register` / `Login` | LOGIN | username, password |
| `WalkTo` | IN_GAME | destination tile (and whether running, later) |
| `EntityOption` | IN_GAME | entity kind (NPC, object, ground item, player), entity id, option index |
| `ItemOption` | IN_GAME | container (backpack, equipment, bank, shop), slot, item id, option index, amount |
| `ItemOnItem` / `ItemOnObject` | IN_GAME | slots, ids |
| `DialogueChoice` | IN_GAME | frame id, choice index |
| `AmountEntered` | IN_GAME | prompt id, amount |
| `PublicChat` | IN_GAME | text |
| `PrivateMessage` | IN_GAME | recipient username, text |
| `LogoutRequest` | IN_GAME | |
| `Heartbeat` | any | |

**Server → client**

| Packet | Fields |
|--------|--------|
| `HandshakeAccepted` / `HandshakeRejected` | reason |
| `CacheUpdatePlan`, `CacheChunk`, `CacheReady` | tables, sequence, bytes |
| `LoginResult` | ok or reason, player id |
| `WorldEnter` | region id, position, skills, containers, tutorial progress |
| `RegionChange` | region id, position |
| `PlayerSync` | per tick: own steps; other players added, stepped or removed, with usernames |
| `NpcSync` | NPCs added, moved, removed, hit or died |
| `ObjectUpdate` | tile, object id or depleted |
| `GroundItemUpdate` | added or removed |
| `ContainerUpdate` | container, changed slots |
| `SkillUpdate` | skill, level, xp |
| `Hitsplat` / `HealthUpdate` | entity, amount |
| `DialogueFrame` / `DialogueClose` | frame data, choices |
| `OpenInterface` / `CloseInterface` | bank, shop (with stock), amount prompt |
| `GameMessage` | text (the "You can't…" lines) |
| `PublicChatMessage` | speaker, text |
| `PrivateMessageReceived` | sender, text |
| `LogoutResult` | ok, or seconds left on the combat timer |

---

## Server-side validation rules

The server re-checks every intent against its own state and the cache. The client's view is never trusted.

| Action | Checks |
|--------|--------|
| Any intent | Logged in; in the right state; within the packet budget; ids in range; the referenced entity exists in the player's region |
| Walk | The route the client worked out, from a start tile; each step is checked against the server's collision map as it is taken, one a tick, and a step it doesn't allow stops the player. A start the server isn't on yet is walked to first. At most 512 steps. Objects that come and go, such as fires, block their tiles. On Tutorial Island, no step goes into an area the player's tutorial hasn't opened |
| Pick up | The ground item exists, is visible to this player, and is within reach once they stop walking; the backpack has room (`Inventory.roomFor`) |
| Drop | The slot holds that item id; the item is droppable; the item is created at the server's position for the player |
| Equip | The slot holds the item; the cache says it is equippable in that equipment slot; the server's levels meet the wear requirements |
| Item claim (interim) | Everything claimed as taken is in that container and everything given fits; otherwise nothing changes and the container is sent again. Goes once the server runs the rules that make claims: only item-on-item still does |
| Eat / drink | The slot holds that item id and the cache gives it a heal amount; healing stops at the Hitpoints level |
| Item option | The option exists in the cache's backpack actions for that item |
| Attack | The NPC is alive in the player's region; the server attacks only while it is in reach, on the weapon's timer. A bow needs ammunition in the quiver, and a spell needs its Magic level and runes |
| Talk-to / Trade / Bank | The NPC is alive in the player's region and has that option in its cache actions; once the player has stopped, they are within two tiles of it. Trade needs a shop the NPC runs. Talk-to starts the conversation the server picks |
| Object option | The object is at that tile in the server's region now, with its top-left there; Add-logs needs a fire burning there, and any other option an object the cache says can be gathered. The skill level, the best tool carried or worn, and room for what it gives come from the cache. The player must stay within two tiles of it, and it must still be there |
| Light | The slot holds those logs and the cache says they burn; the Firemaking level and a lighting tool are there; nothing stands on the player's tile, not even a rock or tree that ran out. The player must stay on that tile |
| Make | The recipe exists; one made at an object names that object's tile, and the object is there; one made anywhere names none. Level, tool and ingredients are checked before every attempt |
| Shop buy / sell | The shop is open for this player, who stays within three tiles of the keeper; the stock slot or backpack slot holds that item; prices and stock are the server's; coins, room and what the shop buys are checked by the shared `Shop` |
| Bank transfer | The bank is open for this player, who stays within three tiles of the banker; the bank or backpack slot holds that item; amounts are clamped to what is there and to the room for it |
| Dialogue choice | The click names the line the server last sent this player, and a choice is one that line offers; actions run only as the server's own conversation reaches them |
| Chat / PM | The sender has finished the tutorial and isn't muted; at most 80 characters once control and formatting characters are taken out; a burst of three, then one a second; a PM's recipient is online and off the tutorial, or the sender is told they're offline |
| Friends | At most 100; not yourself, not twice; the name belongs to an account |
| Logout | Not in combat and not within 5 seconds of it; a player whose connection drops in that time stays in the world until it runs out |
| Region change | Only through an edge crossing or a server-run action: login, Pokey's boat or a respawn. The client never places the player, and a walk for another region than the server's is ignored |

---

## Parity checklist

Everything that works in single-player today must still work against the server:

- [ ] New player starts on Tutorial Island with the starter pack and coins
- [ ] Guided tutorial: steps, guide briefings, locked zones, objective panel, arrow
- [ ] Movement and collision; region edge travel; Pokey's boat to Highmoor
- [ ] Woodcutting, mining, fishing, cooking, firemaking, smithing, fletching, crafting, spinning
- [ ] Combat: melee, ranged (ammo), magic (runes); hitsplats; death and respawn in the home region
- [ ] NPC drops, ground items, pick-up and drop
- [ ] Equipment with wear requirements
- [ ] Bank: deposit and withdraw 1, 5, 10, X and All; 500 stacks
- [ ] Shops: buy and sell, specialist vs. general stores, restocking
- [ ] Dialogues with choices and actions
- [ ] Settings: save and logout; no logout in combat or within 5 seconds of it
- [ ] Saving and loading the player (now server-side)

New with networking:

- [ ] Accounts with register and login; unique usernames
- [ ] Seeing other players and their names
- [ ] Public chat and private messages, once off Tutorial Island

---

## Testing strategy

- **Codecs:** an encode/decode round-trip for every packet using Netty's `EmbeddedChannel`, plus malformed and
  oversized frames.
- **Session state machine:** out-of-order packets close the connection; timeouts fire.
- **Rules:** headless unit tests on the state layer (N2). Most existing tests move there unchanged.
- **Cache sync:**
  - The manifest is stable across a save and reload.
  - Changed, added and removed tables are detected.
  - An interrupted update leaves the old cache intact.
- **Accounts:**
  - Hash and verify.
  - Wrong password, taken or invalid names, and rate limiting.
  - A test that greps captured logs for the test password.
- **Integration:**
  - An in-process server on a random port, with a headless test client that runs the whole lifecycle from
    handshake to `WorldEnter`.
  - Two test clients see each other, and chat reaches the right one.
- **Load:** the bots in `midnight-bots`, tested against an in-process server; a large run waits on a playtest.

---

## Open decisions

Each has a recommendation; none blocks N1.

1. **Where the new modules live.** *Decided:* `midnight-cache`, `midnight-cache-tool`, `midnight-shared` and
   `midnight-server` are modules of this repository. The engine submodule becomes a pure engine.
2. **Movement model.** *Decided:* tile-based, point-and-click movement on game ticks, as described in N2.
3. **Offline play.**
   - *Recommendation:* online-only first.
   - Later, if wanted, the client can start an in-process server on localhost for offline play, reusing everything.
4. **Server database.**
   - *Recommendation:* SQLite for accounts and players to start, the same as the cache and today's saves, behind
     a small repository interface.
   - Move to PostgreSQL when concurrency or hosting calls for it.
5. **Chat scope and the tutorial gate.**
   - *Recommendation:* public chat is region-local; PMs reach any online player.
   - Island players can neither send nor receive, so they're shielded from spam until they reach the mainland.
6. **Shared shop stock.**
   - *Recommendation:* yes, shared by everyone, as classic shops are.
   - The alternative is per-player stock.
7. **Ground item visibility.**
   - *Recommendation:* the dropper sees an item alone for 60 seconds, then everyone in the region does, then it
     disappears.
8. **Existing local saves.** *Decided:* no migration; accounts start fresh.
