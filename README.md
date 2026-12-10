# Horse Book

Ever tried to collect every horse coat, or breed the perfect horse, and lost track of who's who? Horse Book keeps it all in one place: every horse you own, its real stats, the coats you're still missing, your best breeding couples and where you left each horse.

It's a book you open in game, made for players who like collecting horses and breeding better ones. It's **100% client-side**: you only install it on your own game, nothing is needed on the server.

I love collecting horse coats, but it was always a bit of a pain to remember which horses I already had, and which ones would give me the best results for the foal I wanted. So I made this book.

**Available in English, French, Spanish, German and Chinese.**

![The book open on the cover](https://github.com/user-attachments/assets/6f5fc915-83a0-4a79-8940-968797dd52a5)

## What it does

**Collect every horse variant.** There are 35 horse coats (7 colors, 5 markings), and the Collection page shows which ones you have and which ones you're still missing. For each coat it also keeps your two best horses, which is basically your best breeding pair for that coat.

A coat gets a "New!" badge when you add it to your book for the first time, or when a new horse makes it into your top 2 for that coat. A coat turns shiny when your two best horses of that coat are good enough on average (96% by default, you can change it in the settings).

![The Collection page](https://github.com/user-attachments/assets/00db62e6-451b-4149-a9c7-dde9dc33ac3b)

**See the real stats.** In vanilla you never really know how fast a horse is. The book shows speed in blocks per second, jump height in blocks and health in hearts, plus a percentage so you can compare them quickly.

![A horse sheet with its real stats](https://github.com/user-attachments/assets/1ecc1ffa-947d-4f24-b4f3-cc225e7057be)

**Find your best couple.** In the Breeding page, pick the baby you want (horse, donkey, mule, llama or camel) and what you're after: better stats, a coat you don't have yet, or the best chance for the foal to beat its parents. The book goes through every couple you own and suggests the best one. You can also pick two parents yourself and see what their foals are likely to be.

![The Breeding page](https://github.com/user-attachments/assets/18d17047-e4de-44e5-b9e1-2be4d082e2c8)

**Other mounts count too.** Donkeys, mules, skeleton and zombie horses, camels, camel husks and the 4 llama colors have their own page. Some of their stats never change from one animal to another (a donkey's speed, for example), so those get a little lock icon and you don't waste time trying to breed them up.

![The Other mounts page](https://github.com/user-attachments/assets/b862b826-e925-404d-9c1f-4a69d20084ec)

**Find your horse again.** Click "Locate" and a marker leads you back to where you last saw it.

![The marker leading to a horse](https://github.com/user-attachments/assets/5042dfb4-0a6e-42b4-bf73-035e8b1a5983)

**Keep some stats about you.** Distance ridden, horses tamed, foals born, your favorite mount, your most common and rarest coats, that kind of thing.

![The Statistics page](https://github.com/user-attachments/assets/b602d21e-ea56-4e05-9a1a-ee0dc1be60bd)

**A small party when you complete things.** When you get every horse coat, then two of each, then all of them shiny, the book celebrates. Same thing for the other mounts.

**A guide to vanilla horses.** The first pages explain taming, food, breeding and how the stats work.

![A page of the guide](https://github.com/user-attachments/assets/b777e910-4865-444a-89cc-391a0d1fdad8)

## How to use it

1. Look at a horse (or ride it) and press **K** to add it to your book.
2. Press **J** to open the book. If you're riding, it opens straight on your mount's page.
3. Use the tabs on the side to move around: Collection, My horses, Breeding, Statistics, Archives, Settings.
4. Click any horse to see its page, rename it, write notes or locate it.

| Key | What it does |
|-----|--------------|
| K | Add the mount you're looking at or riding to your book |
| J | Open the book |

Both keys can be changed in Options → Controls. With [Mod Menu](https://modrinth.com/mod/modmenu) installed, you can also change the settings from the mod list.

## A few things worth knowing

- Nothing needs to be installed on the server. The mod only reads what your game already knows.
- You get one notebook per world or server. They're saved in `.minecraft/config/horse-book/notebooks/`.
- In the settings you can choose which stats count in the score, change the shiny threshold, and turn on automatic recording for foals and tamed horses.
- If a horse you spawned with `/summon` or a spawn egg has 26.5 hearts, that's a Minecraft bug (MC-178383), not the mod.

## Translations

| Language | In Minecraft's language menu |
|----------|------------------------------|
| English | English (US) |
| French | Français (France) |
| Spanish | Español (España) |
| German | Deutsch (Deutschland) |
| Chinese (Simplified) | 简体中文 (中国大陆) |

Most of these translations were done with translation tools, so some of them probably sound a bit off. If you speak one of these languages and spot something wrong, I'd really appreciate a fix: open an [issue](../../issues) or send a pull request. The files are in `src/main/resources/assets/horse-book/lang/`.

## Building it yourself

You'll need Java 25. Then run:

```
./gradlew build
```

The jar ends up in `build/libs/`.

## License

All rights reserved © 2026 Mr_Cookie_112. You can download the mod, play with it, read the code and show it in videos. Please don't copy, modify or re-upload it without asking first. Translation fixes are welcome, though. See [LICENSE](LICENSE) for the details.

NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT. Minecraft is a trademark of Mojang AB.
