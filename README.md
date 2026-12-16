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
height right before it is fired. A creeper that starts to swell gets the same flash; with explosion
parrying off the blast cannot be caught, so that flash is drawn blue and plays its own warning sound.

The Feedbacker and the Knuckleblaster are both here: swap between them or give each arm its own
punch key. The Knuckleblaster hits for 5 hearts and knocks a raised shield open; hold the punch for 0.7s
and its fist stays out, then blasts a shockwave that throws projectiles back before the arm reloads.
Each arm keeps its own cooldown, so punching with the other arm cancels the wait.

The Whiplash throws a spear that latches onto what it hits and reels you in, or reels the catch to
you, at a pace that keeps up with the movement. The arm is ready again the moment the bob touches
your hitbox, so a catch that has arrived never leaves you waiting on the cooldown.

A parry hits back twice as hard as the hit it caught, and the one multiplier covers every parry
type: the riposte, a reflected projectile, a parried TNT blast and a boosted shot. It is a single
number in the config (`parryDamageMultiplier`), so all of them turn up or down together.

A mace swing carries your whole body: horizontal and vertical speed both add damage, so walking
already hits for several times a standing swing, sliding into a mob at full speed multiplies it
again, and there is no ceiling on it. The faster you are moving, the harder it hits.

## Movement

- **Dash** — 3 charges, refilled one at a time. Freezes all vertical movement and dashes in your
  movement direction. Damage is ignored for 0.2 seconds from the moment of the dash. Jumping out of
  a ground dash is a long jump: it spends a second charge, so two charges ready are all it needs,
  and only an emptied meter jumps out of the dash without the boost.
- **Slide** — keeps a constant speed until you release crouch or hit a wall, and carries off ledges
  and through the air. The metal scrape only plays while you are actually on the ground, and the
  dash meter stops refilling for as long as you slide. Landing a slam with crouch still held does
  not roll into a slide on that held key: the slide needs a fresh press, which can be the moment you
  touch down, and then the slam's multiplier goes into the slide's speed. A jump pressed after the
  slide still takes the height as well. A slide is a dummy crouch: anything that asks whether you
  are crouching is told yes for as long as it lasts, and nothing else changes, because the hitbox,
  the eye height, the speed and the input all stay exactly as they were.
- **Speed cap** — on by default, at 30 blocks a second. Nothing you do goes faster than the
  configured blocks a second: walking, a dash, a slide, a slam-fed slide or a launched jump.
- **Wall jump** — up to 3 times before touching the ground, with a short push away from the wall so
  holding into it cannot pin you there.
- **Slam** — hold crouch in the air to fall fast; the longer the slam, the higher the jump after
  landing. Wall jumping during a slam multiplies the stored height (4 wall jumps and the slam jump
  is measured in tens of blocks). The banked multiplier, and whatever share of it a slide is
  carrying, is lost 0.9 seconds after you land.
- **Survival** — hunger is removed (and its bar is not drawn), fall damage is disabled, natural
  regeneration is disabled, and damaging a mob within 2 blocks of its body heals you for a share of
  the damage dealt.
- **Water** — water has no hold on you: no swimming, no buoyancy, no slow-down, and no drowning.
  It behaves like ordinary air with a lighter pull, so dashes, slides and jumps all work in it, and
  a slide skips across the surface instead of sinking. Jumping works on the bottom and in open
  water alike.

## Config

One file, both halves, in sections:

`config/nethermaysquake-common.toml`

| Section | What it holds |
| --- | --- |
| `[arms]` | Parry on explosions, Knuckleblaster parry, parry damage multiplier, arm skins |
| `[whiplash]` | Placing blocks / torches with the whiplash |
| `[movement]` | Walk speed, sprinting, jump height, step height, speed cap |
| `[dash]` | Charges, speed, duration, i-frames, recharge, long jump |
| `[slide]` | Slide speed and slide jump |
| `[wall_jump]` | Wall jumps and wall slide |
| `[slam]` | Slam speed, jump height and multipliers, damage, radius |
| `[survival]` | Hunger, fall damage, regeneration, blood healing |
| `[water]` | Water physics off, water gravity, slide bouncing on water |
| `[sounds]` | Movement sounds and the robot / Jarmo jump sounds |
| `[hud]` | Hunger bar, centred main hand (Quake viewmodel) |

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

The jar is written to `build/libs/nether-may-squake-1.3.jar`.
