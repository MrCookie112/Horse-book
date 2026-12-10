# 📖 Horse Book

**A notebook for your horses and other mounts, right inside Minecraft.**

Horse Book is a **100% client-side** Fabric mod: it works in singleplayer and on **any server, even vanilla ones**, no server-side install needed. Look at a horse, press **K**, and it goes into your notebook. Press **J** to open the book.

[Capture : le livre ouvert sur la page « Ma collection », avec plusieurs robes trouvées]

---

## ✨ Features

### 🐴 The 35-coat collection
- Every horse coat in the game: **7 colors × 5 markings**, with their real names ("Chestnut, white spots"…).
- Cards flip over as you open the page, a **"New!"** badge shows fresh finds, and a coat **shines** when your two best horses of that coat are above your chosen threshold.
- Click a coat to see your two best horses of that coat, open their sheet or locate them.

[Capture : la page de la collection avec une carte brillante et un badge « Nouveau ! »]

### 🦙 Other mounts
- Donkeys, mules, skeleton horses, zombie horses, camels, camel husks and **the 4 llama colors**, in their own collection page.
- **Fixed stats are marked with a lock 🔒**: speed and jump for donkeys and mules, health and speed for skeleton and zombie horses, speed for llamas, everything for camels. A fixed stat is always 100% for its species.

[Capture : la page « Autres montures » avec les 4 lamas côte à côte]

### 📋 Horse sheets
- Speed (blocks/s), jump height (blocks) and health (hearts), each with a percentage of the best possible value and a gauge.
- An overall **score** (you choose which stats it counts) based on the real values, so every species can be compared fairly; **#1 / #2 ranking** per coat or species, comparison with your other best horses.
- Name, notes and favorites ❤.

[Capture : la fiche complète d'un cheval avec ses jauges]

### 🔍 My horses: search, filters and archives
- Search by name or notes, filter by species, color, marking or favorites, sort by score, speed, jump, health, distance, name or date.
- **Archives** for mounts you sold, gave away or lost, with a reason and a note. Dead mounts can be archived automatically. Restore them at any time.

[Capture : la liste « Mes chevaux » avec les filtres ouverts]

### 🧬 Breeding simulator
- Pick two parents and see what their foals will be like: average, range (90% of foals) and the chance to beat the better parent, for every stat.
- Only mounts that can actually breed are offered as parents.
- **Find the best couple** in one click, for the goal of your choice: best stats, a coat you don't have yet, or the best chance to beat the parents.

[Capture : la page d'élevage avec deux parents choisis]

### 📍 Locator
- Lost your horse? Click **Locate**: a beam and an on-screen marker guide you to its last known position.

### 📊 Statistics
- Distance ridden, mounts tamed, foals born, your most common and rarest coats, averages and champions for each stat.

### 🎒 In the horse inventory
- A small card next to the horse inventory shows its coat and stats, and lets you record it in one click.

[Capture : l'inventaire d'un cheval avec la petite carte du carnet à côté]

### 🎉 And more
- A short **guide** about horses, food and breeding, with clickable links.
- **Celebrations** when you complete collections (no spoilers!).
- Optional: automatically record foals and tamed mounts, automatically climb back on a wild horse that throws you off while taming it.
- Fully configurable in the book or through **Mod Menu**.
- Available in **English, French, Spanish, German and Chinese**.

---

## 📥 Installation

1. Install **[Fabric Loader](https://fabricmc.net/use/installer/)** for **Minecraft 26.3**.
2. Download **[Fabric API](https://modrinth.com/mod/fabric-api)** for 26.3.
3. Download **Horse Book** from the [Releases](../../releases) page.
4. Put both `.jar` files in your `.minecraft/mods` folder.
5. *(Optional)* Add **[Mod Menu](https://modrinth.com/mod/modmenu)** to change the settings from the mod list.

## ⌨️ Controls

| Key | Action |
|-----|--------|
| **J** | Open the notebook (while riding: opens your mount's sheet) |
| **K** | Record the mount you are looking at or riding |

Keys can be changed in *Options → Controls*.

## ❓ FAQ

**Does it work on servers?**
Yes. Horse Book only runs on your computer and only reads what your game already knows. It works on vanilla servers and does not need to be installed on the server.

**Where is my notebook saved?**
In `.minecraft/config/horse-book/notebooks/`, with one notebook per player and per world or server.

**Why does my summoned horse have 26.5 hearts?**
That is a Minecraft bug (MC-178383): horses spawned with `/summon` or spawn eggs can get 53 health points. Horses found in the wild or born from breeding are fine.

## 🛠️ Building from source

Requires **Java 25**.

```
./gradlew build
```

The mod jar is created in `build/libs/`.

## 📜 License

**All rights reserved** © 2026 Mr_Cookie_112. You can download and play with the mod, read the code and show it in videos. Copying, modifying or re-uploading it requires permission. See [LICENSE](LICENSE) for details.
