# Questing

A cozy Paper plugin for **Minecraft 26.3**: never-ending little quests, like Dreamlight Duties.

Everyone always has **three quests**, such as *Chop 12 logs*, *Reel in 4 catches fishing* or *Bake a cake*. Finish one and you get a **random surprise item**, which can be almost anything in the game, from a pink tulip to a diamond. A new quest pops up in its place straight away. There are no cooldowns and no limits, so you can play at your own pace.

## Download

**[⬇ Questing.jar (latest build)](https://github.com/PorterK/Questing/releases/download/latest/Questing.jar)**

Drop it into your server's `plugins/` folder and restart. You need Paper 26.3 running on Java 25.

## Commands

| Command | What it does |
|---|---|
| `/quests` | Shows your three quests in chat. Click one to swap it for a new quest |
| `/quests on` | Shows your quests in a little list on the side of the screen |
| `/quests off` | Hides the list. Your quests still count while it's hidden |
| `/quests swap <1-3>` | Swaps just one quest for a new one. You can also click a quest in `/quests` |
| `/quests refresh` | Swaps all three of your quests for new ones. It only affects you |
| `/quests leaderboard` | Shows who has finished the most quests |
| `/quests help` | Shows the commands |
| `/quests reload` | Reloads `config.yml` (ops only) |

`/quest` and `/duties` work as well as `/quests`. Everyone can do quests (`questing.use`).

## The on-screen list

`/quests on` adds a small list on the right of your screen. Minecraft always puts this list on the right side, halfway down:

```
   ✿ Quests
⚒ Chop logs 4/12
≈ Go fishing 2/4
⚙ Bake a cake 0/1
★ 17 done
```

`/quests` shows the full details in chat, with progress bars.

The list is on for everyone until they type `/quests off`, so new players see straight away that quests are a thing. While you work on a quest, a small progress note also pops up above your hotbar. You can turn that off in the config.

## Quests

Each player gets their own random quests, so no two players have the same set. Your three quests are always different kinds of activity. There are 45 kinds of quest:

- **Fishing:** reel in catches. These count anything you fish up, so they work with FishEverything too.
- **Farming:** harvest wheat, carrots, potatoes, beetroots or any crop, and pick berries
- **Gathering:** pick pumpkins, melons and flowers, chop logs, mine coal, iron, copper or stone, and dig dirt or sand
- **Planting and building:** plant saplings, seeds and flowers, and place blocks
- **Animals:** breed animals (cows, sheep, pigs, chickens), shear sheep, and tame a new friend
- **Kitchen and crafting:** eat snacks, cook meals, smelt iron or glass, bake bread, cookies or a cake, and craft torches or anything else
- **Out and about:** trade with villagers, defeat monsters, take a stroll, and snuggle up in bed

Blocks you placed yourself don't count when you break them, so you can't farm a quest by placing and breaking the same block. Replanting a harvested crop does count. Progress in creative mode doesn't count, so creative building can't be used to farm free items.

## Rewards

Every finished quest gives one random item from the whole game, plus a little bit of experience. **Creative-only items are included**, so spawn eggs, spawners, the debug stick and the like can all turn up. The only things left out are barriers, bedrock, command blocks, air, and a few items that arrive blank and broken (empty written books and maps).

Some things come up more often than others:

| Kind | Roughly how often |
|---|---|
| Food | about 13% |
| Tools, weapons and armour | about 23% |
| Resources (diamonds, iron, gold, emeralds, copper, coal, redstone...) | about 17% |
| Everything else (blocks, decorations, spawn eggs...) | about 48% |

You can change these chances under `rewards.chances` in the config, and leave out any items you don't want with `rewards.excluded-items`.

Most items come as a small pile of 1 to 6. Tools, armour and treasures (diamonds, netherite, elytra and so on) come one at a time. Potions and tipped arrows get a random real effect, and enchanted books get a random enchantment.

Every 25th quest a player finishes gets a little announcement to the whole server.

## Configuration

`plugins/Questing/config.yml` sets the reward pile size, bonus XP, excluded items, whether new players see the sidebar straight away, progress messages, creative mode, announcements and worlds where quests don't count. Every setting is explained in the file.

## Building

```sh
./gradlew build    # needs JDK 25 → build/libs/Questing-<version>.jar
```

GitHub Actions builds every push and runs a self-test on a live Paper 26.3 server. The test checks that every quest's blocks and mobs exist, rolls thousands of rewards and checks the chances, plays through quests, draws the sidebar and saves and loads data. Pushes to `main` update the **latest** release. Pushing a tag like `v1.0.1` creates a versioned release.
