# Midnight RPG

A 2D tile-based online role-playing game in Java 25. A server keeps the world and every player's progress, and the
game connects to it over TLS. Players start on Tutorial Island, then move on to Highmoor, where they can skill,
fight, use shops and the bank, chat, and keep a friends list.

## Modules

| Module | What it is |
| :--- | :--- |
| *(root)* | The game itself: rendering, input and UI, talking to the server |
| `MidnightEngine` | The 2D engine the game is built on: window, game loop, input, UI components |
| `midnight-shared` | The network protocol both sides speak: every packet and how it's encoded |
| `midnight-server` | The game server: logins, the world, combat, items, chat; accounts kept in SQLite |
| `midnight-cache` | Reads the game's data from `midnight_cache/cache.db`: items, NPCs, maps, sprites |
| `midnight-cache-tool` | A JavaFX tool for editing the cache |
| `midnight-bots` | Load-testing bots that log many accounts in and walk them around |

`network-roadmap.md` describes how the game was moved onto the server, and the checks the server makes.

## What you need

- **Java 25** (a JDK to build; a JDK or JRE to play). Gradle isn't needed: use the wrapper, `gradlew.bat` on Windows
  or `./gradlew` elsewhere. The commands below are written as `gradlew`.
- **Friends** who only play need Java 25 and the game's jar, nothing else.

## Running it on your own machine

### 1. Make a certificate (once)

The game and server talk over TLS, so the server needs a certificate and its key. For playing on one machine, a
self-signed one will do:

```
gradlew :midnight-server:devCertificate
```

It writes `config/tls/dev-cert.pem` and `config/tls/dev-key.pem`, kept out of git. **Never commit or share the key**
(`dev-key.pem`). If friends will connect too, make it with your address instead: see
[Playing with friends](#playing-with-friends).

The task won't replace a certificate that's already there, as games that trust the old one would be locked out. To
make a new one, delete `config/tls` first.

### 2. Start the server

```
gradlew :midnight-server:run
```

It reads `config/server.properties` and is ready when it logs `Listening on <host>:43594`. The accounts database
(`data/accounts.db`) is made on first start. Every player's progress is saved each minute, and when they log out.

**To stop it**, press **Ctrl+C** in its window. Everyone still playing is told the server is shutting down and is
saved before it exits. Closing the window or killing the process skips that; progress since the last minute's save
is lost.

### 3. Start the game

In another window:

```
gradlew :run
```

Note the colon: `gradlew run` on its own would start every module's `run` task, the server and bots included.
You can also run `src/main/java/dev/midnightcoder/Main.java` from your IDE, with the project folder as the working
directory.

The game reads `config/client.properties`, which points at `127.0.0.1`, registers or logs you in, and keeps your
saves in `saves/`. To play two characters on one machine, give the second game its own saves folder:

```
gradlew :run -Psaves=./saves/second
```

## Playing with friends

You run the server and play locally as above, while friends connect to your public IP from their own computers.

```
 your game ──► 127.0.0.1:43594 ─┐
                                ├──► server listening on 0.0.0.0:43594
 friends ──► <public IP>:43594 ─┘     (through your router's port forward)
```

### 1. Let the server listen on every address

In `config/server.properties`:

```
host=0.0.0.0
```

The server then takes connections from this machine and from the internet on the same port. It can't listen on your
public IP itself: that address belongs to your router, not your PC.

### 2. Make a certificate that covers your public IP

The game checks that the server's certificate names the address it connected to. The certificate must name both
`127.0.0.1` (for you) and your public IP (for friends):

```
gradlew :midnight-server:devCertificate -PserverHost=<your public IP>
```

It always covers `localhost` and `127.0.0.1`, plus the address you give. Delete `config/tls` first if a certificate
is already there. Your IP is only passed on the command line, so it's never written into the repository.

### 3. Build the game for your friends

```
gradlew clientJar -PserverHost=<your public IP>
```

This makes **`build/beta/Midnight RPG (Beta).jar`**: the game, everything it needs, your address and the server's
certificate (never its key), all in one file. Add `-PserverPort=<port>` if you don't use 43594. Build it again
whenever you make a new certificate, as the jar carries a copy.

### 4. Open the way in

- **Router:** forward TCP port **43594** to this PC's local address (such as `192.168.1.20`). Your router's admin
  page has a "port forwarding" or "virtual server" section.
- **Windows Firewall:** allow Java when it asks the first time the server starts, or add an inbound rule for TCP 43594.

### 5. Play

1. Start the server: `gradlew :midnight-server:run`.
2. Start your own game: `gradlew :run`. It connects to `127.0.0.1` as before.
3. Send friends the jar. They install Java 25, then double-click it or run:

   ```
   java -jar "Midnight RPG (Beta).jar"
   ```

   On first start the game downloads its data from your server. Its data and saves are kept in the folder it's run
   from, so keep the jar in a folder of its own.

### Things to know

- **When your public IP changes**, friends can't connect until you repeat steps 2 and 3 and send the new jar. Your
  own game keeps working. A dynamic DNS name (such as one from DuckDNS or No-IP) that follows your IP avoids this:
  pass the name instead of the IP to both commands.
- **Testing the friends' jar on your own PC** goes out to your public IP and back, which many routers don't allow.
  It may fail at home and still work for your friends.
- **A friend can point the jar elsewhere** with a `config/client.properties` beside it, which overrides the built-in
  settings. Its `server.trustedCertificate` must name a certificate file next to it.
- **Limits per address:** each address may have 4 connections open and try 10 logins a minute. Friends on one
  network share an address. Raise `connections.perAddress` and `login.attemptsPerMinute` in
  `config/server.properties` if needed.
- **One login per account:** an account can be logged in once at a time. If a connection drops, the character stays
  in the world for 30 seconds and the game reconnects on its own.

## Load testing

With the server running, and its per-address limits raised for this machine:

```
set MIDNIGHT_BOT_PASSWORD=<a password for the bot accounts>
gradlew :midnight-bots:run --args="50"
```

On Linux or macOS, use `export` instead of `set`. The bots, named `bot1`, `bot2` and so on, register (or log in on
later runs), walk around Tutorial Island, and report every ten seconds. The server logs its own summary each minute.

## Tests

```
gradlew test
```

Runs every module's tests, including ones that start a real server on a random port.

## Troubleshooting

| What you see | What to do |
| :--- | :--- |
| `Can't load the server's certificate` in the game, or the server won't start, naming `dev-cert.pem` | Make the certificate: step 1 above, or step 2 of Playing with friends. |
| The server says `Cannot assign requested address` | `host` in `config/server.properties` names an address this PC doesn't have. Use `0.0.0.0`. |
| Friends get "couldn't connect" or time out | Check the port forward and the firewall, and that the jar was built with your current public IP. |
| Friends connect but the game refuses the server's certificate | The certificate doesn't name the address they connected to. Remake it with that address (step 2), rebuild the jar (step 3), and restart the server. |
| "That account is already logged in." | The account is in the game elsewhere, or its character is still waiting after a dropped connection; try again in 30 seconds. |
| "Too many login attempts." | Ten logins a minute from one address; wait a minute, or raise `login.attemptsPerMinute`. |
