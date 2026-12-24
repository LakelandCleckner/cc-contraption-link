# CC Contraption Link

Lets a ComputerCraft computer that rides a Create contraption know where it is, look at what is on board, and drive.

It is an add-on for CCCCC, the mod that keeps computers running while they move. Every riding computer gets a `contraption_link` peripheral on its top side.

## What it can do

- **Where am I:** position, speed, direction, and blocks up to 8 away
- **On board:** drills and saws with what they are breaking, storage contents and totals, tanks
- **Control:** a brake for any contraption, drills on and off, steady minecart speed, train information
- **Fixes for CCCCC:** the riding computer's position stays correct, and Contraption Controls set to "all" no longer shuts the computer down

## Requirements

| | |
|---|---|
| Minecraft | 1.21.1 |
| NeoForge | 21.1 or newer 21.1.x |
| Create | 6.0.8 or newer |
| CC: Tweaked | 1.116 or newer |
| CCCCC | 1.1.0 or newer, which needs Architectury API |
| Where | **server only** (also works in single player) |

Clients need CCCCC only to open the screen of a moving computer. They never need this add-on.

## Using it

1. Super Glue the computer to the contraption, with a wireless or ender modem on it to talk to your base.
2. Put your program in `startup.lua`. When the contraption stops and turns back into blocks, the computer reboots.
3. On a minecart the contraption may face backwards. Check `getRotation().facingName`: drills must face the way the cart moves.

```lua
local link = peripheral.find("contraption_link")
local p = link.getPosition()
print(p.blockX, p.blockY, p.blockZ)
link.setCartSpeed(3, "east")
```

[examples/drill.lua](examples/drill.lua) drives a mining cart, reports to base and stops when its storage is full. [examples/base.lua](examples/base.lua) is the other end.

## Functions

| Function | |
|---|---|
| `getInfo()` | everything at a glance |
| `getPosition()` | x, y, z, blockX, blockY, blockZ, dimension |
| `getVelocity()` | blocks per second |
| `getRotation()` | yaw and pitch for carts, angle and axis for bearings, `facingName` of the computer's front |
| `getController()` | what moves the contraption |
| `inspect(dx, dy, dz)` | the world block at that offset, up to 8 away |
| `getActors()`, `getMining()` | drills, saws and so on, and what they are breaking |
| `size()`, `list()`, `getItemDetail(slot)`, `getStorageSummary()` | storage on board |
| `tanks()` | fluids on board |
| `setStopped(on)`, `isStopped()`, `isBraking()` | the brake, for any kind of contraption |
| `setActorsActive(on[, itemId])`, `getDisabledActors()` | like Contraption Controls, but never turns off the computer |
| `setCartSpeed(speed[, direction])`, `getCartSpeed()` | minecarts, up to 8 blocks per second, 0 lets it coast |
| `getTrain()` | train information |

The speed set with `setCartSpeed` is forgotten after a server restart. The brake is kept.

## Building

You need Java 21 and an internet connection.

```
./gradlew build
```

On Windows use `gradlew.bat build`. The jar ends up in `build/libs/cc_contraption_link-1.0.0.jar`.

## Status

Minecart contraptions were tested on a test server: position, storage, drills, brake, driving and mining reports. Bearings, pistons, gantries and trains are written but not tested in the game yet.

## Credits

Made by [LakelandCleckner](https://github.com/LakelandCleckner).

This add-on stands on the work of:

- [CCCCC](https://modrinth.com/mod/ccccc_) by LaMalditaG, which makes computers run on contraptions in the first place
- [Create](https://modrinth.com/mod/create) by simibubi and the Create team
- [CC: Tweaked](https://modrinth.com/mod/cc-tweaked) by SquidDev and contributors, based on ComputerCraft by dan200
- [NeoForge](https://neoforged.net) by the NeoForged team

All of them belong to their authors. None of their code or files is included here, and this project is not affiliated with or endorsed by them.

## License

[MIT](LICENSE)
