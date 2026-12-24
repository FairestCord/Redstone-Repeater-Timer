# Pyro Mines (Fabric 1.20.1)

Arena-style pyrotechnic mines. Place a **Pyro Mine**, right-click it to design the burst,
then power it with redstone. It fires once each time the signal turns on.

**Craft:** gunpowder on top, iron + redstone + iron in the middle, 3 iron on the bottom (makes 2).
Also in the Redstone Blocks creative tab.

## Settings (3 pages)
**Position & Shape**
- Coordinates: *Relative* (offset from the top of the mine) or *Absolute* (exact world X Y Z, use F3).
  Absolute positions must be within 128 blocks of the mine.
- Height (blocks), Spread (cone angle 0-90), Tilt (0 = straight up, 90 = sideways), Tilt towards (N, NE, E...)
- Duration: how long it keeps firing. `1` = one instant hit; `20` or `1s` = one second.

**Look & Sound**
- Style: Mine (arena burst), Comet, Gerb (fountain), Glitter, Concussion (flash + blast), Flame
- Colour mode: Solid, Fade 1 -> 2, Mix 1 and 2, Rainbow. Colours are hex (FF2020) or use Preset.
- Spark amount (%), Sound (or No sound), Volume (%)

**Burn-out, Smoke, Light**
- Sparks burn out after: `auto` (sparks fall back down) or a time. The screen shows when the sparks reach the top; type that time and they fade away at the peak.
- Smoke amount (0 = off), spread speed, how long it lasts
- Light along the path (on/off) and its strength. Minecraft's own light is always white, so the
  coloured glow comes from the full-bright sparks; the light blocks light up the area around them.

**Test fire** saves and fires the mine without redstone. The screen doesn't block the view, so you can watch.

## Tips
- Breaking a mine keeps its settings on the item. In creative, Ctrl + middle-click copies a configured mine.
- Pair with the Timer Repeater for exact cue timing.
