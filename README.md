# Wild Arts

Learn elemental moves from scrolls, equip four, and swap between them in a fight.
For Minecraft Java Edition 26.4.1 with Fabric and Fabric API. In multiplayer, the server and the players both need it.

## Playing

Find or craft a scroll, then use it to learn its move. In creative mode, they are in the Wild Arts tab.

| Key   | What it does                                |
| ----- | ------------------------------------------- |
| **V** | Use the selected move                       |
| **Z** | Swap to the next move                       |
| **K** | Choose your four moves (not during a fight) |

You can change the keys in Controls.

| Move          | What it does                                                               | Cooldown | Scroll recipe (any layout)                                |
| ------------- | -------------------------------------------------------------------------- | -------- | --------------------------------------------------------- |
| Tide Shuriken | Throws three water stars; soaks what it hits                               | 3 s      | paper, nautilus shell, 2 prismarine crystals, lapis block |
| Gale Dash     | Launches you where you look                                                | 4 s      | paper, breeze rod, 2 phantom membranes                    |
| Quake Stomp   | Hurts and pushes back nearby mobs; only works on the ground                | 8 s      | paper, diamond, 2 TNT, iron block                         |
| Cinder Burst  | Fires three shots in a row that set targets on fire; not underwater        | 5 s      | paper, 2 blaze rods, ghast tear                           |
| Rime Shard    | Throws an ice shard that shatters, slowing and frosting everything near it | 5 s      | paper, diamond, 2 blue ice                                |
| Arc Bolt      | Instantly zaps what you look at, then jumps to two more nearby             | 6 s      | paper, echo shard, 2 lightning rods                       |

## Stars

Use more scrolls of a move you know to give it stars, up to five. Mastering a move takes 31 scrolls, counting the one that teaches it.

| Star | Extra scrolls | What it gives                                       |
| ---- | ------------- | --------------------------------------------------- |
| 2    | 2             | 15% shorter cooldown                                |
| 3    | 4 more        | About 15 to 25% more damage; Gale Dash goes farther |
| 4    | 8 more        | 30% shorter cooldown in total                       |
| 5    | 16 more       | Something special                                   |

At five stars, Tide Shuriken throws five stars, Gale Dash goes much farther, Quake Stomp reaches 6.5 blocks instead of 4.5,
Cinder Burst fires five shots, Rime Shard slows a bigger area for longer, and Arc Bolt jumps to four more targets.

### Changing the costs

Edit `scrollsPerStar` in `config/wildarts.json`, then restart the game or server. The four numbers are the extra scrolls for
stars 2, 3, 4 and 5. On a server, the server's file is used for everyone. The game remembers how many scrolls each player used,
so changing the costs can give or take away stars.

## Combos

One move sets a target up, and a second one finishes the combo.

| Combo       | Moves                          | What it does                                                                                        |
| ----------- | ------------------------------ | --------------------------------------------------------------------------------------------------- |
| Surge       | Tide Shuriken, then Arc Bolt   | 50% more damage to soaked targets                                                                   |
| Deep Freeze | Tide Shuriken, then Rime Shard | Freezes soaked targets for 2 seconds. Players freeze for 1 second, then can't be frozen again for 5 |
| Shatter     | Rime Shard, then Quake Stomp   | 50% more damage to frosted targets                                                                  |
| Wildfire    | Cinder Burst, then Gale Dash   | Hurts burning targets within 7 blocks and spreads their fire                                        |

Water and rain soak targets too.

## Lucky effects

Some moves have a chance to do a little extra. Combos never depend on luck.

| Move        | Chance                         | What happens                                                                                                                  |
| ----------- | ------------------------------ | ----------------------------------------------------------------------------------------------------------------------------- |
| Arc Bolt    | 20% for each target            | Paralyzed: almost too slow to walk for 1 second. A player can't be paralyzed again for 5 seconds, or right after being frozen |
| Quake Stomp | 20% for each target            | Dazed: weaker melee attacks for 3 seconds                                                                                     |
| Rime Shard  | 50% on players, always on mobs | Slowed. On players it lasts half as long: 2 seconds, or 3 at five stars                                                       |

