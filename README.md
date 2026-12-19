# Total Chaos (Fabric, Minecraft 1.21 / 1.21.1)

Explosions, screams, smoke, swamp ogres, plasma knights, dramatic brawlers, crunch chips,
throwable poop, and a Chaos Goblin who is rooting against you. The longer you live, the worse it gets.
Most people last well under a minute.

## What happens to you

Every few seconds the chaos director picks something awful. Difficulty ramps up by one level every
10 seconds (see the red CHAOS LEVEL bar). Events include:

| Event | What it does |
|---|---|
| EXPLOSIONS | Blasts all around you, camera shake |
| SCREAMS FROM THE DARK | Ghast / Enderman / goat / warden screams from every direction, plus darkness |
| SMOKE SCREEN | Thick smoke clouds that blind you |
| POOP BARRAGE | It rains poop (nauseating, stinky) |
| CRUNCH CHIP STORM | Chips fall from the sky. Eat them for a random buff... or debuff |
| POTION ROULETTE | Three random effects, good and bad |
| LIGHTNING | Strikes around you |
| CLUCK BOMBS | Glowing chickens fall from the sky and explode |
| FAKE-OUT | Creeper hiss... then a blast behind you |
| ORBITAL LAUNCH | Yeet into the sky (with slow falling, you're not a monster) |
| CHAOS HOP | Random teleport |
| INVENTORY SHUFFLE | Your inventory gets scrambled |
| SWAMP OGRES | Big green bruisers that stomp the ground |
| PLASMA KNIGHTS | Armoured skeletons with glowing blades that telekinetically shove you |
| DRAMATIC BRAWLERS | They pose, then unleash a punch barrage |
| TOTAL WAR | All three factions spawn and fight each other (and you) |
| DOUBLE TROUBLE | Two events at once |

## What you get to play with

- **G key: throw poop.** Infinite ammo. Rebind it in Controls under "Total Chaos".
- **Poop** item: right-click to throw. Splats, stinks, nauseates.
- **Crunch Chips**: very loud, random effect.
- **Plasma Blade**: strong sword. Right-click shoves everything in front of you away.
- **Spirit Fist**: right-click for a 36-hit punch barrage with a launching finisher.
- Mobs drop poop, chips, and (rarely) a Plasma Blade or Spirit Fist. `/chaos kit` gives you everything.

## Commands (work for everyone, no cheats needed)

- `/chaos on` / `/chaos off`
- `/chaos level <0.2-5>` — chaos multiplier (default 1.0; 0.5 is gentle, 3 is unreasonable)
- `/chaos calm` — reset the ramp-up
- `/chaos blocks on|off` — explosions destroy terrain (default OFF, so your world survives)
- `/chaos now` and `/chaos event <name>` — trigger events yourself (tab-complete the names)
- `/chaos kit` — free items

## Getting the .jar

I couldn't compile it where I wrote it (no access to the Minecraft/Fabric servers there), so build it yourself. Pick one:

1. **Easiest, nothing to install:** make a free GitHub repo, upload this folder, open the
   *Actions* tab. The `build` workflow runs automatically; download the **Artifacts** zip and use
   `total-chaos-1.0.0.jar` (not the `-sources` one).
2. **Locally:** install JDK 21, then run `./gradlew build` (Windows: `gradlew.bat build`).
   The jar appears in `build/libs/`.

## Installing

1. Install the [Fabric loader](https://fabricmc.net/use/installer/) for Minecraft **1.21.1** (1.21 also works).
2. Put **Fabric API** (any 1.21.1 build) and `total-chaos-1.0.0.jar` in your `mods` folder.
3. Create a **new world** or back up your old one first. Then start screaming.

## Notes

- Compiled against 1.21 official (Mojang) mappings; `fabric.mod.json` allows 1.21 – 1.21.1.
- Ogres, knights and brawlers are plain zombies and skeletons with gear, attributes and abilities,
  so no extra resource pack is needed.
- Public domain (CC0-1.0).
