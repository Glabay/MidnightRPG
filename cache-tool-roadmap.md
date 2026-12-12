# Cache tool roadmap: regions, tiles and the world map

The cache tool should let you view the whole world, and draw regions tile by tile from the tiles in the cache.

## Where things stand

- **Regions are data.** The game (`World`, `WorldGrid`) and the server (`ServerWorld`) both read the `regions` table,
  so a region added to the cache appears in the game with no code changes.
- **Every region is 96 × 114 tiles**, on a grid: walking off the east edge of `(x, y)` leads into `(x + 1, y)`.
  Nine regions form a 3 × 3 block from `(0, 0)` to `(2, 2)`; Tutorial Island sits apart at `(-9, -9)`.
- **A region is two pictures**, a ground map and an object map, kept in the `maps` table as PNGs. Each pixel's colour
  stands for one tile.
- **Which colour means which tile is kept in code, three times:**
  - the game's `TileColor` lists the colours;
  - the game's `TileLoader` gives each its picture, a cell of the first two sprite sheets or an image file in
    `src/main/resources/world/tiles`;
  - the server's `MapColors` says which are walkable, blocked, or an object.

  The `textures` table's `color_hex` is unused.
- **The tool's `RegionEditor`** is a form (name, map IDs, grid position, arrival tile). **`MapEditor`** shows a map's
  PNG and can replace it.

## Decisions

- Tile definitions live in a new `tiles` table in the cache, the one source for the tool, the game and the server.
- The region editor paints both layers, ground and objects.
- The swatch of pinned tiles is kept in the tool's own settings, not the cache.
- New regions are 96 × 114 and placed by grid position. New ground defaults to grass.
- Maps stay colour-per-pixel PNGs, so existing maps and how they load don't change.

## C1 – Tile definitions in the cache

**Size:** M.

- A `tiles` table: id, name, map colour (ARGB), layer (ground or object), walkable, and what it shows: a texture for
  ground, or an object id for objects.
- Filled from today's `TileColor`, `TileLoader` and `MapColors`, with a test that every colour in every map has a
  definition, and that the definitions agree with `MapColors` on what's walkable.
- The ground tiles drawn from image files (grass, stone path, wooden floor, farm plot, walls) are moved into the
  cache's sprites and textures, so every tile's picture comes from the cache.
- A **Tiles** editor in the tool: view, edit and add tiles, with a preview, refusing a colour already in use.

**Done when:** the cache describes every tile the maps use, and the tool can show and edit them.

**Progress:** done.
- The `tiles` table holds 56 tiles: 34 ground and 22 objects, filled from `TileColor`, `TileLoader` and `MapColors`.
- Orange and yellow tree stumps shared a colour, which the game reads as yellow, so there is one tile for it: the
  yellow stump. The orange stump (object 8) and the player-lit fire (object 21) have no tile, as no map paints them.
- The seven tile pictures kept as files (walls, wall tops, stone path, wooden floor, farm plot) are now sprites
  133–139. Each tile's picture is a texture: textures 28–61.
- The server's `TilesTableTest` checks three things against the real cache:
  - every tile means what its colour means in `MapColors`;
  - every colour the maps are painted with has a tile on that layer;
  - every tile's texture or object exists.
- The tool has a `tile` list and editor. A colour another tile uses is refused.
- `TileImages` cuts tile, texture and object pictures from the cache; the canvas and world map will use it too.

## C2 – Region canvas

**Size:** L.

- A region opens in a canvas drawn with the real textures: zoom, pan, and a grid.
- Paint the ground or object layer, with the other faded beneath.
- Tools: pencil, fill, rectangle, line, eyedropper; undo and redo.
- **Swatch:** pinned tiles kept in the tool's settings, beside a searchable list of every tile grouped by layer.
- Overlays: blocked tiles, the arrival tile (draggable), and NPC spawns.
- Saving writes both PNGs back into the cache.

**Done when:** a region can be repainted in the tool and the game shows the change.

**Progress:** done, and tried on screen: it draws correctly and zooms smoothly.
- **Opening it:** "Paint this region" in the region editor opens `RegionWindow`, with the `TilePalette` on the left,
  the `RegionCanvas` in the middle, the tools above and a status line below.
- **Painting:** a brush is a tile, or "Empty" to clear objects. Choosing one switches to its layer, and the other layer
  is drawn faded.
- **Tools:**

  | Tool | Key |
  | :--- | :--- |
  | Pencil | B |
  | Fill | G |
  | Rectangle | R |
  | Line | L |
  | Pick tile | I |
  | Arrival tile | A |

  A right click picks a tile with any tool.