## Matchups

Strong moves do 50% more damage, and weak ones do half.

| Move          | Strong against                                       | Weak against                            |
| ------------- | ---------------------------------------------------- | --------------------------------------- |
| Tide Shuriken | blazes, magma cubes, endermen, striders, snow golems | water mobs                              |
| Quake Stomp   | skeletons, silverfish, endermites                    | slimes, magma cubes, ravagers           |
| Cinder Burst  | strays, spiders, polar bears, snow golems            | water mobs; no effect on fireproof mobs |
| Rime Shard    | blazes, magma cubes, striders, hoglins, ghasts       | strays, snow golems, polar bears        |
| Arc Bolt      | water mobs, iron and copper golems                   | creepers, breezes                       |

Data packs can add mobs from other mods to the lists in `data/wildarts/tags/entity_type`.

In the game, aim at a mob to see how your moves do against it. A move that would finish a combo glows.
The Guide button in the move menu (K) explains everything.

## Finding scrolls

Mobs drop the move that is most like how they fight, and only when a player kills them. Each level of Looting adds 1%.

| Scroll        | Chests                                                                | Mobs                                                                      |
| ------------- | --------------------------------------------------------------------- | ------------------------------------------------------------------------- |
| Tide Shuriken | shipwreck treasure 25%, big underwater ruins 20%, buried treasure 35% | drowned 3% (throws tridents)                                              |
| Gale Dash     | desert pyramid 15%, pillager outpost 25%, trial chamber corridors 15% | phantom 5% (swoops), breeze 10% (leaps on the wind)                       |
| Quake Stomp   | dungeon 20%, mineshaft 15%, stronghold corridors 20%                  | creeper 3% (blasts everything nearby), ravager 25% (roar pushes you back) |
| Cinder Burst  | nether fortress 20%, ruined portal 10%                                | blaze 5% (fires bursts of three)                                          |
| Rime Shard    | igloo 35%, ancient city ice box 25%, snowy village house 8%           | stray 5% (arrows slow you)                                                |
| Arc Bolt      | woodland mansion 25%, ancient city 15%, end city 15%                  | guardian 5%, elder guardian 50% (lock on and zap from far away)           |

The chances are listed in `ScrollLoot`.

## Building

Needs Java 25.

- `./gradlew build` makes the mod in `build/libs`.
- `./gradlew runClient` opens Minecraft with the mod.
- `./gradlew runClientGameTest runClientGameTest2 runClientGameTest3 runClientGameTest4 runClientGameTest5` plays through the mod in real Minecraft and checks it.
  The five parts open side by side to save time.
- `./gradlew runTestNormalWorld` tries every move in a normal world and puts pictures in `build/pictures`.
- `./gradlew runTestServer runTestAlice runTestBob` tests two players on a local server.
- `./gradlew runTestComboServer runTestComboAlice runTestComboBob` and `./gradlew runTestFreezeServer runTestFreezeAlice runTestFreezeBob` test combos between players.
  Each needs `eula.txt`, `server.properties`, `ops.json` and `whitelist.json` in its server folder
  (`testServer` on port 25599, `testComboServer` on 25600 and `testFreezeServer` on 25601, all in `build/run`),
  and `config/wildarts.json` there with `scrollsPerStar` set to `[1, 1, 1, 1]`.

## Adding a move

1. Make a class in `src/main/java/wildarts/move` that extends `Move`.
2. Add it to the list in `Moves`. Its scroll item is made for you.
3. Add its name, description, damage, scroll hint, `strong` and `resisted` mobs, and `level3` and `level5` bonuses to `lang/en_us.json`, plus a scroll name.
4. Add its art in `textures/gui/move` and `textures/item`, and copy another scroll's files in `items`, `models/item` and `recipe`.
5. Add where its scroll is found to `ScrollLoot`.
6. List the mobs it is strong and weak against in `data/wildarts/tags/entity_type`, and add any new combo to `Combo`.

## License

MIT. See [LICENSE](LICENSE).
