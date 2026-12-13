# Zunda Alert

A client-side mod for **Minecraft 1.7.10 Forge** where Zundamon warns you about danger and on-screen enemies.

## Features

- An on-screen Zundamon who changes face and pose with the situation, and blinks while idle
- Japanese voice lines with typed-out subtitles (한국어, English, 日本語, 简体中文)
- Warning text in the top-left corner and chat alerts

| Alert | Condition |
|---|---|
| Health | 30% of max health or lower |
| Lava, fire, air, falling | Touching lava, on fire, running out of air, falling more than 4 blocks |
| Hunger | Food level 6 or lower |
| Durability | Worn armor or held tool at 10% or lower |
| Arrows | 5 or fewer while holding a bow |
| Effect ending | Speed, Strength, Fire Resistance, Regeneration or Resistance with 10 seconds or less left |
| Enemy (single-player only) | A visible hostile mob on screen within 32 m |
| Creeper (single-player only) | About to explode within 8 m |

Alerts are turned off in Creative mode.

## Fair play

Other players are never detected. In multiplayer (including a world opened to LAN), the mod only reports your own status.
Server rules differ, so check them before using it.

## Installation

1. Install Forge for Minecraft 1.7.10.
2. Put `zundaalert-1.0.jar` into your `mods` folder.

## Settings

Press **F9** in game to drag Zundamon to a new position and to change the mod's language.
Right click resets the position and ESC saves. Settings are stored in `config/dangeralert.cfg`.

## Building

Requires JDK 8 and Gradle 4.4.1.

```
gradle setupCiWorkspace build
```

The jar is written to `build/libs`.

## Credits

- Sprites: [坂本アヒル (Sakamoto Ahiru)](https://www.pixiv.net/users/12147115)
- Voice: Voiceger (Zundamon)
- Fonts: Jua, M PLUS Rounded 1c, ZCOOL KuaiLe (SIL Open Font License)

Use of the Zundamon character follows the [official guidelines](https://zunko.jp/guideline.html).
Sprites, voices and fonts remain under their original authors' terms.
