# Nether May Squake

ULTRAKILL style arms **and** movement for Minecraft **1.21.1** on **NeoForge**, in one jar.

This is the merge of two mods: **ULTRA Arms** (the parry, the Feedbacker, the Knuckleblaster and the
Whiplash) and **UltraMovement** (dash, slide, wall jump, slam, blood healing). Both halves keep their
own code, settings and resource namespace, but they load as one mod, share one config file and share
one settings screen.

## Controls

| Action | Key |
| --- | --- |
| Punch / Parry | `G` |
| Feedbacker Punch | `F` |
| Knuckleblaster Punch | `B` |
| Swap Arm | `V` |
| Whiplash | `H` |
| Dash | `Left Alt` |
| Slide | Hold crouch while moving on the ground |
| Slam | Hold crouch in the air |
| Wall jump | Jump while touching a wall in the air |
| Wall slide | Hold into a wall while falling |
| Slide jump | Jump while sliding |
| Slam jump | Jump right after landing a slam |

All keys are rebindable in Controls.

## Arms and parry

Parry incoming projectiles and melee attacks by throwing your offhand out (works with an empty
offhand). Every mob projectile is telegraphed by a parryable icon and a cue sound at the shooter's eye
height right before it is fired.

The Feedbacker and the Knuckleblaster are both here: swap between them or give each arm its own
punch key. The Knuckleblaster hits for less and knocks a raised shield open; hold the punch for 0.7s
and its fist stays out, then blasts a shockwave that throws projectiles back before the arm reloads.
Each arm keeps its own cooldown, so punching with the other arm cancels the wait.

The Whiplash throws a spear that latches onto what it hits and reels you in, or reels the catch to
you.

## Movement

- **Dash** — 3 charges, refilled one at a time. Freezes all vertical movement and dashes in your
  movement direction. Damage is ignored for 0.2 seconds from the moment of the dash.
- **Slide** — keeps a constant speed until you release crouch or hit a wall, and carries off ledges.
- **Wall jump** — up to 3 times before touching the ground.
- **Slam** — hold crouch in the air to fall fast; the longer the slam, the higher the jump after
  landing. Wall jumping during a slam multiplies the stored height.
- **Survival** — hunger is removed, fall damage is disabled, natural regeneration is disabled, and
  damaging a mob at melee range heals you for a share of the damage dealt.
- **Water** — water has no hold on you: no swimming, no buoyancy, no slow-down, and no drowning.
  It behaves like ordinary air with a lighter pull, so dashes, slides and jumps all work in it, and
  a slide skips across the surface instead of sinking. Jumping works on the bottom and in open
  water alike.

## Config

One file, both halves, in sections:

`config/nethermaysquake-common.toml`

| Section | What it holds |
| --- | --- |
| `[arms]` | Parry on explosions, Knuckleblaster parry, arm skins |
| `[whiplash]` | Placing blocks / torches with the whiplash |
| `[movement]` | Walk speed, sprinting, jump height |
| `[dash]` | Charges, speed, duration, i-frames, recharge, long jump |
| `[slide]` | Slide speed and slide jump |
| `[wall_jump]` | Wall jumps and wall slide |
| `[slam]` | Slam speed, jump height and multipliers, damage, radius |
| `[survival]` | Hunger, fall damage, regeneration, blood healing |
| `[water]` | Water physics off, water gravity, slide bouncing on water |
| `[sounds]` | Movement sounds and the robot / Jarmo jump sounds |

The in-game screen (**Mods → Nether May Squake → Config**) has the same settings as categories and
needs Cloth Config; without it the file is still fully editable by hand. Movement values are read
from the file on load and reload, so `/reload` is enough after a hand edit.

## Requirements

- Minecraft 1.21.1
- NeoForge 21.1+ (built against 21.1.268)
- Cloth Config 15+ (optional, needed for the in-game config screen)

## Build

```bash
./gradlew build
```

The jar is written to `build/libs/nether-may-squake-1.0.0.jar`.