- **Moving around:** the wheel zooms around the pointer; a middle drag, or Space and a left drag, moves.
- **Undo and redo:** Ctrl+Z and Ctrl+Y, 200 strokes deep.
- **Overlays:** grid, blocked tiles (the server's rule) and NPC spawns. The arrival tile is the green square.
- **The swatch** is kept in the user's Java `Preferences`, not the cache.
- **Saving** (Ctrl+S) writes both maps as PNGs and the arrival tile into the cache, and saves the whole cache. Closing
  with unsaved changes asks first, and nothing reaches the region until it is saved.
- **Tests:** the tool's first tests cover shapes, undo, the viewport, the draft's reading and writing, the swatch, and
  the blocked rule.

## C3 – New regions

**Size:** S.

- "New region": a name and a free grid position; makes a 96 × 114 grass ground map, an empty object map, and an
  arrival tile in the middle, then opens it in the canvas.
- "Delete region": removes it and its maps, refused while NPC spawns or other data still point at it.

**Done when:** a region made in the tool can be walked into in the game.

**Progress:** built; not yet walked into in the game.
- **Making one:** Add → Region, or a click on a free cell of the world map, opens `NewRegionDialog`. It suggests a free
  cell beside a connected region, nearest the middle, and names the neighbours the region will join.
- **What it makes:** `RegionPlanner` makes a 96 × 114 grass ground map, an empty object map and an arrival tile in
  the middle, then the region opens for painting.
- **Removing one** is allowed for the newest region only, as ids are list positions that NPC spawns and players' saves
  refer to. It is refused while NPC spawns point at the region, and for Tutorial Island and Highmoor, which the code
  names. Its maps go with it.
- **Players** saved in a removed region start on Tutorial Island; the server already did this.
- **Saving:** both making and removing stay in memory until the cache is saved.

## C4 – World map popup

**Size:** M.

- A window with every region in its grid place, drawn with real textures and named, with zoom and pan. Detail drops
  as you zoom out, so it stays smooth.
- Tutorial Island is shown as the separate island it is.
- Clicking a region opens it in the canvas; clicking an empty cell offers to make a region there.
- Borders where one side is walkable and the other blocked are marked, as players would meet an invisible wall.

**Done when:** the whole world can be viewed, and reached for editing, from one window.

**Progress:** done, and tried on screen: it draws correctly and moves smoothly at every zoom.
- **Opening it:** World → World map (Ctrl+M).
- **Layout:** `WorldLayout` puts connected regions in their grid places, with a ring of free cells around them.
  Regions that aren't connected, such as Tutorial Island, are shown in a column on the left.
- **Drawing:** zoomed out, each region is its `Overviews` picture, one pixel per tile in the tile picture's average
  colour. From 12 pixels a tile up, the tiles on screen are drawn with their pictures.
- **Using it:** drag to move, the wheel to zoom. Click a region to paint it; saving it refreshes the map. Click a
  free cell to make a region there.
- **Edges:** `EdgeCheck` marks in red each tile along a shared edge that is open on one side and blocked on the
  other. The toolbar counts them, and its tooltip lists them.

## C5 – The game and server read tiles from the cache

**Size:** M.

- `TileColor`, `TileLoader`'s list and `MapColors` give way to the `tiles` table.
- Tests show the server's walkable and blocked tiles, and the game's pictures, are the same as before for every
  existing map.

**Done when:** a tile added in the tool works in the game and on the server with no code change.

**Progress:** done in code; not yet tried in a running game.
- **Server:** `MapColors` is read from the `tiles` table when the world loads. The test server's cache has a `tiles`
  table for its four colours.
- **Game:** `TileLoader` registers each tile under its colour. Ground tiles get their texture and walkable or
  blocked; object tiles get their object. `TileColorRegistry` is keyed by the colour as a number.
- **Removed:** `TileColor`, the seven tile kinds nothing tested for (`GroundTile`, `WaterTile`, `WallTile`, `Tree`,
  `TreeStump`, `Bushes`, `MineableRock`), and the seven tile pictures the cache now holds.
- **Unchanged behaviour,** proved by fingerprints taken before and after the switch (temporary tests, not kept):
  - the server's walkable tiles and objects for every region;
  - the game's blocked flag, object and picture pixels for every colour.

  `ServerCollisionParityTest` still checks that the game and server agree.
- **The C1 test** that compared the table with the old list now checks that the server reads each tile as its kind,
  and that every ground pixel, and every object pixel that isn't empty, has a tile on its layer.

## Extras

- Copy and paste a selection, and keep stamps (a house, a pond) to place again.
- Export a region, or the world map, as a PNG.
- A minimap in the region canvas.

## Risks

- **Changing the cache** changes its checksums: every player's game downloads the changed tables on its next
  connection, which already works.
- **The `tiles` table is shared** by the server, the game and the tool. The C1 checks and the C5 tests keep them in
  agreement.
