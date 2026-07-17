# Slime Walls

MineClub-style **Slime Walls** (Hole in the Wall) for Paper **26.1.2+**. Dodge moving slime walls — last team standing ends the round; **most coins** wins the stats payout.

## Features

- Team or free-for-all modes (configurable)
- Walls built from **BlockDisplay** slime cubes (no armor stands)
- Custom wall patterns in `walls.yml` (`#` = solid, space = hole)
- Platform shrink + wall speed ramp with MineClub-style coin rewards
- Fully customizable `config.yml` (messages, pacing, visuals, rewards)
- Optional Vault entry fee + desk-redeemable arcade points (`points.yml`)

## Build

```bash
./gradlew build
```

Jar: `build/libs/SlimeWalls-1.0.0.jar`

Requires **JDK 25+**.

## Install

1. Drop the jar into `plugins/`
2. Restart (or load) on Paper 26.1.2+
3. Set up an arena (see below)

## Admin setup

`pos1` / `pos2` define the platform **volume** (opposite corners). Floor Y is the lower Y; ceiling Y is the upper Y (wall height).

```
/slimewallsadmin create main
/slimewallsadmin setlobby main
/slimewallsadmin setspectator main
/slimewallsadmin setpos1 main    # one corner of the platform volume
/slimewallsadmin setpos2 main    # opposite corner
```

## Player commands

```
/slimewalls join <arena>
/slimewalls leave
/slimewalls start
/slimewalls points
/slimewalls arenas
```

## How to play

1. Join an arena (default min 2 players).
2. After the countdown, walls of slime slide across the platform.
3. Crouch, jump, or sidestep through the holes — getting hit (or falling off) eliminates you.
4. Walls speed up and the platform shrinks over time.
5. Last team/player standing ends the round; coins are split per the MineClub formula.

## Config highlights

| Key | Purpose |
|-----|---------|
| `team-mode` / `team-size` | Team assignment |
| `wall-speed*` | Travel speed + ramp |
| `platform-shrink*` | Difficulty / floor break |
| `coins.*` | Fall / speed / shrink / survive rewards |
| `wall-display.*` | BlockDisplay material, scale, glow |
| `walls.yml` | Hole patterns + weights |

## Desk redemption

```
/slimewallsadmin redeem <player> <amount>
/slimewallsadmin givepoints|takepoints|setplayerpoints <player> <amount>
```
